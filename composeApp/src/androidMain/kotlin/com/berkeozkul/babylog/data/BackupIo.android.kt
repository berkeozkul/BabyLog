package com.berkeozkul.babylog.data

import android.content.Intent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.launch
import androidx.glance.appwidget.updateAll

actual class BackupIo(private val activity: ComponentActivity) {

    private var callback: ((String?) -> Unit)? = null

    private val opener = activity.registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val cb = callback
        callback = null
        val content = uri?.let {
            runCatching {
                activity.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() }
            }.getOrNull()
        }
        cb?.invoke(content)
    }

    actual fun shareBackup(fileName: String, content: String) {
        shareText(fileName, content, "application/json")
    }

    actual fun savePhotoToGallery(path: String, onDone: (Boolean) -> Unit) {
        val ok = runCatching {
            val src = File(path)
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "BabyLog_${src.nameWithoutExtension}.jpg")
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BabyLog")
                }
            }
            val uri = activity.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
            activity.contentResolver.openOutputStream(uri)!!.use { out -> src.inputStream().use { it.copyTo(out) } }
            true
        }.getOrDefault(false)
        onDone(ok)
    }

    actual fun sharePhoto(path: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", File(path))
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, "Paylaş"))
        }
    }

    actual fun shareImage(fileName: String, image: androidx.compose.ui.graphics.ImageBitmap) {
        runCatching {
            val dir = File(activity.cacheDir, "backups").apply { mkdirs() }
            val file = File(dir, fileName)
            file.outputStream().use { image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, "Paylaş"))
        }
    }

    private fun renderPdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc): File {
        val pdf = android.graphics.pdf.PdfDocument()
        // Source Sans 3: baytlar geçici dosyaya yazılıp Typeface'e yüklenir; yoksa sistem yazı tipi.
        val faces = doc.fonts.mapValues { (w, bytes) ->
            runCatching {
                val f = File(activity.cacheDir, "pdf_font_$w.ttf"); if (!f.exists() || f.length() != bytes.size.toLong()) f.writeBytes(bytes)
                android.graphics.Typeface.createFromFile(f)
            }.getOrNull()
        }
        fun face(w: Int) = faces[w] ?: faces[if (w >= 600) 700 else 400]
            ?: if (w >= 600) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        val dash = android.graphics.DashPathEffect(floatArrayOf(3f, 2.5f), 0f)
        doc.pages.forEachIndexed { pi, ops ->
            val page = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pi + 1).create())
            val cv = page.canvas
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            ops.forEach { op ->
                paint.pathEffect = null
                when (op) {
                    is com.berkeozkul.babylog.report.PdfOp.Text -> {
                        paint.style = android.graphics.Paint.Style.FILL
                        paint.color = op.color.toInt(); paint.textSize = op.size
                        paint.typeface = face(op.weight)
                        paint.fontFeatureSettings = "'tnum'"
                        paint.textAlign = when { op.center -> android.graphics.Paint.Align.CENTER; op.alignRight -> android.graphics.Paint.Align.RIGHT; else -> android.graphics.Paint.Align.LEFT }
                        cv.drawText(op.text, op.x, op.y, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Line -> {
                        paint.style = android.graphics.Paint.Style.STROKE; paint.color = op.color.toInt(); paint.strokeWidth = op.width
                        if (op.dashed) paint.pathEffect = dash
                        cv.drawLine(op.x1, op.y1, op.x2, op.y2, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Poly -> {
                        paint.style = android.graphics.Paint.Style.STROKE; paint.color = op.color.toInt(); paint.strokeWidth = op.width
                        paint.strokeJoin = android.graphics.Paint.Join.ROUND
                        if (op.dashed) paint.pathEffect = dash
                        val path = android.graphics.Path()
                        op.points.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                        cv.drawPath(path, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Fill -> {
                        paint.style = android.graphics.Paint.Style.FILL; paint.color = op.color.toInt()
                        val path = android.graphics.Path()
                        op.points.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                        path.close(); cv.drawPath(path, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Arc -> {
                        paint.style = android.graphics.Paint.Style.STROKE; paint.color = op.color.toInt(); paint.strokeWidth = op.width
                        paint.strokeCap = android.graphics.Paint.Cap.BUTT
                        cv.drawArc(op.cx - op.r, op.cy - op.r, op.cx + op.r, op.cy + op.r, op.startDeg, op.sweepDeg, false, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Dot -> {
                        paint.style = android.graphics.Paint.Style.FILL; paint.color = op.color.toInt()
                        cv.drawCircle(op.x, op.y, op.r, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Image -> runCatching {
                        val b = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeFile(op.path, b)
                        var sample = 1
                        while (maxOf(b.outWidth, b.outHeight) / (sample * 2) >= 1200) sample *= 2
                        val bmp = android.graphics.BitmapFactory.decodeFile(op.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching
                        // Kutuyu dolduracak şekilde ortadan kırp.
                        val k = maxOf(op.w / bmp.width, op.h / bmp.height)
                        val sw = (op.w / k).toInt(); val sh = (op.h / k).toInt()
                        val sx = (bmp.width - sw) / 2; val sy = (bmp.height - sh) / 2
                        cv.drawBitmap(bmp, android.graphics.Rect(sx, sy, sx + sw, sy + sh), android.graphics.RectF(op.x, op.y, op.x + op.w, op.y + op.h), null)
                        bmp.recycle()
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Rect -> {
                        paint.style = if (op.fill) android.graphics.Paint.Style.FILL else android.graphics.Paint.Style.STROKE
                        paint.color = op.color.toInt(); paint.strokeWidth = op.stroke
                        if (op.dashed) paint.pathEffect = dash
                        cv.drawRoundRect(op.x, op.y, op.x + op.w, op.y + op.h, op.r, op.r, paint)
                    }
                }
            }
            pdf.finishPage(page)
        }
        val dir = File(activity.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    actual fun sharePdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc) {
        runCatching {
            val file = renderPdf(fileName, doc)
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, "Raporu paylaş"))
        }
    }

    /** PDF'i İndirilenler klasörüne kaydeder (Android 10+ MediaStore; daha eskide uygulamanın Belgeler klasörü). */
    actual fun savePdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc, onDone: (String?) -> Unit) {
        val result = runCatching {
            val file = renderPdf(fileName, doc)
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = activity.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("kayıt açılamadı")
                activity.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                "İndirilenler/$fileName"
            } else {
                val dir = activity.getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS) ?: error("klasör yok")
                file.copyTo(File(dir, fileName), overwrite = true)
                "Belgeler/$fileName"
            }
        }
        onDone(result.getOrNull())
    }

    actual fun printPdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc) {
        runCatching {
            val file = renderPdf(fileName, doc)
            val pm = activity.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
            pm.print(fileName, object : android.print.PrintDocumentAdapter() {
                override fun onLayout(old: android.print.PrintAttributes?, new: android.print.PrintAttributes?, cancel: android.os.CancellationSignal?,
                                      cb: LayoutResultCallback, extras: android.os.Bundle?) {
                    if (cancel?.isCanceled == true) { cb.onLayoutCancelled(); return }
                    cb.onLayoutFinished(android.print.PrintDocumentInfo.Builder(fileName)
                        .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), true)
                }
                override fun onWrite(pages: Array<out android.print.PageRange>?, dest: android.os.ParcelFileDescriptor, cancel: android.os.CancellationSignal?, cb: WriteResultCallback) {
                    runCatching {
                        java.io.FileOutputStream(dest.fileDescriptor).use { out -> file.inputStream().use { it.copyTo(out) } }
                        cb.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                    }.onFailure { cb.onWriteFailed(it.message) }
                }
            }, null)
        }
    }

    actual fun shareText(fileName: String, content: String, mimeType: String) {
        runCatching {
            val dir = File(activity.cacheDir, "backups").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(content)
            val uri = FileProvider.getUriForFile(
                activity, "${activity.packageName}.fileprovider", file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, "Dosyayı kaydet / paylaş"))
        }
    }

    actual fun shareMessage(text: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
            activity.startActivity(Intent.createChooser(intent, "Paylaş"))
        }
    }

    actual fun pickBackup(onContent: (String?) -> Unit) {
        callback = onContent
        runCatching {
            opener.launch(arrayOf("application/json", "text/plain", "*/*"))
        }.onFailure {
            callback = null
            onContent(null)
        }
    }

    actual fun addCalendarEvent(title: String, startEpochMs: Long, durationMin: Int, location: String?, allDay: Boolean, onDone: (Boolean) -> Unit) {
        // Takvim uygulaması dolu formla açılır; kullanıcı "Kaydet"e basar (izin gerekmez).
        val ok = runCatching {
            val i = Intent(Intent.ACTION_INSERT).apply {
                data = android.provider.CalendarContract.Events.CONTENT_URI
                putExtra(android.provider.CalendarContract.Events.TITLE, title)
                putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, startEpochMs)
                putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, startEpochMs + durationMin * 60_000L)
                putExtra(android.provider.CalendarContract.EXTRA_EVENT_ALL_DAY, allDay)
                putExtra(android.provider.CalendarContract.Events.HAS_ALARM, 1)
                location?.let { putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, it) }
            }
            activity.startActivity(i)
        }.isSuccess
        onDone(ok)
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    actual fun makeSlideshowVideo(paths: List<String>, secondsEach: Double, onDone: (String?) -> Unit) {
        val files = paths.map { File(com.berkeozkul.babylog.photo.resolvePhotoPath(it)) }.filter { it.exists() }
        if (files.isEmpty()) { onDone(null); return }
        val out = File(File(activity.cacheDir, "videos").apply { mkdirs() }, "aylik_${System.currentTimeMillis()}.mp4")
        runCatching {
            val size = androidx.media3.effect.Presentation.createForWidthAndHeight(1080, 1440, androidx.media3.effect.Presentation.LAYOUT_SCALE_TO_FIT)
            val items = files.map { f ->
                androidx.media3.transformer.EditedMediaItem.Builder(
                    androidx.media3.common.MediaItem.Builder().setUri(android.net.Uri.fromFile(f))
                        .setImageDurationMs((secondsEach * 1000).toLong()).build()
                ).setFrameRate(30).setEffects(androidx.media3.transformer.Effects(emptyList(), listOf(size))).build()
            }
            val composition = androidx.media3.transformer.Composition.Builder(androidx.media3.transformer.EditedMediaItemSequence(items)).build()
            androidx.media3.transformer.Transformer.Builder(activity)
                .setVideoMimeType(androidx.media3.common.MimeTypes.VIDEO_H264)
                .addListener(object : androidx.media3.transformer.Transformer.Listener {
                    override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: androidx.media3.transformer.ExportResult) { onDone(out.absolutePath) }
                    override fun onError(composition: androidx.media3.transformer.Composition, exportResult: androidx.media3.transformer.ExportResult, exportException: androidx.media3.transformer.ExportException) { onDone(null) }
                }).build()
                .start(composition, out.absolutePath)
        }.onFailure { onDone(null) }
    }

    actual fun shareVideo(path: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", File(path))
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, "Paylaş"))
        }
    }

    /** Android widget'ı bilgiyi doğrudan veritabanından okur; burada yalnızca yenilenir. */
    actual fun publishEmergencyCard(values: Map<String, String>) {
        val ctx = activity.applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            runCatching { com.berkeozkul.babylog.widget.EmergencyGlance().updateAll(ctx) }
        }
    }
}
