package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.sound.NoisePlayer
import com.berkeozkul.babylog.sound.NoiseType
import com.berkeozkul.babylog.sound.NowPlaying
import com.berkeozkul.babylog.sound.SoundMix
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.minus

private data class SoundDef(val type: NoiseType, val icon: ImageVector, val name: String, val sub: String = "")

private val ICON_SHUSH = BebekIcons.line("M4 12 c2 -2 4 -2 6 0 s4 2 6 0M4 16 c2 -2 4 -2 6 0 s4 2 6 0M18 8 v8")
private val ICON_TREE = BebekIcons.line("M12 3 l6 8 h-3.5 l4 5 H5.5 l4 -5 H6zM12 16 v5")
private val ICON_FIRE = BebekIcons.line("M12 21 c-3.6 0 -6 -2.4 -6 -5.6 0 -3.4 3 -5 3.4 -8.4 2.2 1.4 3 3.2 3 5 1 -.8 1.6 -2 1.6 -3.4 2.4 1.8 4 4.2 4 6.8 0 3.2 -2.4 5.6 -6 5.6z")
private val ICON_BIRD = BebekIcons.line("M4 14 c3 0 5 -2 6 -5 a4 4 0 0 1 8 1 l2.5 .5 -2.5 1.5 c0 4 -3 7 -8 7 -3 0 -5 -1.5 -6 -5zM15 9.5 v.01")
private val ICON_DRYER = BebekIcons.line("M4 9 a5 5 0 0 1 5 -5 h9 v8 H9 a5 5 0 0 1 -5 -3zM10 12 l-1 8 h3 l1 -8M20 6 h1M20 10 h1")
private val ICON_CAR = BebekIcons.line("M4 16 v-4 l2 -5 h12 l2 5 v4zM4 16 v2 h3 v-2M17 16 v2 h3 v-2M4 12 h16M7.5 14 v.01M16.5 14 v.01")
private val ICON_WASHER = BebekIcons.line("M5 3 h14 v18 H5zM5 7 h14M12 17.5 a3.5 3.5 0 1 0 0 -7 3.5 3.5 0 0 0 0 7zM8 5 v.01")
private val ICON_AC = BebekIcons.line("M3 5 h18 v7 H3zM6 9 h12M7 15 c0 2 -1 3 -1 4M12 15 v4M17 15 c0 2 1 3 1 4")
private val ICON_WOMB = BebekIcons.line("M12 21 a7 7 0 1 0 0 -14 7 7 0 0 0 0 14zM12 3 v4M11 15 a2 2 0 1 0 2 -2")
private val ICON_MIX = BebekIcons.line("M4 6 h10M18 6 h2M4 12 h4M12 12 h8M4 18 h12M20 18 h0M16 4 v4M10 10 v4M18 16 v4")
private val ICON_TIMER = BebekIcons.line("M12 21.5 a8 8 0 1 0 0 -16 8 8 0 0 0 0 16zM12 9.5 v4 l2.5 1.5M10 2.5 h4M18.5 6 l1.5 -1.5")
private val ICON_MOON = BebekIcons.line(BebekIcons.Moon)

