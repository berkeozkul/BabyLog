package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.photo.PhotoSource
import com.berkeozkul.babylog.photo.cropAvatarJpeg
import com.berkeozkul.babylog.photo.photoUri
import com.berkeozkul.babylog.sync.SYNC_DISPLAY_NAME
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------------------
// Aile üyesi profili: rol, nöbet rengi, küçük fotoğraf. Ayar olarak saklanır,
// böylece aile eşitlemesiyle yalnızca aile içindeki telefonlara gider.
// ---------------------------------------------------------------------------

internal val MEMBER_ROLES = listOf("Anne", "Baba", "Bakıcı", "Büyükanne", "Diğer")
internal val SHIFT_COLORS = listOf(Color(0xFF7D4A6E), Color(0xFF4A5A8C), Color(0xFF2E6F68), Color(0xFF9A6A1E), Color(0xFF6B6F3A))

internal data class MemberProfile(val name: String, val role: String = "", val color: Int = -1, val photo: String = "") {
    fun encode() = listOf(name.replace("|", " "), role, color, photo).joinToString("|")

    companion object {
        fun decode(s: String): MemberProfile? = s.split("|").takeIf { it.size >= 4 }?.let {
            MemberProfile(it[0], it[1], it[2].toIntOrNull() ?: -1, it[3])
        }
    }
}

internal object Members {
    private const val PREFIX = "member_"
    val all = mutableStateMapOf<String, MemberProfile>()
    fun key(name: String) = PREFIX + name.trim().lowercase()
    fun of(name: String?): MemberProfile? = name?.takeIf { it.isNotBlank() }?.let { all[key(it)] }
    fun colorOf(name: String?): Color? = of(name)?.color?.let { SHIFT_COLORS.getOrNull(it) }

    suspend fun load(repo: Repository) {
        val m = repo.settingsWithPrefix(PREFIX).mapNotNull { (k, v) -> MemberProfile.decode(v)?.let { k to it } }.toMap()
        all.keys.retainAll(m.keys); all.putAll(m)
    }

    suspend fun save(repo: Repository, p: MemberProfile, oldName: String? = null) {
        if (oldName != null && !oldName.equals(p.name, true)) { repo.setSetting(key(oldName), ""); all.remove(key(oldName)) }
        repo.setSetting(key(p.name), p.encode()); all[key(p.name)] = p
    }
}

@OptIn(ExperimentalEncodingApi::class)
private val avatarCache = mutableMapOf<Int, ByteArray>()

@OptIn(ExperimentalEncodingApi::class)
private fun avatarBytes(b64: String): ByteArray? =
    avatarCache[b64.hashCode()] ?: runCatching { Base64.decode(b64) }.getOrNull()?.also { avatarCache[b64.hashCode()] = it }

