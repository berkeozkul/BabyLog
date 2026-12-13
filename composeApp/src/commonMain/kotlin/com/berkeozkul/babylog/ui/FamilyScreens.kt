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
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private const val KEY_DISPLAY_NAME = com.berkeozkul.babylog.sync.SYNC_DISPLAY_NAME

/** Davet bağlantısı: https://<alanadı>/aile/{kod}. Alan adı iOS entitlements ve Android manifest ile aynı olmalı. */
object FamilyInviteLink {
    const val HOST = "babylog.app"
    fun of(code: String) = "https://$HOST/aile/$code"
    /**
     * QR'a yazılan adres. Uygulamanın kendi şeması olduğu için kamerayla okutulunca tarayıcıya
     * değil doğrudan uygulamaya gider (https bağlantısı alan adında doğrulama dosyaları olmadan siteye düşer).
     */
    fun qr(code: String) = "babylog://aile/$code"
    /** Bağlantıdan gelen, Katıl ekranında doldurulacak kod. */
    var pendingCode by mutableStateOf<String?>(null)
    fun consume(url: String): Boolean {
        val m = Regex("^(?:https?://${HOST.replace(".", "\\.")}/aile/|babylog://aile/)([A-Za-z0-9]{6})").find(url.trim()) ?: return false
        pendingCode = normalizeInviteCode(m.groupValues[1]); return true
    }
}

