package com.zelwifi.doctor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Emerald,
    content: @Composable ColumnScope.() -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .scale(if (focused) 1.02f else 1f)
            .clip(shape)
            .background(if (focused) Color(0xFF1A2340) else Color(0xFF121826), shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) Gold else accent.copy(alpha = 0.4f),
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun FocusableButton(
    text: String,
    accent: Color = Emerald,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val effectiveColor = if (enabled) accent else Txt.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .scale(if (focused && enabled) 1.03f else 1f)
            .clip(shape)
            .background(
                color = when {
                    !enabled -> Color(0xFF121826)
                    focused -> Color(0xFF1A2340)
                    else -> effectiveColor.copy(alpha = 0.16f)
                },
                shape = shape
            )
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) Gold else effectiveColor.copy(alpha = 0.65f),
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable(enabled = enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) (if (focused) Gold else effectiveColor) else Txt.copy(alpha = 0.4f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp,
        color = Txt.copy(alpha = 0.7f)
    )
}

@Composable
fun VerdictBadge(verdict: String, confidence: Int) {
    val color = when (verdict) {
        "OK" -> Emerald
        "HARDWARE_LIKELY" -> Danger
        "SOFTWARE_LIKELY" -> Warn
        "SIGNAL_WEAK" -> Warn
        else -> Txt.copy(alpha = 0.6f)
    }
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), shape)
            .border(1.dp, color.copy(alpha = 0.7f), shape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = "${verdict.replace("_", " ")} • $confidence%",
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatRow(label: String, value: String, accent: Color = Txt) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = Txt.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
    }
}
