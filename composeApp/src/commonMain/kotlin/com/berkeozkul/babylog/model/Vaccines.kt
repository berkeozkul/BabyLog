package com.berkeozkul.babylog.model

import kotlinx.datetime.plus

/**
 * T.C. Sağlık Bakanlığı çocukluk dönemi aşı takvimi (özet).
 * monthDue: doğumdan itibaren ay cinsinden önerilen zaman.
 */
data class VaccineDef(val key: String, val name: String, val monthDue: Int, val kind: String = "Aşı", val note: String? = null)

val VACCINE_SCHEDULE: List<VaccineDef> = listOf(
    VaccineDef("hepb_0", "Hepatit B — 1. doz", 0, note = "İlk 24 saat içinde, genelde hastanede"),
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

/** Aşı dışındaki rutin yenidoğan uygulamaları, taramalar ve destekler (aşı sayacına girmez). */
val NEWBORN_CARE: List<VaccineDef> = listOf(
    VaccineDef("kvit_0", "K vitamini", 0, "Uygulama", "Doğumdan hemen sonra, kas içi tek doz (kanamayı önler)"),
    VaccineDef("goz_0", "Göz damlası / merhem", 0, "Uygulama", "Doğumda, enfeksiyondan korunma"),
    VaccineDef("topuk_0", "Topuk kanı taraması", 0, "Tarama", "24–72. saat; sonucu için aile hekimi gerekirse tekrar alır"),
    VaccineDef("isitme_0", "Yenidoğan işitme taraması", 0, "Tarama", "Taburcu olmadan önce ya da ilk ay içinde"),
    VaccineDef("dvit_0", "D vitamini damlası başlangıcı", 0, "Destek", "2. haftadan itibaren her gün 400 IU, en az 1 yaşına kadar"),
    VaccineDef("kalca_1", "Kalça ultrasonu (DDH taraması)", 1, "Tarama", "4–6. haftada"),
    VaccineDef("demir_4", "Demir desteği başlangıcı", 4, "Destek", "4. aydan itibaren, 1 yaşına kadar"),
    VaccineDef("goz_6", "Göz taraması (kırmızı refle)", 6, "Tarama", "Aile hekimi kontrollerinde"),
)

/** Aşı takviminin ve raporun ortak kaynağı: bir aşının planlanan tarihi, yapıldığı tarih ve gecikip gecikmediği. */
data class VaccineStatus(val def: VaccineDef, val due: kotlinx.datetime.LocalDate, val doneDate: String?, val overdue: Boolean)

fun vaccineStatuses(birth: kotlinx.datetime.LocalDate, done: Map<String, String>, today: kotlinx.datetime.LocalDate): List<VaccineStatus> =
    (VACCINE_SCHEDULE + NEWBORN_CARE).filter { it.kind == "Aşı" }.sortedBy { it.monthDue }.map { v ->
        val due = birth.plus(kotlinx.datetime.DatePeriod(months = v.monthDue))
        VaccineStatus(v, due, done[v.key], done[v.key] == null && due < today)
    }