@Composable
private fun InviteQr(code: String, modifier: Modifier = Modifier) {
    val ink = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    val link = FamilyInviteLink.qr(code)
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
    var showCode by remember { mutableStateOf(false) }
    var joinedDone by remember { mutableStateOf(false) }
    var askName by remember { mutableStateOf(false) }
    var linkCode by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<com.berkeozkul.babylog.sync.FamilyMember?>(null) }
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
            onJoined = { joining = false; joinedDone = true; scope.launch { refresh() } },
            backupIo = backupIo,
        )
        return
    }

    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val code = info?.code?.takeIf { it.isNotBlank() } ?: connectedCode

    if (joinedDone) {
        Column(modifier.fillMaxSize().background(c.background).padding(horizontal = 28.dp)) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(top = 150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(BebekIcons.line(BebekIcons.Check), null, tint = cs.primary, modifier = Modifier.size(34.dp))
                }
                Text("${babyNames.ifBlank { "Bebeğin" }.let(::trPossessive)} ailesine katıldınız", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                Text("Ailenin kayıtları telefonunuza indiriliyor.", fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                val st = com.berkeozkul.babylog.ui.motion.SyncStatus
                Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surfaceSubtle)) {
                    if (st.syncing) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxSize(), color = cs.primary, trackColor = c.surfaceSubtle)
                    else Box(Modifier.fillMaxSize().background(cs.primary))
                }
            }
            Box(Modifier.padding(bottom = 40.dp)) { FamBtn("Bugün ekranına git", filled = true) { joinedDone = false; onBack() } }
        }
        return
    }

    if (showCode && code != null) {
        DetailPage("Aile kodu", { showCode = false }, modifier, divider = false) {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Bu kodu eklemek istediğiniz kişiye gönderin", fontSize = 15.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                CodeBoxes(code, active = -1, w = 40, h = 52)
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(LineIcons.Clock, null, tint = c.textMuted, modifier = Modifier.size(14.dp))
                    Text("${info?.expiresAt?.let(::hoursLeft) ?: "24 sa"} geçerli · tek kullanımlık", fontSize = 13.sp, color = c.textMuted)
                }
                val ink = cs.onSurface
                Box(Modifier.padding(top = 20.dp).size(150.dp).clip(RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Color.White)
                    .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(10.dp)) {
                    androidx.compose.foundation.Image(io.github.alexzhirkevich.qrose.rememberQrCodePainter(FamilyInviteLink.qr(code)), "Davet bağlantısı QR kodu", Modifier.fillMaxSize(),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(ink, androidx.compose.ui.graphics.BlendMode.SrcIn))
                }
                Text("Yanınızdaysa telefonunun kamerasıyla okutsun,\nuygulama kod yazılı açılır.", fontSize = 13.sp, lineHeight = 19.sp, color = c.textMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            }
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            var copied by remember { mutableStateOf(false) }
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .clickable { clipboard.setText(AnnotatedString(code)); copied = true }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(if (copied) "Kopyalandı" else "Kopyala", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                }
                Box(Modifier.weight(1f)) { FamBtn("Paylaş", filled = true) { backupIo.shareMessage(shareText(babyNames, code)) } }
            }
            Text("Kod tek kullanımlıktır; biri katılınca yeni bir kod oluşur.", fontSize = 13.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp))
            if (info?.expiresAt?.let(::hoursLeft) == null && info != null) Text(
                "Yeni kod oluştur", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.primary, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable(enabled = !busy) { scope.launch { busy = true; runCatching { controller.newInviteCode() }; refresh(); busy = false } }.padding(vertical = 12.dp),
            )
        }
        return
    }

    fun createFamily() {
        if (displayName.isBlank()) { askName = true; return }
        scope.launch {
            busy = true; createError = null
            repo.setSetting(KEY_DISPLAY_NAME, displayName.trim())
            runCatching { controller.createFamily(SyncConfig.SUPABASE_URL, SyncConfig.SUPABASE_ANON_KEY, displayName.trim(), babyNames) }
                .onSuccess { refresh(); showCode = true }
                .onFailure { createError = (it as? FamilyException) ?: FamilyException(it.toFamilyError(), detail = "${it::class.simpleName}: ${it.message.orEmpty().take(200)}") }
            busy = false
        }
    }

    DetailPage("Aile", onBack, modifier, divider = false) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.primaryContainer).padding(16.dp)) {
            Text("Bakıma birini ekleyin", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer)
            Text("Eşiniz, büyükanne ya da bakıcı aynı kayıtları görür.", fontSize = 14.sp, color = cs.onPrimaryContainer.copy(alpha = .85f), modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(12.dp))
            if (!SyncConfig.isConfigured) Text("Aile eşitlemesi çok yakında. Şimdilik kayıtlarınız yalnızca bu cihazda.", fontSize = 14.sp, color = cs.onPrimaryContainer)
            else Box(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(cs.primary)
                    .clickable(enabled = !busy) { if (code != null) showCode = true else createFamily() },
                contentAlignment = Alignment.Center,
            ) { Text(if (busy) "Oluşturuluyor…" else "Aile kodu oluştur", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary) }
        }
        createError?.let { e ->
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
                .border(1.5.dp, c.warning, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(if (e.error == FamilyError.OFFLINE) e.error.title else "Aile oluşturulamadı", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.textStrong)
                Text("${e.error.message} (Hata kodu: ${e.code})", fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted)
            }
        }
        val members = info?.members.orEmpty().ifEmpty {
            listOf(com.berkeozkul.babylog.sync.FamilyMember(displayName, "", "", online = true, me = true))
        }
        fun shown(m: com.berkeozkul.babylog.sync.FamilyMember) = (if (m.me) displayName.ifBlank { m.name } else m.name).ifBlank { if (m.me) "Siz" else "Aile üyesi" }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
            Text("Üyeler", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
            Text("${members.size} kişi", fontSize = 13.sp, color = c.textMuted)
        }
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
            members.forEachIndexed { i, m ->
                val canEdit = info?.admin == true && !m.me && m.id.isNotBlank()
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                val name = shown(m)
                val rel = m.relation.ifBlank { Members.of(name)?.role.orEmpty() }
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = picker != null || canEdit) { if (canEdit) editing = m else profileOf = name to m.me }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MemberAvatar(name, 44)
                    Column(Modifier.weight(1f)) {
                        Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        val sub = listOf(rel, if (m.role != "Yönetici") com.berkeozkul.babylog.sync.permsLabel(m.perms).lowercase() else "", if (m.me) "siz" else "").filter { it.isNotBlank() }.joinToString(" · ").replaceFirstChar { it.uppercase() }
                        if (sub.isNotBlank()) Text(sub, fontSize = 13.sp, color = c.textMuted)
                    }
                    if (m.role.isNotBlank()) Text(m.role, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c.surfaceSubtle).padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
        }
        if (SyncConfig.isConfigured && code == null) Text(
            "Kodum var, katılacağım", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.primary,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp).heightIn(min = 44.dp).clickable { joining = true }.wrapContentHeight(),
        )
        if (code != null) Box(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp))
                .border(1.dp, c.warning, RoundedCornerShape(12.dp)).clickable { leaving = true },
            contentAlignment = Alignment.Center,
        ) { Text("Aileden ayrıl", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.warning) }
        Spacer(Modifier.height(12.dp))
    }

    editing?.let { m -> MemberEditSheet(m, controller, onDismiss = { editing = null }, onChanged = { scope.launch { refresh() } }) }
    if (askName) {
        var n by remember { mutableStateOf(displayName) }
        DesignSheet("Adınız", { askName = false }) {
            Text("Kayıtlarda “kim ekledi” olarak bu ad görünür.", fontSize = 14.sp, color = c.textMuted)
            Spacer(Modifier.height(12.dp))
            DesignInput(n, { n = it }, "Örn. Zeynep")
            PrimaryAction("Devam", enabled = n.isNotBlank()) { displayName = n.trim(); askName = false; createFamily() }
        }
    }
    if (leaving) DesignSheet("Aileden ayrılmak istiyor musunuz?", { leaving = false }) {
        Text("Kayıtlarınız bu telefonda kalır, ama artık aileyle eşitlenmez. Ailedeki diğer kişilerin kayıtları silinmez, sizin eklediğiniz kayıtlar da ailede kalır.",
            fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong)
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(c.warning)
            .clickable { scope.launch { controller.leave(); info = null; connectedCode = null; leaving = false } }, contentAlignment = Alignment.Center) {
            Text("Ayrıl", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White)
        }
        Spacer(Modifier.height(8.dp))
        FamBtn("Vazgeç", filled = false) { leaving = false }
    }
}

