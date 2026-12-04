package com.bebektakip.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun MedicalSafetyBanner(
    title: String = "Tıbbi bilgi uyarısı",
    message: String = "Bu uygulama kayıt tutar; tanı koymaz ve doktor değerlendirmesinin yerini almaz.",
    critical: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val background = if (critical) Color(0xFFFDE7E7) else Color(0xFFFFF3D6)
    val foreground = if (critical) Color(0xFF9C2F35) else Color(0xFF765716)
    Row(
        modifier.fillMaxWidth().background(background, RoundedCornerShape(16.dp)).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = foreground)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = foreground)
            Text(message, style = MaterialTheme.typography.bodySmall, color = foreground)
        }
    }
}
