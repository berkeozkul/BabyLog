package com.berkeozkul.babylog.sync

import com.berkeozkul.babylog.data.BackupData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private val deltaJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Bulutta fotoğraf yerine duran başvuru: "blob:<özet>". */
const val BLOB_REF = "blob:"
private const val DATA_PREFIX = "data:"
/** Bu boyuttan küçük gömülü değerler (ör. küçük simgeler) durumun içinde kalır. */
private const val BLOB_MIN = 2_000

/** Kararlı 64 bit FNV-1a özeti (onaltılık). */
fun blobHash(s: String): String {
    var h = -0x340d631b7bdddcdbL
    for (c in s) { h = h xor c.code.toLong(); h *= 0x100000001b3L }
    return h.toULong().toString(16).padStart(16, '0')
}

/**
 * Gömülü fotoğrafları "blob:<özet>" ile değiştirir. [toRef] base64'ü alır, bulut özetini döndürür
 * (küçültme ve yerel kayıt çağıranın işidir).
 */
suspend fun blobify(json: String, toRef: suspend (String) -> String): String {
    val d = deltaJson.decodeFromString<BackupData>(json)
    return deltaJson.encodeToString(BackupData.serializer(), d.copy(
        settings = d.settings.map { kv ->
            if (kv.value.startsWith(DATA_PREFIX) && kv.value.length > BLOB_MIN) kv.copy(value = BLOB_REF + toRef(kv.value.removePrefix(DATA_PREFIX))) else kv
        },
        milestones = d.milestones.map { m ->
            val p = m.photoData
            if (p != null && !p.startsWith(BLOB_REF) && p.length > BLOB_MIN) m.copy(photoData = BLOB_REF + toRef(p)) else m
        },
    ))
}

/** Durumdaki tüm fotoğraf başvuruları. */
fun blobRefs(json: String): Set<String> {
    val d = deltaJson.decodeFromString<BackupData>(json)
    return (d.settings.map { it.value } + d.milestones.mapNotNull { it.photoData })
        .filter { it.startsWith(BLOB_REF) }.map { it.removePrefix(BLOB_REF) }.toSet()
}

/** Başvuruları yeniden gömülü veriye çevirir; [get] her özet için base64 vermelidir. */
suspend fun resolveBlobs(json: String, get: suspend (String) -> String): String {
    if (BLOB_REF !in json) return json
    val d = deltaJson.decodeFromString<BackupData>(json)
    return deltaJson.encodeToString(BackupData.serializer(), d.copy(
        settings = d.settings.map { kv -> if (kv.value.startsWith(BLOB_REF)) kv.copy(value = DATA_PREFIX + get(kv.value.removePrefix(BLOB_REF))) else kv },
        milestones = d.milestones.map { m -> m.photoData?.takeIf { it.startsWith(BLOB_REF) }?.let { m.copy(photoData = get(it.removePrefix(BLOB_REF))) } ?: m },
    ))
}

/**
 * [base] → [next] yaması: listeler kimlikle karşılaştırılır (u: eklenen/değişen, d: silinen kimlikler,
 * n: sonraki öğe sayısı, uygulayan taraf doğrulamak için kullanır); diğer alanlar "s" ile bütün gönderilir.
 */
fun diffStates(base: String, next: String): String {
    val b = deltaJson.parseToJsonElement(base).jsonObject
    val n = deltaJson.parseToJsonElement(next).jsonObject
    val arrays = mutableMapOf<String, JsonElement>()
    val sets = mutableMapOf<String, JsonElement>()
    n.forEach { (field, nv) ->
        val bv = b[field]
        if (bv == nv) return@forEach
        val na = nv as? JsonArray
        val ba = bv as? JsonArray ?: JsonArray(emptyList())
        if (na == null || (na + ba).any { identity(it, field) == null }) { sets[field] = nv; return@forEach }
        val bMap = ba.associateBy { identity(it, field) }
        val nIds = na.map { identity(it, field) }.toSet()
        arrays[field] = buildJsonObject {
            put("u", JsonArray(na.filter { bMap[identity(it, field)] != it }))
            put("d", JsonArray(ba.mapNotNull { identity(it, field) }.filter { it !in nIds }.map { JsonPrimitive(it) }))
            put("n", JsonPrimitive(na.size))
        }
    }
    return deltaJson.encodeToString(JsonObject.serializer(), buildJsonObject {
        put("a", JsonObject(arrays)); put("s", JsonObject(sets))
    })
}

/** Yamaları sırayla uygular; öğe sayısı tutmazsa null (çağıran tam durumu çeker). */
fun applyPatches(base: String, patches: List<JsonObject>): String? = runCatching {
    val out = deltaJson.parseToJsonElement(base).jsonObject.toMutableMap()
    for (p in patches) {
        p["s"]?.jsonObject?.forEach { (k, v) -> out[k] = v }
        p["a"]?.jsonObject?.forEach { (field, change) ->
            val c = change.jsonObject
            val list = LinkedHashMap<String?, JsonElement>()
            (out[field] as? JsonArray).orEmpty().forEach { list[identity(it, field)] = it }
            c["d"]?.let { it as JsonArray }?.forEach { list.remove(it.jsonPrimitive.contentOrNull) }
            c["u"]?.let { it as JsonArray }?.forEach { list[identity(it, field)] = it }
            if (list.size != c["n"]?.jsonPrimitive?.intOrNull) return null
            out[field] = JsonArray(list.values.toList())
        }
    }
    deltaJson.encodeToString(JsonObject.serializer(), JsonObject(out))
}.getOrNull()