/** Üyenin fotoğrafı; yoksa baş harfi. [ring] nöbet rengi halkası (2dp boşluk + 2dp renk). */
@Composable
internal fun MemberAvatar(name: String?, size: Int, ring: Color? = null, photo: String? = null, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val b64 = photo ?: Members.of(name)?.photo.orEmpty()
    val bytes = remember(b64) { b64.takeIf { it.isNotBlank() }?.let(::avatarBytes) }
    val outer = if (ring != null) Modifier.border(2.dp, ring, CircleShape).padding(2.dp).border(2.dp, c.background, CircleShape) else Modifier
    Box(modifier.then(outer).size(size.dp).clip(CircleShape).background(c.actionContainer), contentAlignment = Alignment.Center) {
        if (bytes != null) AsyncImage(bytes, name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text(name.orEmpty().take(1).uppercase(), fontSize = (size * 0.4).sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

// ---------------------------------------------------------------------------
// Profil sayfası (kendi profilim ya da bir üyenin)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemberProfilePage(
    repo: Repository,
    picker: PhotoPicker,
    babyName: String,
    memberName: String?,
    isMe: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val start = Members.of(memberName) ?: MemberProfile(memberName.orEmpty())
    var name by remember { mutableStateOf(start.name) }
    var role by remember { mutableStateOf(start.role) }
    var color by remember { mutableStateOf(start.color) }
    var photo by remember { mutableStateOf(start.photo) }
    var source by remember { mutableStateOf(false) }
    var cropPath by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }

    cropPath?.let { path ->
        CropPage(path, onCancel = { cropPath = null }, modifier = modifier) { b64 ->
            cropPath = null
            if (b64 != null) photo = b64 else failed = true
        }
        return
    }
    DetailPage(
        if (isMe) "Profilim" else name.ifBlank { "Üye" }, onBack, modifier,
        subtitle = babyName.takeIf { it.isNotBlank() }?.let { "$it ailesinde" },
        bottom = {
            PrimaryAction("Kaydet", enabled = name.isNotBlank(), top = 0.dp) {
                scope.launch {
                    Members.save(repo, MemberProfile(name.trim(), role, color, photo), oldName = memberName)
                    if (isMe) repo.setSetting(SYNC_DISPLAY_NAME, name.trim())
                    onBack()
                }
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(112.dp)) {
                MemberAvatar(name, 112, photo = photo, modifier = Modifier.clickable { source = true })
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).size(40.dp).clip(CircleShape).background(c.background).padding(3.dp)
                        .clip(CircleShape).background(c.action).clickable { source = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(BtIcons.Fotograf, "Fotoğraf", tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
            Text(
                if (photo.isBlank()) "Fotoğraf ekle" else "Fotoğrafı değiştir", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                modifier = Modifier.padding(top = 10.dp).clickable { source = true },
            )
            if (failed) Text("Fotoğraf hazırlanamadı. Başka bir fotoğraf deneyin.", fontSize = 13.sp, color = c.error, modifier = Modifier.padding(top = 6.dp))
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
            FieldLabel("Ad", top = 16)
            DesignInput(name, { name = it }, "Örn. Zeynep")
            FieldLabel("Rol", top = 16)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MEMBER_ROLES.forEach { r -> RoleChip(r, role == r) { role = r } }
            }
            FieldLabel("Nöbet rengi", top = 16)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SHIFT_COLORS.forEachIndexed { i, col ->
                    val sel = color == i
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .let { if (sel) it.border(2.dp, col, CircleShape).padding(2.dp).border(2.dp, c.background, CircleShape) else it }
                            .clip(CircleShape).background(col).clickable { color = if (sel) -1 else i },
                    )
                }
            }
            Text("Nöbet planında fotoğrafınızın çevresinde ve bloklarınızda kullanılır.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(24.dp))
        }
    }
    if (source) DesignSheet("Profil fotoğrafı", { source = false }) {
        @Composable fun row(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, danger: Boolean = false, onClick: () -> Unit) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(icon, null, tint = if (danger) c.error else c.textStrong, modifier = Modifier.size(22.dp))
                Text(text, fontSize = 16.sp, color = if (danger) c.error else c.textStrong)
            }
            RowDivider()
        }
        fun pick(s: PhotoSource) { source = false; failed = false; picker.pick(s) { p -> if (p != null) cropPath = p } }
        row(BtIcons.Fotograf, "Galeriden seç") { pick(PhotoSource.GALLERY) }
        row(BtIcons.Ani, "Fotoğraf çek") { pick(PhotoSource.CAMERA) }
        row(BtIcons.Bebek, "Baş harfimi kullan") { photo = ""; source = false }
        if (photo.isNotBlank()) row(BtIcons.Sil, "Fotoğrafı kaldır", danger = true) { photo = ""; source = false }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun RoleChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) c.actionContainer else c.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.action else c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) Icon(LineIcons.Check, null, tint = c.action, modifier = com.berkeozkul.babylog.ui.motion.popOn(true).size(16.dp))
        Text(text, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong)
    }
}

// ---------------------------------------------------------------------------
// Kırp ve önizle
// ---------------------------------------------------------------------------

