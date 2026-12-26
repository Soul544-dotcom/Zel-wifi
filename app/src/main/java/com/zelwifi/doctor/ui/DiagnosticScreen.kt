package com.zelwifi.doctor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zelwifi.doctor.data.ZelLogger
import com.zelwifi.doctor.viewmodel.MainViewModel

@Composable
fun DiagnosticScreen(viewModel: MainViewModel, onGoToResults: () -> Unit) {
    val isScanning by viewModel.isScanning.collectAsState()
    val report by viewModel.report.collectAsState()
    val logs by viewModel.logs.collectAsState()

    val startFocusRequester = remember { FocusRequester() }
    var triggeredScan by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            startFocusRequester.requestFocus()
        } catch (e: Exception) {
            ZelLogger.error("DiagnosticScreen", "LaunchedEffect", "Failed initial focus request", e)
        }
    }

    LaunchedEffect(isScanning, report) {
        if (isScanning) {
            triggeredScan = true
        } else if (triggeredScan && report != null) {
            triggeredScan = false
            onGoToResults()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(24.dp)
    ) {
        Text(
            text = "Zel WiFi Doctor",
            style = MaterialTheme.typography.headlineMedium,
            color = Emerald
        )
        Text(
            text = "Diagnostic + Fix",
            fontSize = 12.sp,
            color = Txt.copy(alpha = 0.7f)
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "This will sample WiFi signal 20 times over ~8 seconds, scan nearby networks, and ping gateway / DNS / internet.",
            fontSize = 14.sp,
            color = Txt.copy(alpha = 0.9f)
        )
        Spacer(modifier = Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FocusableButton(
                text = "START DIAGNOSTIC",
                accent = Emerald,
                enabled = !isScanning,
                onClick = { viewModel.runDiagnostic() },
                modifier = Modifier.focusRequester(startFocusRequester)
            )

            if (report != null && !isScanning) {
                FocusableButton(
                    text = "VIEW RESULTS →",
                    accent = Purple,
                    enabled = true,
                    onClick = onGoToResults
                )
            }
        }

        if (isScanning) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = Emerald,
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Sampling signal… (8s)",
                    fontSize = 14.sp,
                    color = Emerald
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        SectionLabel("LIVE LOG")
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFF121826), RoundedCornerShape(16.dp))
                .border(1.dp, Emerald.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val preview = logs.take(8)
            if (preview.isEmpty()) {
                Text(
                    text = "Ready. Press START DIAGNOSTIC with D-pad or tap.",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Txt.copy(alpha = 0.55f)
                )
            } else {
                preview.forEach { line ->
                    Text(
                        text = line,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = Txt.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