private val SECTIONS: List<Pair<String, List<SoundDef>>> = listOf(
    "GÜRÜLTÜ" to listOf(
        SoundDef(NoiseType.WHITE, BtIcons.BeyazGurultu, "Beyaz"),
        SoundDef(NoiseType.PINK, BtIcons.BeyazGurultu, "Pembe", "daha yumuşak"),
        SoundDef(NoiseType.BROWN, BtIcons.BeyazGurultu, "Kahverengi", "en derin"),
    ),
    "ANNE KARNI" to listOf(
        SoundDef(NoiseType.WOMB, ICON_WOMB, "Anne karnı"),
        SoundDef(NoiseType.HEARTBEAT, BtIcons.KalpAtisi, "Kalp atışı"),
        SoundDef(NoiseType.SHUSH, ICON_SHUSH, "Şşş"),
    ),
    "DOĞA" to listOf(
        SoundDef(NoiseType.RAIN, BtIcons.Yagmur, "Yağmur"),
        SoundDef(NoiseType.OCEAN, BebekIcons.line(BebekIcons.Wave), "Okyanus"),
        SoundDef(NoiseType.FOREST, ICON_TREE, "Orman"),
        SoundDef(NoiseType.FIRE, ICON_FIRE, "Şömine"),
        SoundDef(NoiseType.WAVES, BebekIcons.line(BebekIcons.Wave), "Dalgalar"),
        SoundDef(NoiseType.BIRDS, ICON_BIRD, "Kuş sesleri"),
    ),
    "EV SESLERİ" to listOf(
        SoundDef(NoiseType.FAN, BtIcons.Vantilator, "Vantilatör"),
        SoundDef(NoiseType.HAIRDRYER, ICON_DRYER, "Saç kurutma"),
        SoundDef(NoiseType.CAR, ICON_CAR, "Araba", "yolculuk"),
        SoundDef(NoiseType.WASHER, ICON_WASHER, "Çamaşır makinesi"),
        SoundDef(NoiseType.VACUUM, BtIcons.BeyazGurultu, "Süpürge"),
        SoundDef(NoiseType.AC, ICON_AC, "Klima"),
    ),
    "NİNNİLER" to listOf(
        SoundDef(NoiseType.LULLABY, BtIcons.Ninni, "Sakin ninni", "enstrümantal"),
        SoundDef(NoiseType.MUSICBOX, BtIcons.Ninni, "Müzik kutusu"),
    ),
)
private val ALL_SOUNDS = SECTIONS.flatMap { it.second }
private fun def(t: NoiseType) = ALL_SOUNDS.firstOrNull { it.type == t }
private fun iconOf(t: NoiseType) = def(t)?.icon ?: BtIcons.BeyazGurultu

private const val MIXES_KEY = "sound_mixes"
private const val LOG_SLEEP_KEY = "sound_log_sleep"
private const val MAX_LAYERS = 3

@kotlinx.serialization.Serializable
private data class SavedMix(val name: String, val layers: List<String>, val volumes: List<Float>)

private fun mmss(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}" else "$m:${sec.toString().padStart(2, '0')}"
}

private fun nowMs() = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

/** Çalarken her saniye yenilenen zaman; süre dolunca durumu temizler. */
@Composable
private fun rememberClock(periodMs: Long = 1000): Long {
    var t by remember { mutableLongStateOf(nowMs()) }
    LaunchedEffect(NowPlaying.mix, NowPlaying.paused) {
        while (NowPlaying.mix != null) { NowPlaying.expireIfDone(); t = nowMs(); delay(periodMs) }
    }
    return t
}

private fun leftText(now: Long): String? = if (NowPlaying.endsAt > 0) mmss(NowPlaying.endsAt - now) else null

@Composable
fun SoundsScreen(player: NoisePlayer, modifier: Modifier = Modifier, onBack: () -> Unit = {}, repo: Repository? = null, babyName: String = "") {
    val pageState = remember { mutableStateOf("library") }
    com.berkeozkul.babylog.ui.motion.PageSwitch(pageState.value, { it == "library" }, modifier) { shown ->
        SoundsInner(player, Modifier.fillMaxSize(), onBack, repo, babyName, pageState, shown)
    }
}

