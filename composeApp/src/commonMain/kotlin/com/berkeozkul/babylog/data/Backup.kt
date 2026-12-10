package com.berkeozkul.babylog.data

import kotlinx.serialization.Serializable

/** Yedek dosyasının JSON şeması. Sürüm ileride şema değişirse uyum için. */
@Serializable
data class BackupData(
    val version: Int = 1,
    val exportedAt: String = "",
    val babies: List<BabyDto> = emptyList(),
    val events: List<EventDto> = emptyList(),
    val growth: List<GrowthDto> = emptyList(),
    val vaccines: List<KeyDateDto> = emptyList(),
    val settings: List<KeyValueDto> = emptyList(),
    val milestones: List<MilestoneDto> = emptyList(),
    val care: List<KeyDateDto> = emptyList(),
    val teeth: List<KeyDateDto> = emptyList(),
    val dev: List<KeyDateDto> = emptyList(),
    val milkBags: List<MilkBagDto> = emptyList(),
    val doctorItems: List<DoctorItemDto> = emptyList(),
)

@Serializable
data class MilkBagDto(val id: Long, val ml: Long, val storedAt: String, val location: String)

@Serializable
data class DoctorItemDto(
    val id: Long,
    val babyId: Long = 0,
    val kind: String,
    val text: String,
    val date: String,
    val done: Long,
    val meta: String? = null,
)

@Serializable
data class BabyDto(val id: Long, val name: String, val birthDate: String, val gender: String?)

@Serializable
data class EventDto(val id: Long, val babyId: Long = 0, val type: String, val at: String, val detail: String?, val author: String? = null)

@Serializable
data class GrowthDto(val id: Long, val babyId: Long = 0, val date: String, val heightCm: Double?, val weightKg: Double?, val headCm: Double? = null, val place: String? = null)

@Serializable
data class MilestoneDto(
    val id: Long,
    val babyId: Long = 0,
    val title: String,
    val date: String,
    val note: String?,
    val photoPath: String?,
    val photoData: String? = null,
)

internal fun embedMilestonePhotos(
    milestones: List<MilestoneDto>,
    readBase64: (String) -> String?,
): List<MilestoneDto> = milestones.map { item ->
    item.copy(photoData = item.photoPath?.let { readBase64(com.berkeozkul.babylog.photo.resolvePhotoPath(it)) })
}

internal fun restoreMilestonePhotos(
    milestones: List<MilestoneDto>,
    writeBase64: (fileName: String, data: String) -> String?,
): List<MilestoneDto> = milestones.map { item ->
    val restoredPath = item.photoData?.let { writeBase64("milestone-${item.id}.jpg", it) }
    item.copy(photoPath = restoredPath ?: item.photoPath, photoData = null)
}

@Serializable
data class KeyDateDto(val key: String, val date: String, val babyId: Long = 0)

@Serializable
data class KeyValueDto(val key: String, val value: String)