@Composable
private fun FamBtn(text: String, filled: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(if (filled) cs.primary else c.surface)
            .then(if (filled) Modifier else Modifier.border(1.dp, c.border, RoundedCornerShape(10.dp))).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (filled) cs.onPrimary else c.textStrong) }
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
    backupIo: BackupIo? = null,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var lockedUntil by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { lockedUntil = controller.lockedUntil() }
    var code by remember { mutableStateOf(initialCode.orEmpty()) }
    var error by remember { mutableStateOf<FamilyError?>(null) }
    var busy by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<InvitePreview?>(null) }
    var myName by remember { mutableStateOf(displayName) }
    LaunchedEffect(Unit) {
        controller.repo.getSetting(KEY_DISPLAY_NAME)?.takeIf { it.isNotBlank() && myName.isBlank() }?.let { myName = it }
    }

    LaunchedEffect(Unit) {
        if (code.isEmpty()) clipboard.getText()?.text?.filter { it.isDigit() }?.takeIf { it.length == 6 }?.let { code = it }
    }

    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    // Bağlantı / QR ile gelen kod: elle "Katıl"a basmadan kontrol edilir ve davet sheet'i açılır
    LaunchedEffect(initialCode) {
        if (initialCode != null && normalizeInviteCode(initialCode).length == 6 && preview == null) {
            busy = true; error = null
            runCatching { controller.previewInvite(SyncConfig.SUPABASE_URL, SyncConfig.SUPABASE_ANON_KEY, code) }
                .onSuccess { preview = it }
                .onFailure { error = it.toFamilyError(); lockedUntil = controller.lockedUntil() }
            busy = false
        } else runCatching { focus.requestFocus() }
    }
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
                val left = lockedUntil?.let { ((it - Clock.System.now().toEpochMilliseconds()) / 60_000 + 1).coerceAtLeast(1) }
                Text(if (e == FamilyError.RATE_LIMITED && left != null) "5 kez hatalı kod girildi. $left dakika sonra tekrar deneyin." else e.message,
                    fontSize = 14.sp, color = c.textMuted, lineHeight = 20.sp)
            }
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
            PrimaryAction(if (busy) "Kontrol ediliyor…" else "Katıl", top = 0.dp, enabled = code.length == 6 && !busy) {
                scope.launch {
                    busy = true; error = null
                    runCatching { controller.previewInvite(SyncConfig.SUPABASE_URL, SyncConfig.SUPABASE_ANON_KEY, code) }
                        .onSuccess { preview = it }
                        .onFailure { error = it.toFamilyError(); lockedUntil = controller.lockedUntil() }
                    busy = false
                }
            }
        }
        Text("Davet bağlantısıyla geldiyseniz kod zaten yazılıdır.", fontSize = 13.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp))
    }

    preview?.let { p ->
        JoinInviteSheet(controller, p, code, myName, { myName = it }, babyNames, backupIo,
            onDismiss = { preview = null },
            onJoined = { preview = null; onJoined() },
            onError = { preview = null; error = it })
    }
}


