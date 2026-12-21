@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.berkeozkul.babylog.photo

import platform.Foundation.NSDate
import platform.Foundation.create
import platform.Foundation.base64EncodedStringWithOptions
import platform.Foundation.NSDocumentDirectory
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.addressOf
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageView
import platform.UIKit.UIScreen
import platform.UIKit.UIViewContentMode
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual class PhotoPicker {

    // Delegate'leri canlı tut (aksi halde ARC hemen bırakır)
    private var galleryDelegate: PickerDelegate? = null
    private var cameraDelegate: CameraDelegate? = null

    actual fun pick(source: PhotoSource, onResult: (String?) -> Unit) {
        when (source) {
            PhotoSource.GALLERY -> pickGallery(onResult)
            PhotoSource.CAMERA -> pickCamera(onResult)
        }
    }

    /** En üstte görünen ekran: bir sayfa açıkken kökten sunmak iOS'ta başarısız olur. */
    private fun rootController(): platform.UIKit.UIViewController? {
        var vc = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (vc?.presentedViewController != null && vc.presentedViewController?.isBeingDismissed() != true) vc = vc.presentedViewController
        return vc
    }

    private fun pickGallery(onResult: (String?) -> Unit) {
        val configuration = PHPickerConfiguration().apply {
            filter = PHPickerFilter.imagesFilter
            selectionLimit = 1
        }
        val picker = PHPickerViewController(configuration = configuration)
        galleryDelegate = PickerDelegate { path ->
            galleryDelegate = null
            onResult(path)
        }
        picker.delegate = galleryDelegate
        rootController()?.presentViewController(picker, animated = true, completion = null)
    }

    actual fun pickCameraWithGuide(guidePath: String?, onResult: (String?) -> Unit) = pickCamera(onResult, guidePath)

    private fun pickCamera(onResult: (String?) -> Unit, guidePath: String? = null) {
        if (!UIImagePickerController.isSourceTypeAvailable(
                UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            )
        ) {
            // Simülatörde/kamerasız cihazda galeriye düş
            pickGallery(onResult)
            return
        }
        val picker = UIImagePickerController()
        picker.sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        cameraDelegate = CameraDelegate { path ->
            cameraDelegate = null
            onResult(path)
        }
        picker.delegate = cameraDelegate
        // Geçen ayın fotoğrafı vizörün üstünde yarı saydam: aynı açıyı yakalamak için.
        guidePath?.let { UIImage.imageWithContentsOfFile(resolvePhotoPath(it)) }?.let { img ->
            val bounds = UIScreen.mainScreen.bounds
            val w = bounds.useContents { size.width }
            val h = w * 4.0 / 3.0                      // kameranın 3:4 önizleme alanı
            val top = bounds.useContents { (size.height - h) / 2.0 }.coerceAtLeast(0.0)
            val view = UIImageView(image = img)
            view.setFrame(CGRectMake(0.0, top, w, h))
            view.contentMode = UIViewContentMode.UIViewContentModeScaleAspectFill
            view.clipsToBounds = true
            view.alpha = 0.35
            view.userInteractionEnabled = false
            picker.cameraOverlayView = view
        }
        rootController()?.presentViewController(picker, animated = true, completion = null)
    }
}

private const val MAX_EDGE = 6000.0 // aslı gibi kalır; yalnız çok büyük panoramalar küçülür

/** Büyük fotoğrafları küçültür (bellek taşması ve çökme olmasın), yönü düzeltir. */
private fun downscale(image: UIImage): UIImage {
    val (w, h) = image.size.useContents { width to height }
    val scale = minOf(1.0, MAX_EDGE / maxOf(w, h))
    val nw = (w * scale).coerceAtLeast(1.0); val nh = (h * scale).coerceAtLeast(1.0)
    val format = platform.UIKit.UIGraphicsImageRendererFormat.defaultFormat().apply { setScale(1.0) }
    val renderer = platform.UIKit.UIGraphicsImageRenderer(size = platform.CoreGraphics.CGSizeMake(nw, nh), format = format)
    return renderer.imageWithActions { _ -> image.drawInRect(platform.CoreGraphics.CGRectMake(0.0, 0.0, nw, nh)) }
}

private fun saveImage(image: UIImage?): String? {
    val data = image?.let { runCatching { UIImageJPEGRepresentation(downscale(it), 0.95) }.getOrNull() } ?: return null
    val dir = NSSearchPathForDirectoriesInDomains(
        NSDocumentDirectory, NSUserDomainMask, true
    ).first() as String
    val path = "$dir/m_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.jpg"
    return if (data.writeToFile(path, atomically = true)) path else null
}