@Composable
private fun SoundsInner(player: NoisePlayer, modifier: Modifier, onBack: () -> Unit, repo: Repository?, babyName: String, pageState: androidx.compose.runtime.MutableState<String>, shown: String) {
    NowPlaying.player = player
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val json = remember { kotlinx.serialization.json.Json { ignoreUnknownKeys = true } }
    var page by pageState // library | player | night
    var mixerOpen by remember { mutableStateOf(false) }
    var timerOpen by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(listOf<SavedMix>()) }
    var logSleep by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        repo?.let { r ->
            saved = r.getSetting(MIXES_KEY)?.let { runCatching { json.decodeFromString<List<SavedMix>>(it) }.getOrNull() }.orEmpty()
            logSleep = r.getSetting(LOG_SLEEP_KEY) == "1"
        }
    }
    fun persistMixes(list: List<SavedMix>) { saved = list; repo?.let { r -> scope.launch { r.setSetting(MIXES_KEY, json.encodeToString(list)) } } }
    fun play(m: SoundMix) {
        val wasIdle = NowPlaying.mix == null
        NowPlaying.startMix(m)
        if (wasIdle && logSleep) repo?.let { r -> scope.launch { if (r.eventsSince(Repository.today().minus(1, kotlinx.datetime.DateTimeUnit.DAY).toString()).none { it.type == "SLEEP" && it.detail == null }) r.addEvent("SLEEP", null) } }
    }
    fun toggleLayer(t: NoiseType) {
        val cur = NowPlaying.mix
        if (cur == null || NowPlaying.paused) { play(SoundMix(listOf(t))); return }
        val i = cur.layers.indexOf(t)
        when {
            i >= 0 && cur.layers.size == 1 -> NowPlaying.stop()
            i >= 0 -> play(SoundMix(cur.layers.filterIndexed { k, _ -> k != i }, cur.volumes.toList().filterIndexed { k, _ -> k != i }))
            cur.layers.size >= MAX_LAYERS -> play(SoundMix(cur.layers.drop(1) + t, cur.volumes.toList().drop(1) + 0.6f))
            else -> play(SoundMix(cur.layers + t, cur.volumes.toList() + 0.6f))
        }
    }
    val now = rememberClock()

    when (shown) {
        "night" -> { NightScreen(now) { page = "player" }; return }
        "player" -> if (NowPlaying.mix != null) {
            PlayerPage(now, modifier, logSleep,
                onBack = { page = "library" },
                onMixer = { mixerOpen = true },
                onTimer = { timerOpen = true },
                onNight = { page = "night" },
                onLogSleep = { v -> logSleep = v; repo?.let { r -> scope.launch { r.setSetting(LOG_SLEEP_KEY, if (v) "1" else "0") } } })
        } else page = "library"
        else -> Box(modifier.fillMaxSize().background(c.background)) {
            Column(Modifier.fillMaxSize()) {
                SoundHeader("Uyku sesleri", babyName.ifBlank { null }, onBack, ICON_MIX, "Ses karıştırıcı") { mixerOpen = true }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = if (NowPlaying.mix != null) 96.dp else 24.dp)) {
                    if (saved.isNotEmpty()) {
                        SectionLabel("KAYITLI KARIŞIMLAR")
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            saved.forEach { sm ->
                                Row(
                                    Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(22.dp))
                                        .clickable {
                                            val layers = sm.layers.mapNotNull { n -> runCatching { NoiseType.valueOf(n) }.getOrNull() }
                                            if (layers.isNotEmpty()) play(SoundMix(layers, sm.volumes))
                                        }.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(ICON_MIX, null, Modifier.size(18.dp), tint = c.textStrong)
                                    Text(sm.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                        }
                    }
                    val active = NowPlaying.mix?.takeIf { !NowPlaying.paused }?.layers.orEmpty()
                    SECTIONS.forEach { (title, items) ->
                        SectionLabel(title)
                        items.chunked(3).forEach { row ->
                            Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { s -> SoundTile(s, s.type in active, Modifier.weight(1f)) { toggleLayer(s.type) } }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    Text("Bir sese dokunun; çalarken başka seslere dokunarak en fazla 3 katman ekleyebilirsiniz.",
                        fontSize = 13.sp, lineHeight = 19.sp, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                }
            }
            if (NowPlaying.mix != null) MiniPlayer(now, Modifier.align(Alignment.BottomCenter)) { page = "player" }
        }
    }

    if (mixerOpen) MixerSheet(
        onDismiss = { mixerOpen = false },
        onSave = { name ->
            NowPlaying.mix?.let { m -> persistMixes(listOf(SavedMix(name, m.layers.map { it.name }, m.volumes.toList())) + saved.filter { it.name != name }) }
            mixerOpen = false
        },
        onRemove = { t -> toggleLayer(t) },
    )
    if (timerOpen) TimerSheet({ timerOpen = false }) { minutes, fade, dark ->
        NowPlaying.setTimer(minutes, fade)
        timerOpen = false
        if (dark && NowPlaying.mix != null) page = "night"
    }
}

@Composable
private fun SoundHeader(title: String, subtitle: String?, onBack: () -> Unit, action: ImageVector?, actionDesc: String = "", onAction: () -> Unit = {}) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            Icon(LineIcons.ChevronLeft, "Geri", Modifier.size(22.dp), tint = c.textStrong)
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            subtitle?.let { Text(it, fontSize = 13.sp, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (action != null) Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onAction), contentAlignment = Alignment.Center) {
            Icon(action, actionDesc, Modifier.size(22.dp), tint = c.textStrong)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.65.sp, color = LocalBebekColors.current.textMuted,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp))
}