/** Tasarım FamilyJoin · 2–3: davet sheet'i (üyeler + bebek, yakınlık, ad, yerel kayıt seçimi). */
@Composable
private fun JoinInviteSheet(
    controller: FamilySyncController, p: InvitePreview, code: String, myName: String, onName: (String) -> Unit,
    localBabyNames: String, backupIo: BackupIo?, onDismiss: () -> Unit, onJoined: () -> Unit, onError: (FamilyError) -> Unit,
) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val inviter = p.inviter.ifBlank { "Aileniz" }
    val baby = p.babies.ifBlank { "Bebeğin" }
    var relation by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var localCount by remember { mutableStateOf(0) }
    var mode by remember { mutableStateOf(FamilySyncController.LocalMode.MERGE) }
    var backedUp by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { localCount = controller.localRecords() }

    DesignSheet("$inviter sizi davet etti", onDismiss) {
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            p.members.ifEmpty { listOf(inviter) }.take(4).forEach { n ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MemberAvatar(n, 52)
                    Text(n, fontSize = 12.sp, color = c.textMuted, maxLines = 1)
                }
            }
            Box(Modifier.width(1.dp).height(52.dp).background(c.border))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(
                    androidx.compose.ui.graphics.Color(0xFFF3E3D6), androidx.compose.ui.graphics.Color(0xFFE8C9B6)))).semantics { contentDescription = "Bebek" })
                Text(baby, fontSize = 12.sp, color = c.textMuted, maxLines = 1)
            }
        }
        Text("${trPossessive(baby)} nesi oluyorsunuz?", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.berkeozkul.babylog.sync.FAMILY_RELATIONS.forEach { r ->
                val on = r == relation
                Row(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (on) cs.primaryContainer else c.surface)
                        .border(if (on) 2.dp else 1.dp, if (on) cs.primary else c.border, RoundedCornerShape(10.dp))
                        .clickable { relation = r }.padding(horizontal = 14.dp).semantics { selected = on },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (on) Icon(BebekIcons.line(BebekIcons.Check), null, Modifier.size(16.dp), tint = cs.onPrimaryContainer)
                    Text(r, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) cs.onPrimaryContainer else c.textStrong,
                        modifier = Modifier.wrapContentHeight())
                }
            }
        }
        Text("Adınız", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
        DesignInput(myName, onName, "Örn. Ayten")
        Text("Kayıtlarda “kim ekledi” olarak görünür.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
        if (localCount > 0) {
            Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.5.dp, c.warning, RoundedCornerShape(12.dp)).padding(12.dp)) {
                Text("Bu telefonda $localCount kayıt var", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text("Bunlarla ne yapalım?", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                listOf(
                    Triple(FamilySyncController.LocalMode.MERGE, "Aileye ekle", "Aynı bebekse kayıtlar birleşir"),
                    Triple(FamilySyncController.LocalMode.REPLACE, "Yedekle ve kaldır", "Dosyaya kaydedilir, telefon temizlenir"),
                ).filter { it.first == FamilySyncController.LocalMode.MERGE || backupIo != null }.forEach { (m, t, s) ->
                    val on = mode == m
                    Row(
                        Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) cs.primaryContainer else c.surface)
                            .border(if (on) 2.dp else 1.dp, if (on) cs.primary else c.border, RoundedCornerShape(12.dp))
                            .clickable { mode = m; backedUp = false }.padding(12.dp).semantics { selected = on },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text(s, fontSize = 13.sp, color = c.textMuted)
                        }
                        Box(Modifier.size(22.dp).clip(CircleShape).then(if (on) Modifier.background(cs.primary) else Modifier.border(2.dp, c.border, CircleShape)), contentAlignment = Alignment.Center) {
                            if (on) Icon(BebekIcons.line(BebekIcons.Check), null, Modifier.size(14.dp), tint = cs.onPrimary)
                        }
                    }
                }
                if (mode == FamilySyncController.LocalMode.REPLACE && backedUp) Text("Yedeği kaydettiyseniz “Katıl”a basın; telefondaki kayıtlar sonra silinir.",
                    fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            Text("${trPossessive(baby)} uyku, beslenme, sağlık ve büyüme kayıtlarını görürsünüz. Seçtiğiniz role göre kayıt ekleyebilirsiniz; $inviter bunu sonra değiştirebilir. Anne bölümü kimseyle paylaşılmaz.",
                fontSize = 13.sp, lineHeight = 19.5.sp, color = c.textStrong,
                modifier = Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(12.dp))
        }
        val needsBackup = localCount > 0 && mode == FamilySyncController.LocalMode.REPLACE && !backedUp
        CancelSaveRow(
            primary = when { busy -> "Katılınıyor…"; needsBackup -> "Yedekle"; else -> "Katıl" },
            onCancel = onDismiss, enabled = !busy && myName.isNotBlank() && relation != null,
        ) {
            if (needsBackup) {
                scope.launch {
                    backupIo?.shareBackup("babylog-yedek-${com.berkeozkul.babylog.data.Repository.today()}.json", controller.repo.exportJson())
                    backedUp = true
                }
                return@CancelSaveRow
            }
            scope.launch {
                busy = true
                controller.repo.setSetting(KEY_DISPLAY_NAME, myName.trim())
                runCatching {
                    controller.joinFamilyDirect(SyncConfig.SUPABASE_URL, SyncConfig.SUPABASE_ANON_KEY, code, myName.trim(), relation!!,
                        if (localCount > 0) mode else FamilySyncController.LocalMode.REPLACE)
                }.onSuccess { onJoined() }.onFailure { onError(it.toFamilyError()) }
                busy = false
            }
        }
    }
}

