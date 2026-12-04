package com.bebektakip.app.sync

import com.bebektakip.app.data.BackupData
import com.bebektakip.app.data.KeyValueDto
import kotlinx.serialization.json.Json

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
