package com.bebektakip.app.photo

import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSItemProviderReadingProtocol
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

    private fun rootController() =
        UIApplication.sharedApplication.keyWindow?.rootViewController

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

    private fun pickCamera(onResult: (String?) -> Unit) {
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
        rootController()?.presentViewController(picker, animated = true, completion = null)
    }
}

private fun saveImage(image: UIImage?): String? {
    val data = image?.let { UIImageJPEGRepresentation(it, 0.85) } ?: return null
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
        @Suppress("UNCHECKED_CAST")
        provider.loadObjectOfClass(UIImage.Companion as NSItemProviderReadingProtocol) { obj, _ ->
            val path = saveImage(obj as? UIImage)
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
