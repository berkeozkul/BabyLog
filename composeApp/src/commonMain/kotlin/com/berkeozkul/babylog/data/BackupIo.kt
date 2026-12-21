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
    /** Telefonun takvimine etkinlik ekler (bir gün önce hatırlatmalı). onDone: eklendi/açıldı mı. */
    fun addCalendarEvent(title: String, startEpochMs: Long, durationMin: Int, location: String?, allDay: Boolean, onDone: (Boolean) -> Unit)
    /** Fotoğraflardan kare başına [secondsEach] sn'lik MP4 yapar; onDone dosya yolu (başarısızsa null). */
    fun makeSlideshowVideo(paths: List<String>, secondsEach: Double, onDone: (String?) -> Unit)
    fun shareVideo(path: String)
    /** Acil kart bilgisini widget'ların okuyacağı yere yazar ve widget'ları yeniler. */
    fun publishEmergencyCard(values: Map<String, String>)
}
