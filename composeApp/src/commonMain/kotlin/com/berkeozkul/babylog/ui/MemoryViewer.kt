package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.db.Milestone
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate

/**
 * Anı ayrıntısı: fotoğraf tam ekran, iki parmakla ya da çift dokunarak büyütülür.
 * Altta İndir (galeriye, aslı gibi), Paylaş ve Sil.
 */
@Composable
internal fun MemoryViewer(
    m: Milestone,
    kindLabel: String,
    note: String?,
    backupIo: BackupIo?,
    onClose: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalBebekColors.current
    var confirmDelete by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var chrome by remember { mutableStateOf(true) }
    LaunchedEffect(toast) { if (toast != null) { delay(2500); toast = null } }
    val date = runCatching { LocalDate.parse(m.date) }.getOrNull()
    val dateText = date?.let { "${trLongDate(it)} ${it.year}" }.orEmpty()
    val photo = m.photoPath

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Box(Modifier.fillMaxSize().background(if (photo != null) Color.Black else c.background)) {
            if (photo != null) {
                ZoomableImage(com.berkeozkul.babylog.photo.photoUri(photo), m.title, onTap = { chrome = !chrome })
            } else {
                Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(BebekIcons.line(BebekIcons.Heart), null, tint = c.action, modifier = Modifier.size(32.dp))
                    }
                }
            }

            // Üst çubuk
            if (chrome) Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .background(if (photo != null) Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)) else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)))
                    .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ink = if (photo != null) Color.White else c.textStrong
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(BebekIcons.line(BebekIcons.Close), "Kapat", tint = ink, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(m.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
                    Text(listOf(kindLabel, dateText).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 13.sp, color = ink.copy(alpha = .75f))
                }
            }

            // Alt kısım: not + işlemler
            if (chrome) Column(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .background(if (photo != null) Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))) else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)))
                    .windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
            ) {
                val ink = if (photo != null) Color.White else c.textStrong
                if (photo == null) {
                    Text(m.title, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = ink)
                    Text(dateText, fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                }
                note?.let { Text(it, fontSize = 15.sp, lineHeight = 22.sp, color = ink.copy(alpha = .9f), modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (photo != null && backupIo != null) {
                        ViewerAction(BebekIcons.line("M12 4 v11M7 10 l5 5 5 -5M5 20 h14"), "İndir", photo != null, Modifier.weight(1f)) {
                            backupIo.savePhotoToGallery(photo) { ok -> toast = if (ok) "Galeriye kaydedildi" else "Kaydedilemedi · izinleri kontrol edin" }
                        }
                        ViewerAction(BebekIcons.line(BebekIcons.Upload), "Paylaş", photo != null, Modifier.weight(1f)) { photo?.let { backupIo.sharePhoto(com.berkeozkul.babylog.photo.resolvePhotoPath(it)) } }
                    }
                    ViewerAction(BebekIcons.line("M4 7 h16M10 11 v6M14 11 v6M6 7 l1 12 a2 2 0 0 0 2 2 h6 a2 2 0 0 0 2 -2 l1 -12M9 7 V4 h6 v3"), "Sil", photo != null, Modifier.weight(1f), danger = true) { confirmDelete = true }
                }
            }

            toast?.let {
                Text(
                    it, color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(10.dp)).background(Color(0xE6202522)).padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        if (confirmDelete) AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.surface,
            title = { Text("Anı silinsin mi?", color = c.textStrong) },
            text = { Text("“${m.title}” ${if (photo != null) "ve fotoğrafı " else ""}kalıcı olarak silinir. Bu geri alınamaz.", color = c.textMuted) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Sil", color = c.error, fontWeight = FontWeight.SemiBold) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç", color = c.action) } },
        )
    }
}

@Composable
private fun ViewerAction(icon: ImageVector, label: String, onPhoto: Boolean, modifier: Modifier, danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val fg = when { danger && onPhoto -> Color(0xFFFF8A80); danger -> c.error; onPhoto -> Color.White; else -> c.textStrong }
    val bg = if (onPhoto) Color.White.copy(alpha = .14f) else c.surface
    Column(
        modifier.height(64.dp).clip(RoundedCornerShape(12.dp)).background(bg)
            .then(if (onPhoto) Modifier else Modifier.border(1.dp, c.border, RoundedCornerShape(12.dp)))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg, modifier = Modifier.padding(top = 4.dp))
    }
}

/** İki parmakla büyütme/kaydırma, çift dokunuşla 1x ↔ 2.5x. */
@Composable
private fun ZoomableImage(url: String, description: String, onTap: () -> Unit) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val shownScale by animateFloatAsState(scale)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        fun clamp(o: Offset, s: Float) = Offset(
            o.x.coerceIn(-(w * (s - 1) / 2), w * (s - 1) / 2),
            o.y.coerceIn(-(h * (s - 1) / 2), h * (s - 1) / 2),
        )
        AsyncImage(
            url, description, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { p ->
                            if (scale > 1.1f) { scale = 1f; offset = Offset.Zero }
                            else { scale = 2.5f; offset = clamp(Offset((w / 2 - p.x) * 1.5f, (h / 2 - p.y) * 1.5f), 2.5f) }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val s = (scale * zoom).coerceIn(1f, 6f)
                        scale = s
                        offset = if (s == 1f) Offset.Zero else clamp(offset + pan, s)
                    }
                }
                .graphicsLayer { scaleX = shownScale; scaleY = shownScale; translationX = offset.x; translationY = offset.y },
        )
    }
}
