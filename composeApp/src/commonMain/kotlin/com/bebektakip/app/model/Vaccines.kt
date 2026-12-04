package com.bebektakip.app.model

/**
 * T.C. Sağlık Bakanlığı çocukluk dönemi aşı takvimi (özet).
 * monthDue: doğumdan itibaren ay cinsinden önerilen zaman.
 */
data class VaccineDef(val key: String, val name: String, val monthDue: Int)

val VACCINE_SCHEDULE: List<VaccineDef> = listOf(
    VaccineDef("hepb_0", "Hepatit B — 1. doz", 0),
    VaccineDef("hepb_1", "Hepatit B — 2. doz", 1),
    VaccineDef("bcg_2", "BCG (Verem)", 2),
    VaccineDef("dabt_2", "DaBT-İPA-Hib — 1. doz", 2),
    VaccineDef("kpa_2", "KPA (Zatürre) — 1. doz", 2),
    VaccineDef("dabt_4", "DaBT-İPA-Hib — 2. doz", 4),
    VaccineDef("kpa_4", "KPA (Zatürre) — 2. doz", 4),
    VaccineDef("hepb_6", "Hepatit B — 3. doz", 6),
    VaccineDef("dabt_6", "DaBT-İPA-Hib — 3. doz", 6),
    VaccineDef("opa_6", "OPA (Çocuk Felci) — 1. doz", 6),
    VaccineDef("kkk_12", "KKK (Kızamık) — 1. doz", 12),
    VaccineDef("kpa_12", "KPA (Zatürre) — pekiştirme", 12),
    VaccineDef("sucicegi_12", "Suçiçeği", 12),
    VaccineDef("dabt_18", "DaBT-İPA-Hib — pekiştirme", 18),
    VaccineDef("opa_18", "OPA (Çocuk Felci) — 2. doz", 18),
    VaccineDef("hepa_18", "Hepatit A — 1. doz", 18),
    VaccineDef("hepa_24", "Hepatit A — 2. doz", 24),
    VaccineDef("kkk_48", "KKK (Kızamık) — 2. doz", 48),
    VaccineDef("dabt_48", "DaBT-İPA — pekiştirme", 48),
)
