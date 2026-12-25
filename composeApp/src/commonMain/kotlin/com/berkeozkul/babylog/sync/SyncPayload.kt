package com.berkeozkul.babylog.sync

import com.berkeozkul.babylog.data.BackupData
import com.berkeozkul.babylog.data.KeyValueDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

const val SYNC_PREFIX = "sync_"

private val syncJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun normalizeInviteCode(value: String): String =
    value.uppercase().filter { it.isLetterOrDigit() }.take(6)

fun sanitizeForCloud(backupJson: String): String {
    val backup = syncJson.decodeFromString<BackupData>(backupJson)
    return syncJson.encodeToString(
        backup.copy(
            exportedAt = "",
            settings = backup.settings.filterNot { it.key.startsWith(SYNC_PREFIX) },
        )
    )
}

fun restoreLocalSyncSettings(remoteJson: String, localSettings: List<KeyValueDto>): String {
    val remote = syncJson.decodeFromString<BackupData>(remoteJson)
    val localSync = localSettings.filter { it.key.startsWith(SYNC_PREFIX) }
    return syncJson.encodeToString(
        remote.copy(settings = remote.settings.filterNot { it.key.startsWith(SYNC_PREFIX) } + localSync)
    )
}

/**
 * Üç yollu birleştirme: [base] iki cihazın en son anlaştığı durum, [local] bu cihaz, [remote] buluttaki.
 * Liste öğeleri kimlikleriyle eşleşir. Yerelde eklenen/değişen/silinen öğeler uzak duruma uygulanır;
 * uzakta yapılan değişiklikler korunur. Aynı öğe iki tarafta da değiştiyse yerel kazanır.
 * İki cihaz aynı yeni kimliği verdiyse yerel öğe yeni bir kimlik alır.
 */
fun mergeStates(base: String?, local: String, remote: String): String {
    val b = base?.let { runCatching { syncJson.parseToJsonElement(it).jsonObject }.getOrNull() }
    val l = syncJson.parseToJsonElement(local).jsonObject
    val r = syncJson.parseToJsonElement(remote).jsonObject
    val out = r.toMutableMap()
    l.forEach { (field, lv) ->
        val la = lv as? JsonArray ?: return@forEach
        val ra = r[field] as? JsonArray ?: JsonArray(emptyList())
        val ba = b?.get(field) as? JsonArray ?: JsonArray(emptyList())
        out[field] = mergeList(field, ba, la, ra)
    }
    return syncJson.encodeToString(JsonObject.serializer(), JsonObject(out))
}

/** [field] "care" ise tarih de kimliğin parçasıdır: aynı takviye her gün ayrı kayıttır (aşı, diş, gelişimde tarih değişebilir). */
internal fun identity(e: JsonElement, field: String): String? {
    val o = e as? JsonObject ?: return null
    o["id"]?.jsonPrimitive?.contentOrNull?.let { return "id:$it" }
    val key = o["key"]?.jsonPrimitive?.contentOrNull ?: return null
    val day = if (field == "care") ":" + o["date"]?.jsonPrimitive?.contentOrNull.orEmpty() else ""
    return "key:$key:${o["babyId"]?.jsonPrimitive?.contentOrNull ?: ""}$day"
}

private fun mergeList(field: String, base: JsonArray, local: JsonArray, remote: JsonArray): JsonArray {
    val bMap = base.associateBy { identity(it, field) }
    val lMap = local.associateBy { identity(it, field) }
    val result = LinkedHashMap<String?, JsonElement>()
    remote.forEach { result[identity(it, field)] = it }
    var maxId = (remote + local).mapNotNull { (it as? JsonObject)?.get("id")?.jsonPrimitive?.longOrNull }.maxOrNull() ?: 0L
    // yerelde silinenler (temelde vardı, yerelde yok) → uzaktan da kaldır (uzakta değişmediyse)
    bMap.forEach { (id, bv) -> if (id != null && id !in lMap && result[id] == bv) result.remove(id) }
    // yerelde eklenen veya değişenler
    local.forEach { lv ->
        val id = identity(lv, field)
        val bv = bMap[id]
        if (bv == lv) return@forEach // yerelde değişmedi → uzak hali geçerli
        val rv = result[id]
        if (bv == null && rv != null && rv != lv && id?.startsWith("id:") == true) {
            // iki cihaz aynı kimliği farklı kayıtlar için kullandı
            maxId += 1
            val moved = JsonObject((lv as JsonObject) + ("id" to JsonPrimitive(maxId)))
            result[identity(moved, field)] = moved
        } else result[id] = lv
    }
    return JsonArray(result.values.toList())
}

/**
 * Aileye katılırken "Aileye ekle": bu telefondaki kayıtları aile verisine ekler.
 * Yerel bebek, adı aynıysa ailedeki bebekle, değilse ailedeki ilk bebekle eşleşir.
 * Aynı bebek + tür + zaman damgalı (aynı gün/anahtar) kopyalar atlanır; eklenenler yeni kimlik alır.
 */
