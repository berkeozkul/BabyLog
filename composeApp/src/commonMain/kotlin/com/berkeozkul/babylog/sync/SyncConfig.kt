package com.berkeozkul.babylog.sync

/**
 * Supabase project used for family sync. Fill these in once; users then only
 * see "create family" / "join with code". The anon key is a public client key
 * (row-level security on the server protects the data).
 */
object SyncConfig {
    const val SUPABASE_URL = "https://phyxesxeouqtbyusovwk.supabase.co"
    const val SUPABASE_ANON_KEY = "sb_publishable_XJA5ojKmPuMJsdQi04gYuw_G-RxI7Hc"
    val isConfigured: Boolean get() = SUPABASE_URL.isNotBlank() && SUPABASE_ANON_KEY.isNotBlank()
}
