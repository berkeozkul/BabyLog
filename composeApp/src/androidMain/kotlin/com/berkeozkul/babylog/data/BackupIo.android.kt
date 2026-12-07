package com.berkeozkul.babylog.data

import android.content.Intent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File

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

    actual fun sharePdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc) {
        runCatching {
            val pdf = android.graphics.pdf.PdfDocument()
            val page = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val cv = page.canvas
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            doc.ops.forEach { op ->
                when (op) {
                    is com.berkeozkul.babylog.report.PdfOp.Text -> {
                        paint.style = android.graphics.Paint.Style.FILL
                        paint.color = op.color.toInt(); paint.textSize = op.size
                        paint.typeface = if (op.bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
                        paint.textAlign = if (op.alignRight) android.graphics.Paint.Align.RIGHT else android.graphics.Paint.Align.LEFT
                        cv.drawText(op.text, op.x, op.y, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Line -> {
                        paint.style = android.graphics.Paint.Style.STROKE; paint.color = op.color.toInt(); paint.strokeWidth = op.width
                        cv.drawLine(op.x1, op.y1, op.x2, op.y2, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Poly -> {
                        paint.style = android.graphics.Paint.Style.STROKE; paint.color = op.color.toInt(); paint.strokeWidth = op.width
                        val path = android.graphics.Path()
                        op.points.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                        cv.drawPath(path, paint)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Dot -> {
                        paint.style = android.graphics.Paint.Style.FILL; paint.color = op.color.toInt()
                        cv.drawCircle(op.x, op.y, op.r, paint)
                    }
                }
            }
            pdf.finishPage(page)
            val dir = File(activity.cacheDir, "backups").apply { mkdirs() }
            val file = File(dir, fileName)
            file.outputStream().use { pdf.writeTo(it) }
            pdf.close()
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, "Raporu paylaş"))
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
}
