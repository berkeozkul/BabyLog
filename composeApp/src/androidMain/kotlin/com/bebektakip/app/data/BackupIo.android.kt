package com.bebektakip.app.data

import android.content.Intent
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
