package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import com.berkeozkul.babylog.sync.normalizeInviteCode
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.sync.FamilyError
import com.berkeozkul.babylog.sync.FamilyException
import com.berkeozkul.babylog.sync.FamilyInfo
import com.berkeozkul.babylog.sync.FamilySyncController
import com.berkeozkul.babylog.sync.InvitePreview
import com.berkeozkul.babylog.sync.SyncConfig
import com.berkeozkul.babylog.sync.toFamilyError
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private const val KEY_DISPLAY_NAME = com.berkeozkul.babylog.sync.SYNC_DISPLAY_NAME

/** Davet bağlantısı: https://<alanadı>/aile/{kod}. Alan adı iOS entitlements ve Android manifest ile aynı olmalı. */
object FamilyInviteLink {
    const val HOST = "babylog.app"
    fun of(code: String) = "https://$HOST/aile/$code"
    /** Bağlantıdan gelen, Katıl ekranında doldurulacak kod. */
    var pendingCode by mutableStateOf<String?>(null)
    fun consume(url: String): Boolean {
        val m = Regex("^https?://${HOST.replace(".", "\\.")}/aile/([A-Za-z0-9]{6})").find(url.trim()) ?: return false
        pendingCode = normalizeInviteCode(m.groupValues[1]); return true
    }
}

@Composable
private fun InviteQr(code: String, modifier: Modifier = Modifier) {
    val ink = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    val link = FamilyInviteLink.of(code)
    val painter = io.github.alexzhirkevich.qrose.rememberQrCodePainter(link)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(150.dp).clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Color.White).padding(10.dp)) {
            androidx.compose.foundation.Image(painter, "Davet bağlantısı QR kodu", Modifier.fillMaxSize(),
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(ink, androidx.compose.ui.graphics.BlendMode.SrcIn))
        }
        Text("Telefonun kamerasıyla okutun", fontSize = 13.sp, color = LocalBebekColors.current.textMuted, modifier = Modifier.padding(top = 8.dp))
    }
}

private fun spaced(code: String) = if (code.length == 6) "${code.take(3)} ${code.drop(3)}" else code

private fun hoursLeft(expiresAt: String): String? = runCatching {
    val mins = (Instant.parse(expiresAt) - Clock.System.now()).inWholeMinutes
    if (mins <= 0) null else if (mins >= 60) "${mins / 60} sa ${mins % 60} dk" else "$mins dk"
}.getOrNull()