fun mergeLocalIntoFamily(remoteJson: String, localJson: String): String {
    val r = syncJson.decodeFromString<BackupData>(remoteJson)
    val l = syncJson.decodeFromString<BackupData>(localJson)
    var maxBaby = r.babies.maxOfOrNull { it.id } ?: 0L
    val addedBabies = mutableListOf<com.berkeozkul.babylog.data.BabyDto>()
    val babyMap = l.babies.associate { lb ->
        val match = r.babies.firstOrNull { it.name.trim().equals(lb.name.trim(), true) } ?: r.babies.firstOrNull()
        lb.id to (match?.id ?: (++maxBaby).also { addedBabies += lb.copy(id = it) })
    }
    val fallback = r.babies.firstOrNull()?.id ?: addedBabies.firstOrNull()?.id ?: 0L
    fun map(id: Long) = babyMap[id] ?: fallback

    var maxEvent = r.events.maxOfOrNull { it.id } ?: 0L
    val evKeys = r.events.map { Triple(it.babyId, it.type, it.at) }.toMutableSet()
    val events = r.events + l.events.mapNotNull { e ->
        val m = e.copy(babyId = map(e.babyId))
        if (!evKeys.add(Triple(m.babyId, m.type, m.at))) null else m.copy(id = ++maxEvent)
    }
    var maxGrowth = r.growth.maxOfOrNull { it.id } ?: 0L
    val gKeys = r.growth.map { it.babyId to it.date }.toMutableSet()
    val growth = r.growth + l.growth.mapNotNull { g ->
        val m = g.copy(babyId = map(g.babyId))
        if (!gKeys.add(m.babyId to m.date)) null else m.copy(id = ++maxGrowth)
    }
    fun keyDates(rl: List<com.berkeozkul.babylog.data.KeyDateDto>, ll: List<com.berkeozkul.babylog.data.KeyDateDto>): List<com.berkeozkul.babylog.data.KeyDateDto> {
        val keys = rl.map { it.babyId to it.key }.toMutableSet()
        return rl + ll.map { it.copy(babyId = map(it.babyId)) }.filter { keys.add(it.babyId to it.key) }
    }
    // Takviyeler her gün ayrı kayıttır: tarih de karşılaştırılır.
    val careKeys = r.care.map { Triple(it.babyId, it.key, it.date) }.toMutableSet()
    val care = r.care + l.care.map { it.copy(babyId = map(it.babyId)) }.filter { careKeys.add(Triple(it.babyId, it.key, it.date)) }
    var maxMs = r.milestones.maxOfOrNull { it.id } ?: 0L
    val msKeys = r.milestones.map { Triple(it.babyId, it.title, it.date) }.toMutableSet()
    val milestones = r.milestones + l.milestones.mapNotNull { m0 ->
        val m = m0.copy(babyId = map(m0.babyId))
        if (!msKeys.add(Triple(m.babyId, m.title, m.date))) null else m.copy(id = ++maxMs)
    }
    var maxDoc = r.doctorItems.maxOfOrNull { it.id } ?: 0L
    val docKeys = r.doctorItems.map { Triple(it.babyId, it.kind, it.text) }.toMutableSet()
    val doctor = r.doctorItems + l.doctorItems.mapNotNull { d0 ->
        val d = d0.copy(babyId = map(d0.babyId))
        if (!docKeys.add(Triple(d.babyId, d.kind, d.text))) null else d.copy(id = ++maxDoc)
    }
    var maxMilk = r.milkBags.maxOfOrNull { it.id } ?: 0L
    val milkKeys = r.milkBags.map { it.storedAt }.toMutableSet()
    val milk = r.milkBags + l.milkBags.filter { milkKeys.add(it.storedAt) }.map { it.copy(id = ++maxMilk) }
    return syncJson.encodeToString(
        r.copy(
            babies = r.babies + addedBabies, events = events, growth = growth,
            vaccines = keyDates(r.vaccines, l.vaccines), care = care, teeth = keyDates(r.teeth, l.teeth), dev = keyDates(r.dev, l.dev),
            milestones = milestones, doctorItems = doctor, milkBags = milk,
        )
    )
}

/** Telefondaki bebek kaydı sayısı (olay + ölçüm + anı). */
fun localRecordCount(localJson: String): Int = runCatching {
    val l = syncJson.decodeFromString<BackupData>(localJson)
    l.events.size + l.growth.size + l.milestones.size
}.getOrDefault(0)

/** Anne bölümünün kayıt türleri; anne bölümü gizliyken aileyle paylaşılmaz. */
val MOM_EVENT_TYPES = setOf("PERIOD", "MOMSLEEP", "MOOD", "RECOVERY", "EPDS", "WATER")
const val MOM_PRIVATE_DEVICE = "mom_private_device"

fun stripMom(cloudJson: String): String {
    val b = syncJson.decodeFromString<BackupData>(cloudJson)
    return syncJson.encodeToString(
        b.copy(events = b.events.filterNot { it.type in MOM_EVENT_TYPES }, care = b.care.filterNot { it.key.startsWith("mom_") })
    )
}

private val shrinkCache = mutableMapOf<Int, String>()
private const val CLOUD_PHOTO_EDGE = 720

internal fun shrunk(b64: String): String =
    shrinkCache.getOrPut(b64.hashCode()) { com.berkeozkul.babylog.photo.shrinkPhotoBase64(b64, CLOUD_PHOTO_EDGE) ?: b64 }

/** Buluta giden durumdaki gömülü fotoğrafları (bebek profili, ilkler) küçültür. */
fun shrinkPhotosForCloud(json: String): String {
    val data = syncJson.decodeFromString<BackupData>(json)
    return syncJson.encodeToString(
        data.copy(
            settings = data.settings.map { kv ->
                if (kv.key.startsWith("baby_photo_") && kv.value.startsWith("data:")) kv.copy(value = "data:" + shrunk(kv.value.removePrefix("data:"))) else kv
            },
            milestones = data.milestones.map { m -> m.photoData?.let { m.copy(photoData = shrunk(it)) } ?: m },
        )
    )
}
