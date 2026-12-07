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
        out[field] = mergeList(ba, la, ra)
    }
    return syncJson.encodeToString(JsonObject.serializer(), JsonObject(out))
}

private fun identity(e: JsonElement): String? {
    val o = e as? JsonObject ?: return null
    o["id"]?.jsonPrimitive?.contentOrNull?.let { return "id:$it" }
    val key = o["key"]?.jsonPrimitive?.contentOrNull ?: return null
    return "key:$key:${o["babyId"]?.jsonPrimitive?.contentOrNull ?: ""}"
}

private fun mergeList(base: JsonArray, local: JsonArray, remote: JsonArray): JsonArray {
    val bMap = base.associateBy { identity(it) }
    val lMap = local.associateBy { identity(it) }
    val result = LinkedHashMap<String?, JsonElement>()
    remote.forEach { result[identity(it)] = it }
    var maxId = (remote + local).mapNotNull { (it as? JsonObject)?.get("id")?.jsonPrimitive?.longOrNull }.maxOrNull() ?: 0L
    // yerelde silinenler (temelde vardı, yerelde yok) → uzaktan da kaldır (uzakta değişmediyse)
    bMap.forEach { (id, bv) -> if (id != null && id !in lMap && result[id] == bv) result.remove(id) }
    // yerelde eklenen veya değişenler
    local.forEach { lv ->
        val id = identity(lv)
        val bv = bMap[id]
        if (bv == lv) return@forEach // yerelde değişmedi → uzak hali geçerli
        val rv = result[id]
        if (bv == null && rv != null && rv != lv && id?.startsWith("id:") == true) {
            // iki cihaz aynı kimliği farklı kayıtlar için kullandı
            maxId += 1
            val moved = JsonObject((lv as JsonObject) + ("id" to JsonPrimitive(maxId)))
            result[identity(moved)] = moved
        } else result[id] = lv
    }
    return JsonArray(result.values.toList())
}