/** Yönetici: üyenin yakınlığını ve izinlerini değiştir ya da aileden çıkar. */
@Composable
internal fun MemberEditSheet(m: com.berkeozkul.babylog.sync.FamilyMember, controller: FamilySyncController, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var relation by remember { mutableStateOf(m.relation.ifBlank { "Diğer" }) }
    var perms by remember { mutableStateOf(m.perms) }
    var confirmRemove by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    DesignSheet(m.name.ifBlank { "Aile üyesi" }, onDismiss, subtitle = "Rol ve izinler") {
        Text("Bebeğin nesi?", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 12.dp))
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.berkeozkul.babylog.sync.FAMILY_RELATIONS.forEach { r ->
                val on = r == relation
                Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (on) cs.primaryContainer else c.surface)
                    .border(if (on) 2.dp else 1.dp, if (on) cs.primary else c.border, RoundedCornerShape(10.dp))
                    .clickable { relation = r; perms = com.berkeozkul.babylog.sync.defaultPerms(r) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    Text(r, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) cs.onPrimaryContainer else c.textStrong)
                }
            }
        }
        Text("İzinler", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(12.dp))) {
            com.berkeozkul.babylog.sync.PERMS.forEachIndexed { i, (k, label) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { perms = k }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    Box(Modifier.size(22.dp).clip(CircleShape).then(if (perms == k) Modifier.background(cs.primary) else Modifier.border(2.dp, c.border, CircleShape)), contentAlignment = Alignment.Center) {
                        if (perms == k) Icon(BebekIcons.line(BebekIcons.Check), null, Modifier.size(14.dp), tint = cs.onPrimary)
                    }
                }
            }
        }
        if (failed) Text("Kaydedilemedi. İnternet bağlantınızı kontrol edin.", fontSize = 13.sp, color = c.warning, modifier = Modifier.padding(top = 8.dp))
        PrimaryAction(if (busy) "Kaydediliyor…" else "Kaydet", enabled = !busy) {
            scope.launch {
                busy = true; failed = false
                runCatching { controller.updateMember(m.id, relation, perms) }.onSuccess { onChanged(); onDismiss() }.onFailure { failed = true }
                busy = false
            }
        }
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.warning, RoundedCornerShape(10.dp))
            .clickable(enabled = !busy) { confirmRemove = true }, contentAlignment = Alignment.Center) {
            Text("Aileden çıkar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.warning)
        }
    }
    if (confirmRemove) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text("${m.name.ifBlank { "Bu kişi" }} aileden çıkarılsın mı?") },
        text = { Text("Artık ailenin kayıtlarını görmez ve yeni kayıt ekleyemez. Eklediği kayıtlar ailede kalır.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = {
            confirmRemove = false
            scope.launch { runCatching { controller.removeMember(m.id) }.onSuccess { onChanged(); onDismiss() }.onFailure { failed = true } }
        }) { Text("Çıkar", color = c.warning) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmRemove = false }) { Text("Vazgeç") } },
    )
}
