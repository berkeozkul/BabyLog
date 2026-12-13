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
                    Text("${info?.expiresAt?.let(::hoursLeft) ?: "48 sa"} geçerli · tek kullanımlık", fontSize = 13.sp, color = c.textMuted)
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
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                val name = shown(m)
                val rel = Members.of(name)?.role.orEmpty()
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = picker != null) { profileOf = name to m.me }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MemberAvatar(name, 44)
                    Column(Modifier.weight(1f)) {
                        Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        val sub = listOf(rel, if (m.me) "siz" else "").filter { it.isNotBlank() }.joinToString(" · ").replaceFirstChar { it.uppercase() }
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