@Composable
private fun CropPage(path: String, onCancel: () -> Unit, modifier: Modifier = Modifier, onDone: (String?) -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val painter = rememberAsyncImagePainter(photoUri(path))
    val state by painter.state.collectAsState()
    var zoom by remember { mutableStateOf(1f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    var crop by remember { mutableStateOf<FloatArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    Column(modifier.fillMaxSize().background(c.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Vazgeç", fontSize = 16.sp, color = c.textMuted, modifier = Modifier.clickable(onClick = onCancel).padding(vertical = 6.dp))
            Text("Konumla", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text(
                if (busy) "…" else "Bitti", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (crop != null) c.action else c.textMuted,
                modifier = Modifier.clickable(enabled = crop != null && !busy) {
                    val r = crop ?: return@clickable
                    busy = true
                    scope.launch { onDone(withContext(Dispatchers.Default) { cropAvatarJpeg(path, r[0], r[1], r[2], r[3]) }) }
                }.padding(vertical = 6.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        BoxWithConstraints(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 40.dp).fillMaxWidth().height(350.dp).clip(RoundedCornerShape(14.dp)).background(c.surfaceSubtle),
        ) {
            val w = with(density) { maxWidth.toPx() }; val h = with(density) { 350.dp.toPx() }
            val r = with(density) { 140.dp.toPx() }
            val intrinsic = (state as? AsyncImagePainter.State.Success)?.let { painter.intrinsicSize }
            if (intrinsic != null && intrinsic.width > 0 && intrinsic.height > 0) {
                val base = max(2 * r / intrinsic.width, 2 * r / intrinsic.height)
                fun clamp(o: Offset, z: Float): Offset {
                    val mx = max(0f, intrinsic.width * base * z / 2 - r); val my = max(0f, intrinsic.height * base * z / 2 - r)
                    return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
                }
                LaunchedEffect(zoom, off, intrinsic) {
                    val s = base * zoom
                    val u0 = intrinsic.width / 2 + (-r - off.x) / s; val v0 = intrinsic.height / 2 + (-r - off.y) / s
                    crop = floatArrayOf(u0 / intrinsic.width, v0 / intrinsic.height, 2 * r / s / intrinsic.width, 2 * r / s / intrinsic.height)
                }
                Canvas(
                    Modifier.fillMaxSize().pointerInput(intrinsic) {
                        detectTransformGestures { _, pan, gz, _ ->
                            val nz = (zoom * gz).coerceIn(1f, 5f)
                            zoom = nz; off = clamp(off + pan, nz)
                        }
                    },
                ) {
                    val dw = intrinsic.width * base * zoom; val dh = intrinsic.height * base * zoom
                    translate(w / 2 + off.x - dw / 2, h / 2 + off.y - dh / 2) { with(painter) { draw(Size(dw, dh)) } }
                    val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(w / 2, h / 2), r)) }
                    clipPath(circle, ClipOp.Difference) { drawRect(Color(0xC7F7F5F0)) }
                    drawCircle(Color.White, r, Offset(w / 2, h / 2), style = Stroke(2.dp.toPx()))
                }
            } else if (state is AsyncImagePainter.State.Error) {
                Text("Fotoğraf açılamadı.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.align(Alignment.Center))
            } else {
                // Görüntü yüklenene kadar painter'ı çizdirmek yüklemeyi başlatır.
                Canvas(Modifier.size(1.dp)) { with(painter) { draw(Size(1f, 1f)) } }
            }
        }
        Text(
            "Sürükleyerek konumlayın, iki parmakla yakınlaştırın.", fontSize = 14.sp, color = c.textMuted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 16.dp),
        )
        // Önizleme: 56 / 40 / 28
        val prev = crop
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally)) {
            listOf(56, 40, 28).forEach { s ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(s.dp).clip(CircleShape).background(c.actionContainer)) {
                        val intrinsic = (state as? AsyncImagePainter.State.Success)?.let { painter.intrinsicSize }
                        if (prev != null && intrinsic != null) Canvas(Modifier.fillMaxSize()) {
                            val k = size.width / (prev[2] * intrinsic.width)
                            translate(-prev[0] * intrinsic.width * k, -prev[1] * intrinsic.height * k) {
                                with(painter) { draw(Size(intrinsic.width * k, intrinsic.height * k)) }
                            }
                        }
                    }
                    Text("$s px", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Aile özeti: üst üste fotoğraflar
// ---------------------------------------------------------------------------

@Composable
internal fun FamilySummaryCard(names: List<String>) {
    val c = LocalBebekColors.current
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.width((44 + 32 * (min(names.size, 4) - 1)).coerceAtLeast(44).dp).height(50.dp), contentAlignment = Alignment.CenterStart) {
            names.take(4).forEachIndexed { i, n ->
                Box(Modifier.offset(x = (32 * i).dp).size(50.dp).clip(CircleShape).background(c.surface), contentAlignment = Alignment.Center) {
                    MemberAvatar(n, 44)
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text("${names.size} kişi", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text("Fotoğraflar yalnızca aile içinde görünür", fontSize = 13.sp, color = c.textMuted)
        }
    }
}
