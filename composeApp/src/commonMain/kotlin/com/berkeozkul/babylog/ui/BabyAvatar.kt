package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.berkeozkul.babylog.data.Repository

/** Baby profile photos, stored as settings ("baby_photo_<id>") so no schema change is needed. */
object BabyPhotos {
    private val loaded = mutableStateMapOf<Long, String>()
    private fun key(id: Long) = "baby_photo_$id"
    fun path(id: Long): String? = loaded[id]?.ifBlank { null }
    suspend fun load(repo: Repository, id: Long, force: Boolean = false) { if (force || id !in loaded) loaded[id] = repo.getSetting(key(id)).orEmpty() }
    suspend fun set(repo: Repository, id: Long, path: String?) { repo.setSetting(key(id), path.orEmpty()); loaded[id] = path.orEmpty() }
}

@Composable
internal fun BabyAvatar(repo: Repository, babyId: Long, name: String, size: Int = 40) {
    val c = LocalBebekColors.current
    val version by repo.photosVersion.collectAsState()
    LaunchedEffect(babyId, version) { BabyPhotos.load(repo, babyId, force = version > 0) }
    val photo = BabyPhotos.path(babyId)
    Box(Modifier.size(size.dp).clip(CircleShape).background(c.actionContainer), contentAlignment = Alignment.Center) {
        if (photo != null) AsyncImage(com.berkeozkul.babylog.photo.photoUri(photo), name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text(name.take(1).uppercase(), fontSize = (size * 0.4).sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
    }
}