private class PickerDelegate(
    private val onResult: (String?) -> Unit,
) : NSObject(), PHPickerViewControllerDelegateProtocol {

    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val provider = (didFinishPicking.firstOrNull() as? PHPickerResult)?.itemProvider
        if (provider == null) {
            onResult(null)
            return
        }
        // Veriyi doğrudan oku: UIImage sınıfını protokole dönüştürmek iOS'ta çökmeye yol açabiliyor.
        provider.loadDataRepresentationForTypeIdentifier("public.image") { data, _ ->
            val path = runCatching { data?.let { UIImage.imageWithData(it) }?.let { saveImage(it) } }.getOrNull()
            dispatch_async(dispatch_get_main_queue()) { onResult(path) }
        }
    }
}

private class CameraDelegate(
    private val onResult: (String?) -> Unit,
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {

    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        onResult(saveImage(image))
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        onResult(null)
    }
}

actual fun resolvePhotoPath(path: String): String {
    val fm = platform.Foundation.NSFileManager.defaultManager
    if (fm.fileExistsAtPath(path)) return path
    val dir = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String
    val candidate = "$dir/${path.substringAfterLast('/')}"
    return if (fm.fileExistsAtPath(candidate)) candidate else path
}

actual fun cropAvatarJpeg(path: String, x: Float, y: Float, w: Float, h: Float): String? = runCatching {
    val image = UIImage.imageWithContentsOfFile(resolvePhotoPath(path)) ?: return@runCatching null
    val (iw, ih) = image.size.useContents { width to height }
    val k = 160.0 / (w * iw)
    val format = platform.UIKit.UIGraphicsImageRendererFormat.defaultFormat().apply { setScale(1.0) }
    val renderer = platform.UIKit.UIGraphicsImageRenderer(size = platform.CoreGraphics.CGSizeMake(160.0, 160.0), format = format)
    val out = renderer.imageWithActions { _ ->
        image.drawInRect(platform.CoreGraphics.CGRectMake(-x * iw * k, -y * ih * k, iw * k, ih * k))
    }
    UIImageJPEGRepresentation(out, 0.82)?.base64EncodedStringWithOptions(0u)
}.getOrNull()

private fun render(image: UIImage, edge: Double): UIImage {
    val (w, h) = image.size.useContents { width to height }
    val k = minOf(1.0, edge / maxOf(w, h))
    val nw = (w * k).coerceAtLeast(1.0); val nh = (h * k).coerceAtLeast(1.0)
    val format = platform.UIKit.UIGraphicsImageRendererFormat.defaultFormat().apply { setScale(1.0) }
    return platform.UIKit.UIGraphicsImageRenderer(size = platform.CoreGraphics.CGSizeMake(nw, nh), format = format)
        .imageWithActions { _ -> image.drawInRect(platform.CoreGraphics.CGRectMake(0.0, 0.0, nw, nh)) }
}

private fun platform.Foundation.NSData.toBytes(): ByteArray {
    val n = length.toInt()
    val out = ByteArray(n)
    if (n > 0) out.usePinned { pinned -> platform.posix.memcpy(pinned.addressOf(0), bytes, length) }
    return out
}

actual fun prepareChatImage(path: String): ChatImage? = try {
    val image = UIImage.imageWithContentsOfFile(path)
    if (image == null) null else {
        // Yeniden çizilen görüntü EXIF/konum taşımaz; yön de düzelir.
        val big = UIImageJPEGRepresentation(render(image, 1280.0), 0.85)
        val small = UIImageJPEGRepresentation(render(image, 32.0), 0.6)
        if (big == null || small == null) null else ChatImage(big.toBytes(), small.toBytes())
    }
} catch (_: Throwable) { null } finally {
    runCatching { platform.Foundation.NSFileManager.defaultManager.removeItemAtPath(path, null) }
}

actual fun shrinkPhotoBase64(b64: String, edge: Int): String? = runCatching {
    val data = platform.Foundation.NSData.create(base64EncodedString = b64, options = 0u) ?: return@runCatching null
    val image = UIImage.imageWithData(data) ?: return@runCatching null
    val (w, h) = image.size.useContents { width to height }
    if (maxOf(w, h) <= edge && image.imageOrientation == platform.UIKit.UIImageOrientation.UIImageOrientationUp) return@runCatching null
    UIImageJPEGRepresentation(render(image, edge.toDouble()), 0.75)?.base64EncodedStringWithOptions(0u)
}.getOrNull()
