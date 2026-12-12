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

/** Hazır komutlar: (eylem, söylenecek cümle, ikon). iOS'ta Siri App Shortcuts, Android'de uygulama kısayolları. */
internal val VOICE_COMMANDS = listOf(
    Triple("voice_nurse_left", "Sol emzirme başladı", "nurse"),
    Triple("voice_nurse_end", "Emzirme bitti", "nurse"),
    Triple("voice_sleep", "Bebek uyudu", "sleep"),
    Triple("voice_wake", "Uyandı", "sun"),
    Triple("voice_pee", "Çiş yaptı", "diaper"),
    Triple("voice_poop", "Kaka yaptı", "diaper"),
    Triple("voice_feed", "Mama 120 ml", "feed"),
)

@Composable
internal fun VoiceSettingsPage(repo: Repository, babyName: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    var added by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(Unit) { added = repo.getSetting("voice_added")?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet() }
    DetailPage("Sesli kısayollar", onBack, modifier, subtitle = if (IS_IOS) "Siri ve Kısayollar" else "Asistan ve kısayollar") {
        Text(
            buildAnnotatedString {
                if (IS_IOS) {
                    append("Telefona dokunmadan kayıt ekleyin: “Hey Siri, ")
                    withStyle(SpanStyle(color = c.textStrong, fontWeight = FontWeight.Bold)) { append("BabyLog") }
                    append("'te sol emzirme başladı” deyin. ")
                } else {
                    append("Uygulama simgesine basılı tutun ya da kısayolu ana ekrana sürükleyin; tek dokunuşla kayıt eklenir. ")
                }
                append("Kayıt şu an seçili bebeğe ($babyName) eklenir.\n\n")
                withStyle(SpanStyle(color = c.textStrong, fontWeight = FontWeight.Bold)) { append("Uygulama adını söylemeden: ") }
                append("Bugün ekranındaki mikrofona dokunup serbestçe konuşun — “bebeğin bezini kaydet”, “kaka yaptı”, “120 ml mama”, “sağ emzirme”, “uyudu”, “ateş 38,2”, “ilaç verdim”. ")
                if (IS_IOS) append("Siri için Kısayollar uygulamasında kendi cümlenizle bir kısayol oluşturup “BabyLog'a kaydet” eylemini ekleyebilirsiniz; Apple yerleşik Siri cümlelerinde uygulama adını şart koşuyor.")
            },
            fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
        )
        SectionCaps("Hazır komutlar · ${added.size} / ${VOICE_COMMANDS.size} eklendi", top = 24)
        if (added.size < VOICE_COMMANDS.size) Row(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp)).background(c.textStrong)
                .clickable {
                    val all = VOICE_COMMANDS.map { it.first }.toSet()
                    added = all
                    scope.launch { repo.setSetting("voice_added", all.joinToString(",")) }
                    if (IS_IOS) runCatching { uri.openUri("shortcuts://") }
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Plus, null, tint = c.background, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (IS_IOS) "Tümünü Siri'ye ekle" else "Tümünü ekle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.background)
        }
        VOICE_COMMANDS.forEach { (id, phrase, icon) ->
            ListRow(
                "“$phrase”", chevron = false,
                leading = {
                    Icon(
                        when (icon) { "nurse" -> LineIcons.Nurse; "sleep" -> LineIcons.Moon; "sun" -> NewIcons.Sun; "diaper" -> LineIcons.Diaper; else -> LineIcons.Formula },
                        null, tint = c.textMuted, modifier = Modifier.size(20.dp),
                    )
                },
                end = {
                    if (id in added) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(LineIcons.Check, null, tint = c.success, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Eklendi", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.success)
                    } else Row(
                        Modifier.heightIn(min = 40.dp).border(1.dp, c.border, RoundedCornerShape(10.dp))
                            .clickable {
                                val next = added + id
                                added = next
                                scope.launch { repo.setSetting("voice_added", next.joinToString(",")) }
                                if (IS_IOS) runCatching { uri.openUri("shortcuts://") }
                            }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(LineIcons.Plus, null, tint = c.textStrong, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (IS_IOS) "Siri'ye ekle" else "Ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    }
                },
            )
        }
        if (IS_IOS) Row(
            Modifier.clickable { runCatching { uri.openUri("shortcuts://") } }.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Plus, null, tint = c.action, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Kendi komutunu oluştur (Kısayollar)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action)
        }
        Column(Modifier.padding(bottom = 24.dp)) {}
    }
}
