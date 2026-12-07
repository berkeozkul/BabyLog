package com.berkeozkul.babylog.data

import app.cash.sqldelight.db.SqlDriver

expect class DriverFactory {
    fun createDriver(): SqlDriver
    fun readPhotoBase64(path: String): String?
    fun writePhotoBase64(fileName: String, data: String): String?
}
