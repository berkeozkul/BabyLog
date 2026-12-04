package com.bebektakip.app.data

import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.dataUsingEncoding
import platform.Foundation.stringWithContentsOfURL
import platform.Foundation.writeToURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual class BackupIo {

    private var pickerDelegate: DocPickerDelegate? = null

    private fun rootController() =
        UIApplication.sharedApplication.keyWindow?.rootViewController

    actual fun shareBackup(fileName: String, content: String) {
        shareText(fileName, content, "application/json")
    }

    actual fun shareText(fileName: String, content: String, mimeType: String) {
        val path = NSTemporaryDirectory() + fileName
        val url = NSURL.fileURLWithPath(path)
        val nsContent = content as NSString
        val data = nsContent.dataUsingEncoding(NSUTF8StringEncoding) ?: return
        (data as NSData).writeToURL(url, atomically = true)
        val activityVc = UIActivityViewController(
            activityItems = listOf(url),
            applicationActivities = null
        )
        rootController()?.presentViewController(activityVc, animated = true, completion = null)
    }

    actual fun shareMessage(text: String) {
        val activityVc = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        rootController()?.presentViewController(activityVc, animated = true, completion = null)
    }

    actual fun pickBackup(onContent: (String?) -> Unit) {
        val picker = UIDocumentPickerViewController(
            forOpeningContentTypes = listOf(
                platform.UniformTypeIdentifiers.UTTypeJSON,
                platform.UniformTypeIdentifiers.UTTypePlainText,
            )
        )
        pickerDelegate = DocPickerDelegate { url ->
            pickerDelegate = null
            val text = url?.let {
                NSString.stringWithContentsOfURL(it, NSUTF8StringEncoding, null) as String?
            }
            onContent(text)
        }
        picker.delegate = pickerDelegate
        rootController()?.presentViewController(picker, animated = true, completion = null)
    }
}

private class DocPickerDelegate(
    private val onResult: (NSURL?) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {

    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>,
    ) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
        val accessed = url?.startAccessingSecurityScopedResource() ?: false
        dispatch_async(dispatch_get_main_queue()) {
            onResult(url)
            if (accessed) url?.stopAccessingSecurityScopedResource()
        }
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        onResult(null)
    }
}
