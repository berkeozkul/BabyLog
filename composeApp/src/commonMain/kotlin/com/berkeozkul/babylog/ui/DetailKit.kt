package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/** Detail page: back chevron, title + optional subtitle, optional right action, bottom border. */
@Composable
internal fun DetailPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
    scroll: Boolean = true,
    divider: Boolean = true,
    actionPill: Boolean = false,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalBebekColors.current
    Column(modifier.fillMaxSize().background(c.background).then(with(com.berkeozkul.babylog.ui.motion.PageEnterMod) { Modifier.enter() })) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                BebekIcon(BebekIcons.ChevronLeft, "Geri", size = 22.dp, tint = c.textStrong)
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = c.textMuted)
            }
            if (action != null && actionPill) {
                Text(action, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 4.dp).height(36.dp).clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(18.dp))
                        .clickable(onClick = onAction).padding(horizontal = 12.dp).wrapContentHeight(Alignment.CenterVertically))
            } else if (action != null) {
                TextButton(onClick = onAction) { Text(action, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.action) }
            }
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Column(
            Modifier.weight(1f).fillMaxWidth().let { if (scroll) it.verticalScroll(rememberScrollState()) else it },
            content = content,
        )
        if (bottom != null) Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), content = bottom)
    }
}

/** Uppercase small section label ("HATIRLATICILAR"). */
@Composable
internal fun SectionCaps(text: String, top: Int = 24) {
    Text(
        text.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp,
        color = LocalBebekColors.current.textMuted,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = top.dp, bottom = 8.dp),
    )
}

@Composable
internal fun RowDivider(inset: Int = 0) {
    Box(Modifier.fillMaxWidth().padding(start = inset.dp).height(1.dp).background(LocalBebekColors.current.border))
}

/** List row: optional leading icon, title/subtitle, trailing text, chevron. */
@Composable
internal fun ListRow(
    title: String,
    subtitle: String? = null,
    icon: String? = null,
    trailing: String? = null,
    chevron: Boolean = true,
    titleColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = LocalBebekColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(12.dp)) }
        else if (icon != null) { BebekIcon(icon, null, size = 20.dp, tint = c.textStrong); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = titleColor ?: c.textStrong)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
        }
        if (trailing != null) Text(trailing, fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 8.dp))
        if (end != null) { Spacer(Modifier.width(8.dp)); end() }
        if (chevron && onClick != null) {
            Spacer(Modifier.width(8.dp))
            BebekIcon(BebekIcons.ChevronRight, null, size = 16.dp, tint = c.textMuted)
        }
    }
    RowDivider()
}

/** List row with a switch. */
@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListRow(title, subtitle, chevron = false, end = { DesignSwitch(checked, onChange) })
}

@Composable
internal fun DesignSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalBebekColors.current
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedTrackColor = c.action, checkedThumbColor = c.surface, checkedBorderColor = c.action,
            uncheckedTrackColor = c.border, uncheckedThumbColor = c.surface, uncheckedBorderColor = c.border,
        ),
    )
}

/** Circle avatar with initial. */
@Composable
internal fun InitialAvatar(name: String, size: Int = 40) {
    val c = LocalBebekColors.current
    Box(Modifier.size(size.dp).clip(CircleShape).background(c.actionContainer), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), fontSize = (size * 0.4).sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
    }
}

@Composable
internal fun FootNote(text: String, top: Int = 16) {
    Text(
        text, fontSize = 12.sp, lineHeight = 18.sp, color = LocalBebekColors.current.textMuted,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = top.dp, bottom = 16.dp),
    )
}

/** Material date picker limited to past dates. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PastDatePicker(initial: LocalDate?, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val c = LocalBebekColors.current
    val today = Repository.today()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (initial ?: today).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                utcTimeMillis <= today.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date) }
                onDismiss()
            }) { Text("Tamam", color = c.action, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç", color = c.textMuted) } },
    ) { DatePicker(state = state) }
}

/** Plain paragraph block used on info pages. */
@Composable
internal fun Paragraphs(items: List<String>) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.forEach { Text(it, fontSize = 15.sp, lineHeight = 22.sp, color = LocalBebekColors.current.textStrong) }
    }
}