@Composable
fun FamilySyncScreen(
    repo: Repository,
    backupIo: BackupIo,
    modifier: Modifier = Modifier,
    picker: com.berkeozkul.babylog.photo.PhotoPicker? = null,
    onBack: () -> Unit = {},
) {
    val c = LocalBebekColors.current
    val controller = remember(repo) { FamilySyncController(repo) }
    val scope = rememberCoroutineScope()
    val babies by remember(repo) { repo.babies() }.collectAsState(initial = emptyList())
    val babyNames = babies.joinToString(" ve ") { it.name }
    var connectedCode by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<FamilyInfo?>(null) }
    var displayName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<FamilyException?>(null) }
    var created by remember { mutableStateOf<String?>(null) }
    var joining by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var profileOf by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var inviting by remember { mutableStateOf(false) }
    var linkCode by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(FamilyInviteLink.pendingCode) {
        FamilyInviteLink.pendingCode?.let { linkCode = it; joining = true; FamilyInviteLink.pendingCode = null }
    }

    suspend fun refresh() {
        connectedCode = controller.familyCode()?.takeIf { it.isNotBlank() }
        if (connectedCode != null) runCatching { controller.familyInfo() }.onSuccess { info = it }
    }
    LaunchedEffect(Unit) {
        displayName = (repo.getSetting(KEY_DISPLAY_NAME) ?: repo.getSetting("family_display_name")).orEmpty()
        Members.load(repo)
        refresh()
    }

    profileOf?.let { (name, me) ->
        if (picker != null) {
            MemberProfilePage(repo, picker, babyNames, name, me, onBack = {
                profileOf = null
                scope.launch { displayName = repo.getSetting(KEY_DISPLAY_NAME).orEmpty(); Members.load(repo) }
            }, modifier = modifier)
            return
        }
    }

    if (joining) {
        JoinFamilyPage(
            controller, displayName, babyNames, initialCode = linkCode,
            onBack = { joining = false; linkCode = null },
            onJoined = { joining = false; scope.launch { refresh() } },
        )
        return
    }

    DetailPage(
        "Aile ve bakıcılar", onBack, modifier,
        subtitle = babyNames.takeIf { it.isNotBlank() && connectedCode != null }?.let { "$it paylaşılıyor" },
    ) {
        val code = info?.code?.takeIf { it.isNotBlank() } ?: connectedCode
        if (code != null) {
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                val st = com.berkeozkul.babylog.ui.motion.SyncStatus
                com.berkeozkul.babylog.ui.motion.SyncIndicator(st.syncing, if (st.syncing || st.lastOk) c.action else c.textMuted, size = 16.dp)
                Text(if (st.syncing) "Eşitleniyor…" else if (st.lastOk) "Eşitlendi" else "Eşitleme bekliyor", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 8.dp))
            }
            // --- Bağlı: fotoğraflı üyeler
            val members = info?.members.orEmpty()
            fun shown(m: com.berkeozkul.babylog.sync.FamilyMember) =
                (if (m.me) displayName.ifBlank { m.name } else m.name).ifBlank { if (m.me) "Siz" else "Aile üyesi" }
            if (members.isNotEmpty()) FamilySummaryCard(members.map(::shown))
            if (members.isNotEmpty()) {
                Text(
                    "ÜYELER", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .52.sp, color = c.textMuted,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 6.dp),
                )
                RowDivider()
                members.forEach { m ->
                    val name = shown(m)
                    val prof = Members.of(name)
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = picker != null) { profileOf = name to m.me }.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MemberAvatar(name, 48)
                        Column(Modifier.weight(1f)) {
                            Text(if (m.me) "$name (siz)" else name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text(listOf(prof?.role.orEmpty(), m.role).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 14.sp, color = c.textMuted)
                        }
                        when {
                            m.me -> Text("Bu cihaz", fontSize = 13.sp, color = c.textMuted)
                            prof?.photo.isNullOrBlank() && picker != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(BtIcons.Fotograf, null, tint = c.action, modifier = Modifier.size(16.dp))
                                Text("Fotoğraf ekle", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                            }
                            m.online -> Text("Çevrimiçi", fontSize = 13.sp, color = c.textMuted)
                        }
                        if (picker != null) Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                    }
                    RowDivider()
                }
            }
            Row(
                Modifier.padding(20.dp).fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable { inviting = true },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(BtIcons.Ekle, null, tint = c.textStrong, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kişi davet et", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            }
            if (inviting) DesignSheet("Kişi davet et", { inviting = false }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("DAVET KODU", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, color = c.textMuted, modifier = Modifier.weight(1f))
                    info?.expiresAt?.let(::hoursLeft)?.let { Text("${it.substringBefore(" sa ").let { h -> if (h == it) it else "$h sa" }} kaldı", fontSize = 12.sp, color = c.textMuted) }
                }
                Text(spaced(code), fontSize = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                InviteQr(code, Modifier.padding(top = 14.dp))
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodeActions(code, babyNames, backupIo, Modifier.weight(1f))
                }
                Text(
                    "Yeni kod oluştur", fontSize = 14.sp, color = c.action, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 12.dp).clickable(enabled = !busy) {
                        scope.launch { busy = true; runCatching { controller.newInviteCode() }; refresh(); busy = false }
                    }.padding(vertical = 6.dp),
                )
                Text("Kod tek kullanımlıktır. Biri katılınca yeni bir kod otomatik oluşur.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
            }
            FootNote("Profil fotoğrafları küçük bir kopya olarak yalnızca aile üyelerinin telefonlarına eşitlenir.\nAnne bölümü ve EPDS sonuçları hiçbir zaman paylaşılmaz.")
            Text(
                "Aileden ayrıl", fontSize = 15.sp, color = c.error,
                modifier = Modifier.padding(horizontal = 20.dp).clickable { leaving = true }.padding(vertical = 10.dp),
            )
            Spacer(Modifier.height(20.dp))
        } else {
            // --- Kurulmamış
            Column(Modifier.padding(20.dp)) {
                Text("Kayıtları birlikte tutun", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(
                    "Eşiniz, anneanneniz ya da bakıcınız eklediği kayıtları anında görürsünüz.",
                    fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp),
                )
                if (!SyncConfig.isConfigured) {
                    NoteBox("Aile eşitlemesi çok yakında. Şimdilik kayıtlarınız yalnızca bu cihazda tutuluyor.")
                } else {
                    FieldLabel("Adınız")
                    DesignInput(displayName, { displayName = it }, "Örn. Zeynep")
                    createError?.let { e ->
                        Column(
                            Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surface)
                                .border(1.dp, c.error, RoundedCornerShape(10.dp)).padding(14.dp),
                        ) {
                            Text(if (e.error == FamilyError.OFFLINE) e.error.title else "Aile oluşturulamadı", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text(e.error.message, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                            Text("Hata kodu: ${e.code}", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
                            if (e.detail.isNotBlank()) Text(e.detail, fontSize = 11.sp, lineHeight = 15.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    PrimaryAction(if (createError != null) "Tekrar dene" else if (busy) "Oluşturuluyor…" else "Yeni aile oluştur", enabled = !busy) {
                        scope.launch {
                            busy = true; createError = null
                            repo.setSetting(KEY_DISPLAY_NAME, displayName.trim())
                            runCatching { controller.createFamily(SyncConfig.SUPABASE_URL, SyncConfig.SUPABASE_ANON_KEY, displayName.trim(), babyNames) }
                                .onSuccess { created = it; refresh() }
                                .onFailure { createError = (it as? FamilyException) ?: FamilyException(it.toFamilyError(), detail = "${it::class.simpleName}: ${it.message.orEmpty().take(200)}") }
                            busy = false
                        }
                    }
                    FieldLabel("Davet kodunuz mu var?", top = 28)
                    SecondaryAction("Aileye katıl", Modifier.fillMaxWidth()) {
                        scope.launch { repo.setSetting(KEY_DISPLAY_NAME, displayName.trim()) }
                        joining = true
                    }
                }
            }
            FootNote("Anne bölümü ve EPDS sonuçları hiçbir zaman paylaşılmaz.")
        }
    }

    created?.let { code ->
        DesignSheet("Aile oluşturuldu", { created = null }) {
            Text("Davet kodunuz hazır", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 12.dp))
            Text(
                buildAnnotatedString {
                    append("Eşinize ya da bakıcınıza bu kodu söyleyin. Kendi telefonunda ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.textStrong)) { append("Aile ve bakıcılar › Aileye katıl") }
                    append(" bölümüne yazacak.")
                },
                fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(16.dp))
            CodeBoxes(code, active = -1, w = 40, h = 52)
            InviteQr(code, Modifier.padding(top = 16.dp))
            Text("${info?.expiresAt?.let(::hoursLeft) ?: "48 sa"} geçerli · tek kişi için", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally))
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodeActions(code, babyNames, backupIo, Modifier.weight(1f))
            }
            Text(
                "Paylaş, şu mesajı hazırlar: “${shareText(babyNames, code)}”",
                fontSize = 12.sp, lineHeight = 18.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp),
            )
            PrimaryAction("Tamam") { created = null }
        }
    }
    if (leaving) androidx.compose.material3.AlertDialog(
        onDismissRequest = { leaving = false },
        containerColor = c.surface,
        title = { Text("Aileden ayrılınsın mı?", color = c.textStrong) },
        text = { Text("Kayıtlarınız bu telefonda kalır, ama artık aileyle eşitlenmez.", color = c.textMuted) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { scope.launch { controller.leave(); info = null; connectedCode = null; leaving = false } }) { Text("Ayrıl", color = c.error) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { leaving = false }) { Text("Vazgeç", color = c.textMuted) } },
    )
}

