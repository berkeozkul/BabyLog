package com.berkeozkul.babylog.data

import platform.Foundation.NSData
import kotlinx.cinterop.useContents
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.set
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.create
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.dateWithTimeIntervalSince1970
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

private val pdfFontsRegistered = mutableSetOf<String>()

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
        val fontNames = registerPdfFonts(doc.fonts)
        val renderer = platform.UIKit.UIGraphicsPDFRenderer(bounds = platform.CoreGraphics.CGRectMake(0.0, 0.0, 595.0, 842.0))
        fun col(c: Long) = platform.UIKit.UIColor.colorWithRed(((c shr 16) and 0xFF) / 255.0, ((c shr 8) and 0xFF) / 255.0, (c and 0xFF) / 255.0, ((c shr 24) and 0xFF) / 255.0)
        fun font(weight: Int, size: Double): platform.UIKit.UIFont {
            val name = fontNames[weight] ?: fontNames[if (weight >= 600) 700 else 400]
            val base = name?.let { platform.UIKit.UIFont.fontWithName(it, size) }
                ?: if (weight >= 600) platform.UIKit.UIFont.boldSystemFontOfSize(size) else platform.UIKit.UIFont.systemFontOfSize(size)
            // Tabular figures (kNumberSpacingType = 6, kMonospacedNumbersSelector = 0)
            val desc = base.fontDescriptor.fontDescriptorByAddingAttributes(mapOf<Any?, Any?>(
                platform.UIKit.UIFontDescriptorFeatureSettingsAttribute to listOf(mapOf<Any?, Any?>(
                    platform.UIKit.UIFontFeatureTypeIdentifierKey to 6, platform.UIKit.UIFontFeatureSelectorIdentifierKey to 0,
                )),
            ))
            return platform.UIKit.UIFont.fontWithDescriptor(desc, size)
        }
        fun pathOf(pts: List<Pair<Float, Float>>): platform.UIKit.UIBezierPath {
            val p = platform.UIKit.UIBezierPath()
            pts.forEachIndexed { i, (x, y) ->
                val pt = platform.CoreGraphics.CGPointMake(x.toDouble(), y.toDouble())
                if (i == 0) p.moveToPoint(pt) else p.addLineToPoint(pt)
            }
            return p
        }
        fun dash(p: platform.UIKit.UIBezierPath) = kotlinx.cinterop.memScoped {
            val arr = allocArray<kotlinx.cinterop.DoubleVar>(2); arr[0] = 3.0; arr[1] = 2.5
            p.setLineDash(arr, 2, 0.0)
        }
        val data = renderer.PDFDataWithActions { ctx ->
            doc.pages.forEach { ops ->
                ctx?.beginPage()
                ops.forEach { op ->
                    when (op) {
                        is com.berkeozkul.babylog.report.PdfOp.Text -> {
                            val f = font(op.weight, op.size.toDouble())
                            val attrs = mapOf<Any?, Any?>(platform.UIKit.NSFontAttributeName to f, platform.UIKit.NSForegroundColorAttributeName to col(op.color))
                            val ns = op.text as NSString
                            val w = ns.sizeWithAttributes(attrs).useContents { width }
                            val x = when { op.center -> op.x - w / 2; op.alignRight -> op.x - w; else -> op.x.toDouble() }
                            // taban çizgisinden üst kenara: ascender kadar yukarı
                            ns.drawAtPoint(platform.CoreGraphics.CGPointMake(x, op.y - f.ascender), withAttributes = attrs)
                        }
                        is com.berkeozkul.babylog.report.PdfOp.Line -> {
                            val p = pathOf(listOf(op.x1 to op.y1, op.x2 to op.y2))
                            if (op.dashed) dash(p)
                            p.lineWidth = op.width.toDouble(); col(op.color).setStroke(); p.stroke()
                        }
                        is com.berkeozkul.babylog.report.PdfOp.Poly -> {
                            val p = pathOf(op.points)
                            if (op.dashed) dash(p)
                            p.lineJoinStyle = platform.CoreGraphics.CGLineJoin.kCGLineJoinRound
                            p.lineWidth = op.width.toDouble(); col(op.color).setStroke(); p.stroke()
                        }
                        is com.berkeozkul.babylog.report.PdfOp.Fill -> {
                            val p = pathOf(op.points); p.closePath(); col(op.color).setFill(); p.fill()
                        }
                        is com.berkeozkul.babylog.report.PdfOp.Arc -> {
                            val a0 = op.startDeg * kotlin.math.PI / 180; val a1 = (op.startDeg + op.sweepDeg) * kotlin.math.PI / 180
                            val p = platform.UIKit.UIBezierPath.bezierPathWithArcCenter(
                                platform.CoreGraphics.CGPointMake(op.cx.toDouble(), op.cy.toDouble()), op.r.toDouble(), a0, a1, true,
                            )
                            p.lineWidth = op.width.toDouble(); col(op.color).setStroke(); p.stroke()
                        }
                        is com.berkeozkul.babylog.report.PdfOp.Dot -> {
                            val p = platform.UIKit.UIBezierPath.bezierPathWithOvalInRect(
                                platform.CoreGraphics.CGRectMake((op.x - op.r).toDouble(), (op.y - op.r).toDouble(), (op.r * 2).toDouble(), (op.r * 2).toDouble()),
                            )
                            col(op.color).setFill(); p.fill()
                        }
                        is com.berkeozkul.babylog.report.PdfOp.Image -> {
                            platform.UIKit.UIImage.imageWithContentsOfFile(op.path)?.let { img ->
                                val (iw, ih) = img.size.useContents { width to height }
                                val k = maxOf(op.w / iw, op.h / ih)
                                val dw = iw * k; val dh = ih * k
                                val ctx = platform.UIKit.UIGraphicsGetCurrentContext()
                                platform.CoreGraphics.CGContextSaveGState(ctx)
                                platform.UIKit.UIRectClip(platform.CoreGraphics.CGRectMake(op.x.toDouble(), op.y.toDouble(), op.w.toDouble(), op.h.toDouble()))
                                img.drawInRect(platform.CoreGraphics.CGRectMake(op.x + (op.w - dw) / 2, op.y + (op.h - dh) / 2, dw, dh))
                                platform.CoreGraphics.CGContextRestoreGState(ctx)
                            }
                        }
                        is com.berkeozkul.babylog.report.PdfOp.Rect -> {
                            val p = platform.UIKit.UIBezierPath.bezierPathWithRoundedRect(
                                platform.CoreGraphics.CGRectMake(op.x.toDouble(), op.y.toDouble(), op.w.toDouble(), op.h.toDouble()), cornerRadius = op.r.toDouble(),
                            )
                            if (op.fill) { col(op.color).setFill(); p.fill() } else { if (op.dashed) dash(p); p.lineWidth = op.stroke.toDouble(); col(op.color).setStroke(); p.stroke() }
                        }
                    }
                }
            }
        }
        data.writeToURL(url, atomically = true)
        return url
    }

    /** Source Sans 3 baytlarını süreç için kaydeder; ağırlık → PostScript adı. Bir kez yapılır. */
    private fun registerPdfFonts(fonts: Map<Int, ByteArray>): Map<Int, String> {
        val names = mapOf(400 to "SourceSans3-Regular", 500 to "SourceSans3-Medium", 600 to "SourceSans3-SemiBold", 700 to "SourceSans3-Bold")
        fonts.forEach { (w, bytes) ->
            val n = names[w] ?: return@forEach
            if (n in pdfFontsRegistered || bytes.isEmpty()) return@forEach
            runCatching {
                val ns = bytes.usePinned { pinned -> platform.Foundation.NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong()) }
                val provider = platform.CoreGraphics.CGDataProviderCreateWithCFData(platform.Foundation.CFBridgingRetain(ns) as platform.CoreFoundation.CFDataRef?)
                val cg = platform.CoreGraphics.CGFontCreateWithDataProvider(provider)
                platform.CoreText.CTFontManagerRegisterGraphicsFont(cg, null)
                pdfFontsRegistered += n
            }
        }
        return names.filterValues { platform.UIKit.UIFont.fontWithName(it, 10.0) != null }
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

    actual fun addCalendarEvent(title: String, startEpochMs: Long, durationMin: Int, location: String?, allDay: Boolean, onDone: (Boolean) -> Unit) {
        val store = platform.EventKit.EKEventStore()
        val save: () -> Boolean = {
            runCatching {
                val ev = platform.EventKit.EKEvent.eventWithEventStore(store)
                ev.title = title
                ev.startDate = platform.Foundation.NSDate.dateWithTimeIntervalSince1970(startEpochMs / 1000.0)
                ev.endDate = platform.Foundation.NSDate.dateWithTimeIntervalSince1970(startEpochMs / 1000.0 + durationMin * 60.0)
                ev.allDay = allDay
                location?.let { ev.location = it }
                ev.calendar = store.defaultCalendarForNewEvents
                ev.addAlarm(platform.EventKit.EKAlarm.alarmWithRelativeOffset(-86_400.0))
                store.saveEvent(ev, platform.EventKit.EKSpan.EKSpanThisEvent, null)
            }.getOrDefault(false)
        }
        store.requestAccessToEntityType(platform.EventKit.EKEntityType.EKEntityTypeEvent) { granted, _ ->
            val ok = granted && save()
            dispatch_async(dispatch_get_main_queue()) { onDone(ok) }
        }
    }

    actual fun makeSlideshowVideo(paths: List<String>, secondsEach: Double, onDone: (String?) -> Unit) {
        val images = paths.mapNotNull { platform.UIKit.UIImage.imageWithContentsOfFile(com.berkeozkul.babylog.photo.resolvePhotoPath(it)) }
        if (images.isEmpty()) { onDone(null); return }
        platform.darwin.dispatch_async(platform.darwin.dispatch_get_global_queue(0, 0u)) {
            val out = runCatching { writeSlideshow(images, secondsEach) }.getOrNull()
            dispatch_async(dispatch_get_main_queue()) { onDone(out) }
        }
    }

    actual fun shareVideo(path: String) {
        val activityVc = UIActivityViewController(activityItems = listOf(NSURL.fileURLWithPath(path)), applicationActivities = null)
        rootController()?.presentViewController(activityVc, animated = true, completion = null)
    }

    /** Kilit ekranı widget'ı App Group'tan okur. */
    actual fun publishEmergencyCard(values: Map<String, String>) {
        val g = platform.Foundation.NSUserDefaults(suiteName = "group.com.berkeozkul.babylog")
        values.forEach { (k, v) -> g.setObject(v, forKey = k) }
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

private const val VW = 1080
private const val VH = 1440
private const val FPS = 30

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
private fun writeSlideshow(images: List<platform.UIKit.UIImage>, secondsEach: Double): String? = kotlinx.cinterop.memScoped {
    val path = NSTemporaryDirectory() + "aylik_${platform.Foundation.NSDate().timeIntervalSince1970.toLong()}.mp4"
    platform.Foundation.NSFileManager.defaultManager.removeItemAtPath(path, null)
    val writer = platform.AVFoundation.AVAssetWriter.assetWriterWithURL(NSURL.fileURLWithPath(path), platform.AVFoundation.AVFileTypeMPEG4!!, null) ?: return null
    val settings = mapOf<Any?, Any?>(
        platform.AVFoundation.AVVideoCodecKey to platform.AVFoundation.AVVideoCodecTypeH264,
        platform.AVFoundation.AVVideoWidthKey to VW,
        platform.AVFoundation.AVVideoHeightKey to VH,
    )
    val input = platform.AVFoundation.AVAssetWriterInput.assetWriterInputWithMediaType(platform.AVFoundation.AVMediaTypeVideo!!, outputSettings = settings)
    val adaptor = platform.AVFoundation.AVAssetWriterInputPixelBufferAdaptor.assetWriterInputPixelBufferAdaptorWithAssetWriterInput(input, sourcePixelBufferAttributes = null)
    writer.addInput(input)
    if (!writer.startWriting()) return null
    writer.startSessionAtSourceTime(platform.CoreMedia.CMTimeMake(0, FPS))
    val per = (secondsEach * FPS).toLong().coerceAtLeast(1)
    fun append(img: platform.UIKit.UIImage, frame: Long): Boolean {
        val pbVar = alloc<platform.CoreVideo.CVPixelBufferRefVar>()
        platform.CoreVideo.CVPixelBufferCreate(null, VW.toULong(), VH.toULong(), platform.CoreVideo.kCVPixelFormatType_32ARGB, null, pbVar.ptr)
        val pb = pbVar.value ?: return false
        platform.CoreVideo.CVPixelBufferLockBaseAddress(pb, 0u)
        val ctx = platform.CoreGraphics.CGBitmapContextCreate(
            platform.CoreVideo.CVPixelBufferGetBaseAddress(pb), VW.toULong(), VH.toULong(), 8u,
            platform.CoreVideo.CVPixelBufferGetBytesPerRow(pb), platform.CoreGraphics.CGColorSpaceCreateDeviceRGB(),
            platform.CoreGraphics.CGImageAlphaInfo.kCGImageAlphaNoneSkipFirst.value,
        )
        platform.CoreGraphics.CGContextSetRGBFillColor(ctx, 0.0, 0.0, 0.0, 1.0)
        platform.CoreGraphics.CGContextFillRect(ctx, platform.CoreGraphics.CGRectMake(0.0, 0.0, VW.toDouble(), VH.toDouble()))
        // UIKit çizimi (fotoğrafın yönünü korur): CG koordinatını ters çevir.
        platform.CoreGraphics.CGContextTranslateCTM(ctx, 0.0, VH.toDouble())
        platform.CoreGraphics.CGContextScaleCTM(ctx, 1.0, -1.0)
        platform.UIKit.UIGraphicsPushContext(ctx)
        val (iw, ih) = img.size.useContents { width to height }
        val scale = minOf(VW / iw, VH / ih)
        val w = iw * scale; val h = ih * scale
        img.drawInRect(platform.CoreGraphics.CGRectMake((VW - w) / 2, (VH - h) / 2, w, h))
        platform.UIKit.UIGraphicsPopContext()
        platform.CoreGraphics.CGContextRelease(ctx)
        platform.CoreVideo.CVPixelBufferUnlockBaseAddress(pb, 0u)
        var wait = 0
        while (!input.readyForMoreMediaData && wait++ < 500) platform.posix.usleep(10_000u)
        val ok = adaptor.appendPixelBuffer(pb, withPresentationTime = platform.CoreMedia.CMTimeMake(frame, FPS))
        platform.CoreVideo.CVPixelBufferRelease(pb)
        return ok
    }
    images.forEachIndexed { i, img -> if (!append(img, i * per)) { writer.cancelWriting(); return null } }
    append(images.last(), images.size * per - 1)
    input.markAsFinished()
    writer.endSessionAtSourceTime(platform.CoreMedia.CMTimeMake(images.size * per, FPS))
    val sem = platform.darwin.dispatch_semaphore_create(0)
    writer.finishWritingWithCompletionHandler { platform.darwin.dispatch_semaphore_signal(sem) }
    platform.darwin.dispatch_semaphore_wait(sem, platform.darwin.DISPATCH_TIME_FOREVER)
    if (writer.status == platform.AVFoundation.AVAssetWriterStatusCompleted) path else null
}
