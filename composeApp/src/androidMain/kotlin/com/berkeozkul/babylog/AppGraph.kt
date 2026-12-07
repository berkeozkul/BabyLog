package com.berkeozkul.babylog

import android.content.Context
import com.berkeozkul.babylog.data.DriverFactory
import com.berkeozkul.babylog.data.Repository

/**
 * Uygulama ve widget aynı Repository (dolayısıyla aynı SQLite bağlantısı)
 * üzerinden çalışsın diye süreç genelinde tekil tutulur — böylece widget'tan
 * eklenen kayıt, açık olan uygulama ekranına da anında yansır.
 */
object AppGraph {
    @Volatile
    private var repository: Repository? = null

    fun repository(context: Context): Repository =
        repository ?: synchronized(this) {
            repository ?: Repository(DriverFactory(context.applicationContext))
                .also { repository = it }
        }
}
