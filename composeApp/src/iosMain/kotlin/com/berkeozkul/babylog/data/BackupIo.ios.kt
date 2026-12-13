package com.berkeozkul.babylog.data

import platform.Foundation.NSData
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.addressOf
import platform.Foundation.create
import androidx.compose.ui.graphics.asSkiaBitmap
import platform.UIKit.drawAtPoint
import platform.UIKit.sizeWithAttributes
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

    actual fun savePhotoToGallery(path: String, onDone: (Boolean) -> Unit) {
        val image = platform.UIKit.UIImage.imageWithContentsOfFile(path)
        if (image == null) { onDone(false); return }
        platform.Photos.PHPhotoLibrary.requestAuthorizationForAccessLevel(platform.Photos.PHAccessLevelAddOnly) { status ->
            val allowed = status == platform.Photos.PHAuthorizationStatusAuthorized || status == platform.Photos.PHAuthorizationStatusLimited
            if (!allowed) { dispatch_async(dispatch_get_main_queue()) { onDone(false) }; return@requestAuthorizationForAccessLevel }
            platform.Photos.PHPhotoLibrary.sharedPhotoLibrary().performChanges({
                platform.Photos.PHAssetChangeRequest.creationRequestForAssetFromImageAtFileURL(NSURL.fileURLWithPath(path))
            }) { success, _ -> dispatch_async(dispatch_get_main_queue()) { onDone(success) } }
        }
    }

    actual fun sharePhoto(path: String) {
        val url = NSURL.fileURLWithPath(path)
        val activityVc = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
        rootController()?.presentViewController(activityVc, animated = true, completion = null)
    }

    actual fun shareImage(fileName: String, image: androidx.compose.ui.graphics.ImageBitmap) {
        val bytes = org.jetbrains.skia.Image.makeFromBitmap(image.asSkiaBitmap())
            .encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)?.bytes ?: return
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        val ui = platform.UIKit.UIImage.imageWithData(data) ?: return
        val activityVc = UIActivityViewController(activityItems = listOf(ui), applicationActivities = null)
        rootController()?.presentViewController(activityVc, animated = true, completion = null)
    }

    actual fun sharePdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc) {
        val url = renderPdf(fileName, doc)
        val activityVc = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
        rootController()?.presentViewController(activityVc, animated = true, completion = null)
    }

    /** "Dosyalar"a kaydetme penceresini açar. */
    actual fun savePdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc, onDone: (String?) -> Unit) {
        val url = renderPdf(fileName, doc)
        val picker = platform.UIKit.UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)
        rootController()?.presentViewController(picker, animated = true, completion = null)
        onDone(null)
    }

    actual fun printPdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc) {
        val url = renderPdf(fileName, doc)
        val pc = platform.UIKit.UIPrintInteractionController.sharedPrintController()
        val info = platform.UIKit.UIPrintInfo.printInfo()
        info.jobName = fileName
        info.outputType = platform.UIKit.UIPrintInfoOutputType.UIPrintInfoOutputGeneral
        pc.printInfo = info
        pc.printingItem = url
        pc.presentAnimated(true, completionHandler = null)
    }

    private fun renderPdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc): NSURL {
        val path = NSTemporaryDirectory() + fileName
        val url = NSURL.fileURLWithPath(path)
        val renderer = platform.UIKit.UIGraphicsPDFRenderer(bounds = platform.CoreGraphics.CGRectMake(0.0, 0.0, 595.0, 842.0))
        fun col(c: Long) = platform.UIKit.UIColor.colorWithRed(((c shr 16) and 0xFF) / 255.0, ((c shr 8) and 0xFF) / 255.0, (c and 0xFF) / 255.0, ((c shr 24) and 0xFF) / 255.0)
        val data = renderer.PDFDataWithActions { ctx ->
            ctx?.beginPage()
            doc.ops.forEach { op ->
                when (op) {
                    is com.berkeozkul.babylog.report.PdfOp.Text -> {
                        val font = if (op.bold) platform.UIKit.UIFont.boldSystemFontOfSize(op.size.toDouble()) else platform.UIKit.UIFont.systemFontOfSize(op.size.toDouble())
                        val attrs = mapOf<Any?, Any?>(platform.UIKit.NSFontAttributeName to font, platform.UIKit.NSForegroundColorAttributeName to col(op.color))
                        val ns = op.text as NSString
                        val w = ns.sizeWithAttributes(attrs).useContents { width }
                        val x = if (op.alignRight) op.x - w else op.x.toDouble()
                        // taban çizgisinden üst kenara: ascender kadar yukarı
                        ns.drawAtPoint(platform.CoreGraphics.CGPointMake(x, op.y - font.ascender), withAttributes = attrs)
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Line -> {
                        val p = platform.UIKit.UIBezierPath()
                        p.moveToPoint(platform.CoreGraphics.CGPointMake(op.x1.toDouble(), op.y1.toDouble()))
                        p.addLineToPoint(platform.CoreGraphics.CGPointMake(op.x2.toDouble(), op.y2.toDouble()))
                        p.lineWidth = op.width.toDouble(); col(op.color).setStroke(); p.stroke()
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Poly -> {
                        val p = platform.UIKit.UIBezierPath()
                        op.points.forEachIndexed { i, (x, y) ->
                            val pt = platform.CoreGraphics.CGPointMake(x.toDouble(), y.toDouble())
                            if (i == 0) p.moveToPoint(pt) else p.addLineToPoint(pt)
                        }
                        p.lineWidth = op.width.toDouble(); col(op.color).setStroke(); p.stroke()
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Dot -> {
                        val p = platform.UIKit.UIBezierPath.bezierPathWithOvalInRect(
                            platform.CoreGraphics.CGRectMake((op.x - op.r).toDouble(), (op.y - op.r).toDouble(), (op.r * 2).toDouble(), (op.r * 2).toDouble()),
                        )
                        col(op.color).setFill(); p.fill()
                    }
                    is com.berkeozkul.babylog.report.PdfOp.Rect -> {
                        val p = platform.UIKit.UIBezierPath.bezierPathWithRoundedRect(
                            platform.CoreGraphics.CGRectMake(op.x.toDouble(), op.y.toDouble(), op.w.toDouble(), op.h.toDouble()), cornerRadius = op.r.toDouble(),
                        )
                        if (op.fill) { col(op.color).setFill(); p.fill() } else { p.lineWidth = op.stroke.toDouble(); col(op.color).setStroke(); p.stroke() }
                    }
                }
            }
        }
        data.writeToURL(url, atomically = true)
        return url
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
