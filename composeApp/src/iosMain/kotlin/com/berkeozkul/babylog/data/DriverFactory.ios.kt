package com.berkeozkul.babylog.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.berkeozkul.babylog.db.BebekDb
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.base64EncodedStringWithOptions
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile

actual class DriverFactory {
    actual fun createDriver(): SqlDriver =
        NativeSqliteDriver(BebekDb.Schema, "bebek.db")

    actual fun readPhotoBase64(path: String): String? =
        NSData.dataWithContentsOfFile(path)?.base64EncodedStringWithOptions(0u)

    actual fun writePhotoBase64(fileName: String, data: String): String? {
        val decoded = NSData.create(base64EncodedString = data, options = 0u) ?: return null
        val directory = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String
        val path = "$directory/$fileName"
        return if (decoded.writeToFile(path, atomically = true)) path else null
    }
}
