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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import com.zelwifi.doctor.data.ZelLogger
import com.zelwifi.doctor.viewmodel.MainViewModel

@Composable
fun FixScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val fixes by viewModel.fixes.collectAsState()
    val fixRunning by viewModel.fixRunning.collectAsState()
    val fixResults by viewModel.fixResults.collectAsState()
    val report by viewModel.report.collectAsState()

    val firstFixFocusRequester = remember { FocusRequester() }
    val backFocusRequester = remember { FocusRequester() }

    val currentReport = report
    LaunchedEffect(currentReport, fixes) {
        try {
            if (currentReport != null && fixes.isNotEmpty()) {
                firstFixFocusRequester.requestFocus()
            } else {
                backFocusRequester.requestFocus()
            }
        } catch (e: Exception) {
            ZelLogger.error("FixScreen", "LaunchedEffect", "Focus request failed", e)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(24.dp)
    ) {
        if (currentReport == null) {
            Text(
                text = "Run diagnostic first",
                style = MaterialTheme.typography.headlineSmall,
                color = Warn
            )
            Spacer(modifier = Modifier.height(16.dp))
            FocusableButton(
                text = "BACK",
                accent = Emerald,
                onClick = onBack,
                modifier = Modifier.focusRequester(backFocusRequester)
            )
            return@Column
        }

        Text(
            text = "FIXES for ${currentReport.verdict.replace("_", " ")}",
            style = MaterialTheme.typography.headlineMedium,
            color = Emerald,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(fixes) { index, action ->
                val cardModifier = if (index == 0) {
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(firstFixFocusRequester)
                } else {
                    Modifier.fillMaxWidth()
                }

                FocusableCard(
                    onClick = { viewModel.runFix(action) },
                    modifier = cardModifier,
                    accent = if (action.canAuto) Emerald else Warn
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = action.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Txt
                        )
                        if (!action.canAuto) {
                            Box(
                                modifier = Modifier
                                    .background(Gold.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                                    .border(1.dp, Gold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "MANUAL",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Gold
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = action.detail,
                        fontSize = 12.sp,
                        color = Txt.copy(alpha = 0.7f)
                    )
                    if (fixRunning == action.id) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Emerald,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Running…",
                                fontSize = 12.sp,
                                color = Emerald
                            )
                        }
                    }
                }
            }
        }

        if (fixResults.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            SectionLabel("FIX RESULTS")
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF121826), RoundedCornerShape(12.dp))
                    .border(1.dp, Emerald.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                fixResults.forEach { result ->
                    Text(
                        text = if (result.success) {
                            "✅ ${result.actionId}: ${result.message}"
                        } else {
                            "❌ ${result.actionId}: ${result.message}"
                        },
                        fontSize = 12.sp,
                        color = if (result.success) Emerald else Danger
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        FocusableButton(
            text = "BACK TO RESULTS",
            accent = Purple,
            onClick = onBack,
            modifier = if (fixes.isEmpty()) Modifier.focusRequester(backFocusRequester) else Modifier
        )
    }
}
