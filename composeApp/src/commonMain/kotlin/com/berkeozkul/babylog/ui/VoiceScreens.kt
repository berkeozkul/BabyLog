package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.live.IS_IOS
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column

/** Hazır komutlar: (eylem, söylenecek cümle, ikon). iOS'ta Siri App Shortcuts, Android'de uygulama kısayolları. */
internal val VOICE_COMMANDS = listOf(
    Triple("voice_nurse_left", "Sol emzirme başladı", "nurse"),
    Triple("voice_nurse_right", "Sağ emzirme başladı", "nurse"),
    Triple("voice_nurse_end", "Emzirme bitti", "nurse"),
    Triple("voice_sleep", "Bebek uyudu", "sleep"),
    Triple("voice_wake", "Uyandı", "sun"),
    Triple("voice_pee", "Çiş yaptı", "diaper"),
    Triple("voice_poop", "Kaka yaptı", "diaper"),
)

@Composable
internal fun VoiceSettingsPage(repo: Repository, babyName: String, onBack: () -> Unit, modifier: Modifier = Modifier, onOpenMic: () -> Unit = {}) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    var added by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(Unit) { added = repo.getSetting("voice_added")?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet() }
    val ids = VOICE_COMMANDS.map { it.first }
    val count = ids.count { it in added }
    val allDone = count == ids.size
    val target = if (IS_IOS) "Siri’ye" else "kısayollara"
    fun add(next: Set<String>) {
        added = next
        scope.launch { repo.setSetting("voice_added", next.joinToString(",")) }
        if (IS_IOS) runCatching { uri.openUri("shortcuts://") }
    }
    DetailPage("Sesli kısayollar", onBack, modifier) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
        ) {
            if (allDone) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(LineIcons.Check, null, tint = c.success, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${ids.size} komut $target eklendi", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                }
                Text(if (IS_IOS) "“Hey Siri, BabyLog’ta …” diye başlayın" else "Uygulama simgesine basılı tutun", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
            } else {
                Text("Telefona dokunmadan kaydedin", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(if (IS_IOS) "“Hey Siri, BabyLog’ta bebek uyudu”" else "Uygulama simgesine basılı tutun, tek dokunuşla kaydedin",
                    fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                PrimaryAction(if (IS_IOS) "Tümünü Siri’ye ekle" else "Tümünü ekle", top = 12.dp) { add(ids.toSet()) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
            Text("Komutlar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.weight(1f))
            Text("$count / ${ids.size} eklendi", fontSize = 13.sp, color = c.textMuted)
        }
        Column(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)),
        ) {
            VOICE_COMMANDS.forEachIndexed { i, (id, phrase, icon) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when (icon) { "nurse" -> LineIcons.Nurse; "sleep" -> LineIcons.Moon; "sun" -> NewIcons.Sun; "diaper" -> LineIcons.Diaper; else -> LineIcons.Formula },
                        null, tint = c.textMuted, modifier = Modifier.size(20.dp),
                    )
                    Text(phrase, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    if (id in added) Icon(LineIcons.Check, "Eklendi", tint = c.success, modifier = Modifier.size(20.dp))
                    else Box(
                        Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, c.border, RoundedCornerShape(16.dp))
                            .clickable { add(added + id) }.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Ekle", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action) }
                }
            }
        }
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable(onClick = onOpenMic)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Info, null, tint = c.textStrong, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Uygulama içinden serbest konuşun", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text("Bugün ekranındaki mikrofon", fontSize = 13.sp, color = c.textMuted)
            }
            Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
        }
    }
}
