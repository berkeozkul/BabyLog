package com.berkeozkul.babylog.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.max

private const val MAX_EDGE = 1400 // kaydedilen fotoğrafın en uzun kenarı (px)

actual class PhotoPicker(private val activity: ComponentActivity) {

    private var callback: ((String?) -> Unit)? = null
    private var pendingCameraFile: File? = null

    private val galleryLauncher = activity.registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val cb = callback
        callback = null
        cb?.invoke(uri?.let { copyOriginal(it) })
    }

    private val cameraLauncher = activity.registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val cb = callback
        callback = null
        val file = pendingCameraFile
        pendingCameraFile = null
        cb?.invoke(if (success && file != null) file.absolutePath else null)
    }

    /** Sistem kamera uygulaması üstüne katman koymaya izin vermez; rehber, kameradan önceki ekranda gösterilir. */
    actual fun pickCameraWithGuide(guidePath: String?, onResult: (String?) -> Unit) = pick(PhotoSource.CAMERA, onResult)

    actual fun pick(source: PhotoSource, onResult: (String?) -> Unit) {
        callback = onResult
        when (source) {
            PhotoSource.GALLERY -> galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )

            PhotoSource.CAMERA -> {
                val file = newPhotoFile()
                pendingCameraFile = file
                val uri = FileProvider.getUriForFile(
                    activity, "${activity.packageName}.fileprovider", file
                )
                runCatching { cameraLauncher.launch(uri) }.onFailure {
                    callback = null
                    pendingCameraFile = null
                    onResult(null)
                }
            }
        }
    }

    private fun photosDir(): File = File(activity.filesDir, "photos").apply { mkdirs() }

    private fun newPhotoFile(): File = File(photosDir(), "m_${System.currentTimeMillis()}.jpg")

    /** Galeriden gelen fotoğrafı aslı gibi (aynı kalitede) kopyalar; ekranda gösterilirken boyutlandırılır. */
    private fun copyOriginal(uri: Uri): String? = runCatching {
        val out = newPhotoFile()
        activity.contentResolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it) } } ?: return@runCatching null
        out.absolutePath
    }.getOrNull() ?: saveFromUri(uri)

    /** Yedek yol: görüntüyü küçülterek kaydeder. */
    private fun saveFromUri(uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        activity.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calcSample(bounds.outWidth, bounds.outHeight)
        }
        val bmp = activity.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@runCatching null
        val out = newPhotoFile()
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bmp.recycle()
        out.absolutePath
    }.getOrNull()

    /** Kameradan çekilen dosyayı yerinde küçültür. */
    private fun downsampleInPlace(file: File): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calcSample(bounds.outWidth, bounds.outHeight)
        }
        val bmp = BitmapFactory.decodeFile(file.absolutePath, opts)
            ?: return@runCatching file.absolutePath
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bmp.recycle()
        file.absolutePath
    }.getOrNull()

    private fun calcSample(w: Int, h: Int): Int {
        var sample = 1
        var longest = max(w, h)
        while (longest / 2 >= MAX_EDGE) {
            longest /= 2
            sample *= 2
        }
        return sample
    }
}

actual fun resolvePhotoPath(path: String): String = path

actual fun cropAvatarJpeg(path: String, x: Float, y: Float, w: Float, h: Float): String? = runCatching {
    val file = resolvePhotoPath(path)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1200) sample *= 2
    var bmp = BitmapFactory.decodeFile(file, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching null
    val rot = when (android.media.ExifInterface(file).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (rot != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(rot) }, true)
    val left = (x * bmp.width).toInt().coerceIn(0, bmp.width - 1)
    val top = (y * bmp.height).toInt().coerceIn(0, bmp.height - 1)
    val cw = (w * bmp.width).toInt().coerceIn(1, bmp.width - left)
    val ch = (h * bmp.height).toInt().coerceIn(1, bmp.height - top)
    val out = Bitmap.createScaledBitmap(Bitmap.createBitmap(bmp, left, top, cw, ch), 160, 160, true)
    val stream = java.io.ByteArrayOutputStream()
    out.compress(Bitmap.CompressFormat.JPEG, 82, stream)
    android.util.Base64.encodeToString(stream.toByteArray(), android.util.Base64.NO_WRAP)
}.getOrNull()

actual fun prepareChatImage(path: String): ChatImage? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1280) sample *= 2
    var bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    if (bmp == null) null else {
        val rot = when (android.media.ExifInterface(path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rot != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(rot) }, true)
        fun scaled(edge: Int): Bitmap {
            val k = minOf(1f, edge.toFloat() / maxOf(bmp.width, bmp.height))
            return if (k >= 1f) bmp else Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true)
        }
        // Bitmap'ten yeniden kodlanan JPEG hiçbir EXIF (konum, cihaz, tarih) taşımaz.
        fun jpeg(b: Bitmap, q: Int) = java.io.ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray()
        ChatImage(jpeg(scaled(1280), 85), jpeg(scaled(32), 60))
    }
} catch (_: Throwable) { null } finally { runCatching { java.io.File(path).delete() } }

actual fun shrinkPhotoBase64(b64: String, edge: Int): String? = runCatching {
    val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val rot = when (android.media.ExifInterface(java.io.ByteArrayInputStream(bytes)).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (maxOf(bounds.outWidth, bounds.outHeight) <= edge && rot == 0f) return@runCatching null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= edge) sample *= 2
    var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching null
    if (rot != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(rot) }, true)
    val k = minOf(1f, edge.toFloat() / maxOf(bmp.width, bmp.height))
    if (k < 1f) bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true)
    val out = java.io.ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 75, it) }.toByteArray()
    android.util.Base64.encodeToString(out, android.util.Base64.NO_WRAP)
}.getOrNull()
