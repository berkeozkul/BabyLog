package com.bebektakip.app.data

/** Yedek dosyasını paylaşır (dışa aktar) ve seçilen dosyanın içeriğini okur (içe al). */
expect class BackupIo {
    fun shareBackup(fileName: String, content: String)
    fun shareText(fileName: String, content: String, mimeType: String)
    fun shareMessage(text: String)
    fun pickBackup(onContent: (String?) -> Unit)
}
