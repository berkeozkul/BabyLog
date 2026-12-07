package com.berkeozkul.babylog.sync

import com.berkeozkul.babylog.data.BackupData
import com.berkeozkul.babylog.data.KeyValueDto
import com.berkeozkul.babylog.data.MilestoneDto
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SyncPayloadTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun inviteCodeIsNormalizedForHumanInput() {
        assertEquals("AB12CD", normalizeInviteCode(" ab-12 cd "))
    }

    @Test
    fun cloudPayloadNeverContainsLocalSyncCredentials() {
        val backup = BackupData(
            settings = listOf(
                KeyValueDto("theme", "dark"),
                KeyValueDto("sync_access_token", "secret"),
                KeyValueDto("sync_project_url", "https://example.test"),
            )
        )

        val sanitized = json.decodeFromString<BackupData>(sanitizeForCloud(json.encodeToString(backup)))

        assertEquals(listOf(KeyValueDto("theme", "dark")), sanitized.settings)
        assertFalse(json.encodeToString(sanitized).contains("secret"))
    }

    @Test
    fun exportTimestampDoesNotMakeUnchangedDataLookDirty() {
        val first = json.encodeToString(BackupData(exportedAt = "2026-12-02T10:00:00"))
        val second = json.encodeToString(BackupData(exportedAt = "2026-12-02T10:00:05"))

        assertEquals(sanitizeForCloud(first), sanitizeForCloud(second))
    }

    @Test
    fun cloudPayloadKeepsMilestonePhotoData() {
        val backup = BackupData(
            milestones = listOf(MilestoneDto(1, 1, "İlk adım", "2026-12-01", null, "/local.jpg", "aGVsbG8="))
        )
        val sanitized = json.decodeFromString<BackupData>(sanitizeForCloud(json.encodeToString(backup)))
        assertEquals("aGVsbG8=", sanitized.milestones.single().photoData)
    }

    @Test
    fun localSyncCredentialsSurviveRemoteImport() {
        val remote = BackupData(settings = listOf(KeyValueDto("theme", "light")))
        val local = listOf(
            KeyValueDto("sync_access_token", "secret"),
            KeyValueDto("sync_family_code", "ABC123"),
        )

        val restored = json.decodeFromString<BackupData>(
            restoreLocalSyncSettings(json.encodeToString(remote), local)
        )

        assertEquals("secret", restored.settings.first { it.key == "sync_access_token" }.value)
        assertEquals("light", restored.settings.first { it.key == "theme" }.value)
    }
}
