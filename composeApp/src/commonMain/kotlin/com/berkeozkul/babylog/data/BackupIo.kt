package com.berkeozkul.babylog.data

/** Yedek dosyasını paylaşır (dışa aktar) ve seçilen dosyanın içeriğini okur (içe al). */
expect class BackupIo {
    fun shareBackup(fileName: String, content: String)
    fun shareText(fileName: String, content: String, mimeType: String)
    fun shareMessage(text: String)
    /** Tek sayfalık A4 PDF çizer ve paylaşım menüsünü açar. */
    /** PNG olarak paylaşır (ör. ay dönümü hikâyesi). */
    fun shareImage(fileName: String, image: androidx.compose.ui.graphics.ImageBitmap)
    /** Fotoğrafı aslı gibi telefonun galerisine kaydeder (BabyLog albümü). */
    fun savePhotoToGallery(path: String, onDone: (Boolean) -> Unit)
    /** Fotoğraf dosyasını paylaşım menüsüyle paylaşır. */
    fun sharePhoto(path: String)
    fun sharePdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc)
    /** PDF'i cihaza kaydeder; onDone kaydedilen yeri (ya da başarısızsa null) bildirir. */
    fun savePdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc, onDone: (String?) -> Unit)
    /** Sistem yazdırma ekranını açar. */
    fun printPdf(fileName: String, doc: com.berkeozkul.babylog.report.PdfDoc)
    fun pickBackup(onContent: (String?) -> Unit)
}