private fun shareText(babyNames: String, code: String) =
    "${babyNames.ifBlank { "Bebeğimizin" }.let { if (babyNames.isBlank()) it else "$it'un" }} kayıtlarını birlikte tutalım. BabyLog'te Aileye katıl'a ${spaced(code)} yaz ya da bağlantıya dokun: ${FamilyInviteLink.of(code)}"

@Composable
private fun CodeActions(code: String, babyNames: String, backupIo: BackupIo, modifier: Modifier) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    SecondaryAction(if (copied) "Kopyalandı" else "Kopyala", modifier) { clipboard.setText(AnnotatedString(code)); copied = true }
    SecondaryAction("Paylaş", modifier) { backupIo.shareMessage(shareText(babyNames, code)) }
}

/** Tasarım: 6 kutu, 6dp aralık; etkin kutu 2dp primary, hata halinde tüm kutular 2dp turuncu çerçeve. */
@Composable
private fun CodeBoxes(code: String, active: Int, error: Boolean = false, w: Int = 44, h: Int = 56) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        (0 until 6).forEach { i ->
            val ch = code.getOrNull(i)?.toString().orEmpty()
            val border = when { error -> c.warning; i == active -> cs.primary; else -> c.border }
            Box(
                Modifier.size(width = w.dp, height = h.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                    .border(if (i == active || error) 2.dp else 1.dp, border, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(ch, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = com.berkeozkul.babylog.ui.motion.TabularNums) }
        }
    }
}

