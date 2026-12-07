package com.berkeozkul.babylog.data

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackupMediaTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun oldBackupWithoutPhotoDataRemainsReadable() {
        val oldJson = """{"version":2,"milestones":[{"id":7,"title":"İlk adım","date":"2026-12-01","note":null,"photoPath":"/old/photo.jpg"}]}"""
        val decoded = json.decodeFromString<BackupData>(oldJson)
        assertNull(decoded.milestones.single().photoData)
    }

    @Test
    fun exportEmbedsPhotoAndImportCreatesNewLocalPath() {
        val milestone = MilestoneDto(7, 1, "İlk adım", "2026-12-01", null, "/local/photo.jpg")
        val embedded = embedMilestonePhotos(listOf(milestone)) { path -> if (path == "/local/photo.jpg") "aGVsbG8=" else null }
        assertEquals("aGVsbG8=", embedded.single().photoData)

        val restored = restoreMilestonePhotos(embedded) { fileName, data -> "/new/$fileName:$data" }
        assertEquals("/new/milestone-7.jpg:aGVsbG8=", restored.single().photoPath)
    }
}
