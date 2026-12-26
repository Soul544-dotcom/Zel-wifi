package com.zelwifi.doctor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zelwifi.doctor.data.PingResult
import com.zelwifi.doctor.data.ZelLogger
import com.zelwifi.doctor.viewmodel.MainViewModel
import kotlin.math.roundToInt

@Composable
fun ResultsScreen(viewModel: MainViewModel, onBack: () -> Unit, onGoToFix: () -> Unit) {
    val report by viewModel.report.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val fixRunning by viewModel.fixRunning.collectAsState()
    val fixes by viewModel.fixes.collectAsState()

    val fixFocusRequester = remember { FocusRequester() }
    val backFocusRequester = remember { FocusRequester() }

    val currentReport = report
    LaunchedEffect(currentReport) {
        try {
            if (currentReport != null) {
                fixFocusRequester.requestFocus()
            } else {
                backFocusRequester.requestFocus()
            }
        } catch (e: Exception) {
            ZelLogger.error("ResultsScreen", "LaunchedEffect", "Focus request failed", e)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(24.dp)
    ) {
        if (currentReport == null) {
            FocusableCard(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                accent = Warn
            ) {
                Text(
                    text = "No report yet — run diagnostic first",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Txt
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            FocusableButton(
                text = "BACK",
                accent = Emerald,
                onClick = onBack,
                modifier = Modifier.focusRequester(backFocusRequester)
            )
            return@Column
        }

        val verdictAccent = when (currentReport.verdict) {
            "OK" -> Emerald
            "HARDWARE_LIKELY" -> Danger
            "SOFTWARE_LIKELY" -> Warn
            "SIGNAL_WEAK" -> Warn
            else -> Txt.copy(alpha = 0.6f)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF121826), RoundedCornerShape(16.dp))
                .border(1.5.dp, verdictAccent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = currentReport.verdict.replace("_", " "),
                    style = MaterialTheme.typography.headlineMedium,
                    color = verdictAccent,
                    fontWeight = FontWeight.Bold
                )
                VerdictBadge(
                    verdict = currentReport.verdict,
                    confidence = currentReport.confidence
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${currentReport.confidence}% confidence • ${fixes.size} fixes • ${logs.size} logs" +
                    (fixRunning?.let { " • running $it" } ?: ""),
                fontSize = 12.sp,
                color = Txt.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = currentReport.summary,
                fontSize = 14.sp,
                color = Txt
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionLabel("EVIDENCE")
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFF121826), RoundedCornerShape(12.dp))
                        .border(1.dp, Emerald.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(currentReport.evidence) { item ->
                        val itemColor = when (item.severity) {
                            "ERROR" -> Danger
                            "WARN" -> Warn
                            else -> Emerald
                        }
                        Column {
                            Text(
                                text = item.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = itemColor
                            )
                            Text(
                                text = item.detail,
                                fontSize = 12.sp,
                                color = Txt.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                SectionLabel("SUGGESTIONS")
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF121826), RoundedCornerShape(12.dp))
                        .border(1.dp, Purple.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    currentReport.suggestions.forEach { suggestion ->
                        Text(
                            text = "• $suggestion",
                            fontSize = 12.sp,
                            color = Txt.copy(alpha = 0.9f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                SectionLabel("RSSI SAMPLES (${currentReport.meanRssi.roundToInt()} dBm avg)")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(Color(0xFF121826), RoundedCornerShape(12.dp))
                        .border(1.dp, Emerald.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (currentReport.rssiSamples.isEmpty()) {
                        Text(
                            text = "No RSSI samples",
                            fontSize = 12.sp,
                            color = Txt.copy(alpha = 0.5f)
                        )
                    } else {
                        currentReport.rssiSamples.forEach { rssi ->
                            val normalized = ((rssi + 100).coerceIn(5, 70)) / 70f
                            val barColor = when {
                                rssi >= -65 -> Emerald
                                rssi >= -80 -> Warn
                                else -> Danger
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height((34f * normalized).dp)
                                    .background(barColor, RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                SectionLabel("PINGS")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    _PingChip("GW", currentReport.gatewayPing, Modifier.weight(1f))
                    _PingChip("DNS", currentReport.dnsPing, Modifier.weight(1f))
                    _PingChip("NET", currentReport.internetPing, Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            FocusableButton(
                text = "BACK",
                accent = Emerald,
                onClick = onBack
            )
            Spacer(modifier = Modifier.width(8.dp))
            FocusableButton(
                text = "FIX →",
                accent = Purple,
                onClick = onGoToFix,
                modifier = Modifier.focusRequester(fixFocusRequester)
            )
        }
    }
}

@Composable
private fun _PingChip(label: String, ping: PingResult?, modifier: Modifier = Modifier) {
    val color = when {
        ping == null -> Txt.copy(alpha = 0.5f)
        ping.lossPct == 0f -> Emerald
        ping.lossPct < 50f -> Warn
        else -> Danger
    }
    Column(
        modifier = modifier
            .background(Color(0xFF121826), RoundedCornerShape(10.dp))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = if (ping == null) {
                "n/a"
            } else {
                "${ping.host}: ${ping.received}/${ping.sent}, ${ping.avgMs.roundToInt()}ms, ${ping.lossPct.roundToInt()}%"
            },
            fontSize = 11.sp,
            color = Txt.copy(alpha = 0.8f)
        )
    }
}