@Composable
internal fun JoinFamilyPage(
    controller: FamilySyncController,
    displayName: String,
    babyNames: String,
    initialCode: String? = null,
    onBack: () -> Unit,
    onJoined: () -> Unit,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var code by remember { mutableStateOf(initialCode.orEmpty()) }
    var error by remember { mutableStateOf<FamilyError?>(null) }
    var busy by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<InvitePreview?>(null) }
    var myName by remember { mutableStateOf(displayName) }
    var role by remember { mutableStateOf("Ebeveyn") }
    LaunchedEffect(Unit) {
        controller.repo.getSetting(KEY_DISPLAY_NAME)?.takeIf { it.isNotBlank() && myName.isBlank() }?.let { myName = it }
        controller.repo.getSetting(com.berkeozkul.babylog.sync.SYNC_ROLE)?.takeIf { it.isNotBlank() }?.let { role = it }
    }

    LaunchedEffect(Unit) {
        if (code.isEmpty()) clipboard.getText()?.text?.filter { it.isDigit() }?.takeIf { it.length == 6 }?.let { code = it }
    }

    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    DetailPage("Aileye katıl", onBack) {
        Text("Size gönderilen 6 haneli kodu girin", fontSize = 15.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp))
        Box(Modifier.fillMaxWidth().padding(top = 20.dp)) {
            CodeBoxes(code, active = if (error == null && code.length < 6) code.length else -1, error = error != null)
            // Sistem klavyesi (rakam) görünmez alanla açılır; kutulara dokununca odaklanır.
            androidx.compose.foundation.text.BasicTextField(
                value = code,
                onValueChange = { v -> code = v.filter { it.isDigit() }.take(6); error = null },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.Transparent),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent),
                modifier = Modifier.matchParentSize().alpha(0.01f).focusRequester(focus),
            )
        }
        error?.let { e ->
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
                    .border(1.5.dp, c.warning, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(e.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.textStrong, lineHeight = 20.sp)
                Text(e.message, fontSize = 14.sp, color = c.textMuted, lineHeight = 20.sp)
            }
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
            PrimaryAction(if (busy) "Kontrol ediliyor…" else "Katıl", top = 0.dp, enabled = code.length == 6 && !busy) {
                scope.launch {
                    busy = true; error = null
                    runCatching { controller.previewInvite(SyncConfig.SUPABASE_URL, SyncConfig.SUPABASE_ANON_KEY, code) }
                        .onSuccess { preview = it }
                        .onFailure { error = it.toFamilyError() }
                    busy = false
                }
            }
        }
        Text("Davet bağlantısıyla geldiyseniz kod zaten yazılıdır.", fontSize = 13.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp))
    }

    preview?.let { p ->
        val inviter = p.inviter.ifBlank { "Aileniz" }
        val babies = p.babies.ifBlank { "bebeğin" }
        DesignSheet("$inviter sizi davet etti", { preview = null }) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                InitialAvatar(inviter, 36)
                Spacer(Modifier.width(6.dp))
                InitialAvatar(babies, 36)
            }
            Text(
                buildAnnotatedString {
                    append("Katılınca ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.textStrong)) { append(babies) }
                    append("'un kayıtlarını görür ve kayıt ekleyebilirsiniz.")
                },
                fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 12.dp),
            )
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Uyku, beslenme, bez, sağlık, büyüme", "Aşı ve randevu hatırlatmaları", "$inviter'in Anne bölümü görünmez").forEach {
                    Text("·  $it", fontSize = 14.sp, color = c.textStrong)
                }
            }
            FieldLabel("Adınız")
            DesignInput(myName, { myName = it }, "Örn. Emre")
            Text("Kayıtlarda “kim ekledi” olarak bu ad görünür.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
            FieldLabel("Rolünüz")
            ChoiceRow(listOf("Ebeveyn", "Bakıcı", "Aile büyüğü"), role, height = 44) { role = it }
            NoteBox("Katılınca bu telefondaki kayıtların yerini ailenin kayıtları alır. Bu telefonda ayrı kayıtlarınız varsa önce yedek alın.", warning = true)
            CancelSaveRow(primary = if (busy) "Katılınıyor…" else "Katıl", onCancel = { preview = null }, enabled = !busy && myName.isNotBlank()) {
                scope.launch {
                    busy = true
                    controller.repo.setSetting(KEY_DISPLAY_NAME, myName.trim())
                    controller.repo.setSetting(com.berkeozkul.babylog.sync.SYNC_ROLE, role)
                    runCatching { controller.joinFamily(SyncConfig.SUPABASE_URL, SyncConfig.SUPABASE_ANON_KEY, code, myName.trim()) }
                        .onSuccess { preview = null; onJoined() }
                        .onFailure { preview = null; error = it.toFamilyError() }
                    busy = false
                }
            }
        }
    }
}
