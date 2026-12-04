package com.bebektakip.app.sync

/**
 * Supabase project used for family sync. Fill these in once; users then only
 * see "create family" / "join with code". The anon key is a public client key
 * (row-level security on the server protects the data).
 */
object SyncConfig {
    const val SUPABASE_URL = ""
    const val SUPABASE_ANON_KEY = ""
    val isConfigured: Boolean get() = SUPABASE_URL.isNotBlank() && SUPABASE_ANON_KEY.isNotBlank()
}