@Composable
private fun SoundTile(s: SoundDef, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(
        modifier.heightIn(min = 92.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) c.actionContainer else c.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.action else c.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (selected) Icon(LineIcons.Check, "Çalıyor", Modifier.align(Alignment.TopEnd).then(com.berkeozkul.babylog.ui.motion.popIn()).size(16.dp), tint = c.action)
        Column(Modifier.heightIn(min = 72.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(s.icon, null, Modifier.padding(top = 2.dp).size(22.dp), tint = c.textStrong)
            Column {
                Text(s.name, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                if (s.sub.isNotEmpty()) Text(s.sub, fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
private fun MiniPlayer(now: Long, modifier: Modifier, onOpen: () -> Unit) {
    val m = NowPlaying.mix ?: return
    val ink = Color(0xFFF7F5F0)
    Row(
        modifier.padding(horizontal = 12.dp, vertical = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF202522))
            .clickable(onClick = onOpen).padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(iconOf(m.layers.first()), null, Modifier.size(22.dp), tint = ink)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(m.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    NowPlaying.paused -> "Duraklatıldı"
                    NowPlaying.endsAt > 0 -> "${leftText(now)} sonra ${if (NowPlaying.fadeMinutes > 0) "yavaşça " else ""}kapanır"
                    else -> "Sürekli çalıyor"
                },
                fontSize = 12.sp, color = ink.copy(alpha = .75f),
            )
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(ink).clickable { if (NowPlaying.paused) NowPlaying.resume() else NowPlaying.pause() },
            contentAlignment = Alignment.Center,
        ) { Icon(if (NowPlaying.paused) BtIcons.Oynat else BtIcons.Duraklat, if (NowPlaying.paused) "Sürdür" else "Duraklat", Modifier.size(20.dp), tint = Color(0xFF202522)) }
    }
}

@Composable
private fun PlayerPage(
    now: Long, modifier: Modifier, logSleep: Boolean,
    onBack: () -> Unit, onMixer: () -> Unit, onTimer: () -> Unit, onNight: () -> Unit, onLogSleep: (Boolean) -> Unit,
) {
    val c = LocalBebekColors.current
    val m = NowPlaying.mix ?: return
    Column(modifier.fillMaxSize().background(c.background)) {
        SoundHeader("Şimdi çalıyor", m.name, onBack, ICON_MIX, "Ses karıştırıcı", onMixer)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(260.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(240.dp)) {
                    listOf(240f, 190f, 140f).forEach { d ->
                        drawCircle(c.border, radius = d.dp.toPx() / 2, center = Offset(size.width / 2, size.height / 2), style = Stroke(1.dp.toPx()))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (NowPlaying.endsAt > 0) leftText(now)!! else "∞", fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(
                        when {
                            NowPlaying.paused -> "duraklatıldı"
                            NowPlaying.endsAt <= 0 -> "sürekli çalar"
                            NowPlaying.fadeMinutes > 0 -> "sonra ${NowPlaying.fadeMinutes} dk'da kısılarak kapanır"
                            else -> "sonra kapanır"
                        },
                        fontSize = 13.sp, color = c.textMuted,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(ICON_TIMER, "Zamanlayıcı", 52, onTimer)
                Box(
                    Modifier.size(76.dp).clip(CircleShape).background(c.action).clickable { if (NowPlaying.paused) NowPlaying.resume() else NowPlaying.pause() },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (NowPlaying.paused) BtIcons.Oynat else BtIcons.Duraklat, if (NowPlaying.paused) "Sürdür" else "Duraklat", Modifier.size(30.dp), tint = c.actionContent) }
                RoundButton(ICON_MOON, "Gece ekranı", 52, onNight)
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                m.layers.forEachIndexed { i, t -> LayerSlider(m, i, t) }
                Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(1.dp).background(c.border))
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(androidx.compose.ui.text.buildAnnotatedString {
                        append("Uykuyu da kaydet ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = c.textMuted)); append("· ses başlayınca uyku başlar"); pop()
                    }, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    Switch(logSleep, onLogSleep, colors = SwitchDefaults.colors(checkedTrackColor = c.action))
                }
                Text("Telefonu beşikten en az 2 metre uzakta, sesi düşük tutun.", fontSize = 13.sp, lineHeight = 19.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
                Text("Durdur", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.error,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { NowPlaying.stop(); onBack() }.padding(vertical = 10.dp))
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, desc: String, size: Int, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(Modifier.size(size.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(22.dp), tint = c.textStrong)
    }
}

@Composable
private fun LayerSlider(m: SoundMix, i: Int, t: NoiseType, showName: Boolean = true) {
    val c = LocalBebekColors.current
    var v by remember(m, i) { mutableStateOf(m.volumes[i]) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showName) {
            Icon(iconOf(t), null, Modifier.size(22.dp), tint = c.textStrong)
            Text(t.label, fontSize = 14.sp, color = c.textStrong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp).width(96.dp))
        }
        Slider(v, { v = it; m.volumes[i] = it }, Modifier.weight(1f).padding(start = 12.dp),
            colors = SliderDefaults.colors(thumbColor = c.surface, activeTrackColor = c.action, inactiveTrackColor = c.border))
    }
}

@Composable
private fun MixerSheet(onDismiss: () -> Unit, onSave: (String) -> Unit, onRemove: (NoiseType) -> Unit) {
    val c = LocalBebekColors.current
    var name by remember { mutableStateOf("Gece karışımım") }
    DesignSheet("Ses karıştırıcı", onDismiss) {
        Text("En fazla 3 ses üst üste.", fontSize = 14.sp, color = c.textMuted)
        val m = NowPlaying.mix
        if (m == null) {
            Text("Önce kütüphaneden bir sese dokunun; sonra en fazla iki ses daha ekleyebilirsiniz.", fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong, modifier = Modifier.padding(top = 12.dp))
        } else {
            m.layers.forEachIndexed { i, t ->
                Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(iconOf(t), null, Modifier.size(20.dp), tint = c.textStrong)
                        Text(t.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f).padding(start = 10.dp))
                        Box(Modifier.size(36.dp).clip(CircleShape).clickable { onRemove(t) }, contentAlignment = Alignment.Center) {
                            Icon(LineIcons.Close, "Çıkar", Modifier.size(18.dp), tint = c.textMuted)
                        }
                    }
                    LayerSlider(m, i, t, showName = false)
                }
            }
            FieldLabel("Karışım adı", top = 16)
            DesignInput(name, { name = it }, "Karışım adı", focused = true)
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryAction("Dinle") { onDismiss() }
                PrimaryAction("Kaydet", enabled = name.isNotBlank(), modifier = Modifier.weight(1f), top = 0.dp) { onSave(name.trim()) }
            }
        }
    }
}

@Composable
private fun TimerSheet(onDismiss: () -> Unit, onApply: (Int, Int, Boolean) -> Unit) {
    val c = LocalBebekColors.current
    var minutes by remember { mutableStateOf(NowPlaying.timerMinutes) }
    var fade by remember { mutableStateOf(NowPlaying.fadeMinutes) }
    var dark by remember { mutableStateOf(false) }
    DesignSheet("Zamanlayıcı", onDismiss) {
        FieldLabel("Ne kadar çalsın?", top = 16)
        val durations = listOf(15 to "15 dk", 30 to "30 dk", 45 to "45 dk", 60 to "1 sa", 120 to "2 sa", 0 to "Sürekli")
        OptionGrid(durations, minutes) { minutes = it }
        FieldLabel("Kapanırken", top = 16)
        OptionGrid(listOf(0 to "Hemen", 1 to "1 dk kısılarak", 5 to "5 dk kısılarak"), fade) { fade = it }
        Row(Modifier.padding(top = 14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Ekranı karart", fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
            Switch(dark, { dark = it }, colors = SwitchDefaults.colors(checkedTrackColor = c.action))
        }
        PrimaryAction("Uygula") { onApply(minutes, fade, dark) }
    }
}

@Composable
private fun OptionGrid(options: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalBebekColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (v, label) ->
                    val sel = v == selected
                    Row(
                        Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (sel) c.actionContainer else c.surface)
                            .border(if (sel) 2.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(10.dp)).clickable { onSelect(v) }.padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (sel) Icon(LineIcons.Check, null, com.berkeozkul.babylog.ui.motion.popOn(true).padding(end = 4.dp).size(14.dp), tint = c.textStrong)
                        Text(label, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Gece ekranı: neredeyse karanlık; çift dokununca çıkar. */
@Composable
private fun NightScreen(now: Long, onExit: () -> Unit) {
    val dim = Color(0xFF5B6660)
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures(onDoubleTap = { onExit() }) }) {
        Column(Modifier.align(Alignment.Center).padding(bottom = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(ICON_MOON, null, Modifier.size(24.dp), tint = dim)
            Text(if (NowPlaying.endsAt > 0) leftText(now)!! else "∞", fontSize = 56.sp, fontWeight = FontWeight.Light, color = dim, modifier = Modifier.padding(top = 8.dp))
            Text(NowPlaying.mix?.name.orEmpty(), fontSize = 14.sp, color = dim, modifier = Modifier.padding(top = 4.dp))
        }
        Text("Çıkmak için iki kez dokunun", fontSize = 13.sp, color = Color(0xFF3E4844),
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 60.dp))
    }
}

/** Compact "now playing" strip shown on Today while a sleep sound is on. */
@Composable
fun NowPlayingBar(modifier: Modifier = Modifier, onOpen: () -> Unit = {}) {
    val c = LocalBebekColors.current
    val now = rememberClock(15_000)
    val m = NowPlaying.mix ?: return
    Row(
        modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(12.dp)).clickable(onClick = onOpen).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).then(with(com.berkeozkul.babylog.ui.motion.AliveMods) { Modifier.breathing2(!NowPlaying.paused, c.action) }), contentAlignment = Alignment.Center) {
            if (NowPlaying.paused) Icon(iconOf(m.layers.first()), null, Modifier.size(20.dp), tint = c.textStrong)
            else com.berkeozkul.babylog.ui.NiniMascot(com.berkeozkul.babylog.ui.NiniState.HEADPHONES, 28.dp,
                fallback = { Icon(iconOf(m.layers.first()), null, Modifier.size(20.dp), tint = c.textStrong) })
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(m.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (NowPlaying.paused) "Duraklatıldı" else if (NowPlaying.endsAt > 0) "${((NowPlaying.endsAt - now) / 60_000 + 1).coerceAtLeast(0)} dk kaldı" else "Çalıyor", fontSize = 12.sp, color = c.textMuted)
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable { if (NowPlaying.paused) NowPlaying.resume() else NowPlaying.pause() },
            contentAlignment = Alignment.Center,
        ) { Icon(if (NowPlaying.paused) BtIcons.Oynat else BtIcons.Duraklat, if (NowPlaying.paused) "Sürdür" else "Duraklat", Modifier.size(20.dp), tint = c.textStrong) }
        Text("Durdur", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.action,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { NowPlaying.stop() }.padding(horizontal = 10.dp, vertical = 12.dp))
    }
}
