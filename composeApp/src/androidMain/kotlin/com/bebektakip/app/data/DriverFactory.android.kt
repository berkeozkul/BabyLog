package com.bebektakip.app.data

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.bebektakip.app.db.BebekDb
import android.util.Base64
import java.io.File

actual class DriverFactory(private val context: Context) {
    actual fun createDriver(): SqlDriver =
        AndroidSqliteDriver(BebekDb.Schema, context, "bebek.db")

    actual fun readPhotoBase64(path: String): String? = runCatching {
        Base64.encodeToString(File(path).readBytes(), Base64.NO_WRAP)
    }.getOrNull()

    actual fun writePhotoBase64(fileName: String, data: String): String? = runCatching {
        val directory = File(context.filesDir, "photos").apply { mkdirs() }
        File(directory, fileName).apply { writeBytes(Base64.decode(data, Base64.DEFAULT)) }.absolutePath
    }.getOrNull()
}
