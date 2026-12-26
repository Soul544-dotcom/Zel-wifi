package com.zelwifi.doctor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zelwifi.doctor.data.ZelLogger
import com.zelwifi.doctor.ui.Bg
import com.zelwifi.doctor.ui.DiagnosticScreen
import com.zelwifi.doctor.ui.Emerald
import com.zelwifi.doctor.ui.FixScreen
import com.zelwifi.doctor.ui.FocusableButton
import com.zelwifi.doctor.ui.Purple
import com.zelwifi.doctor.ui.ResultsScreen
import com.zelwifi.doctor.ui.Txt
import com.zelwifi.doctor.ui.Warn
import com.zelwifi.doctor.ui.ZelTheme
import com.zelwifi.doctor.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private val _hasPermissions = mutableStateOf(false)
    private val _permissionDenied = mutableStateOf(false)

    private fun _requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.NEARBY_WIFI_DEVICES
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private fun _checkAllGranted(): Boolean {
        return _requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        _hasPermissions.value = _checkAllGranted()

        val permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            val allGranted = results.values.all { it } || _checkAllGranted()
            _hasPermissions.value = allGranted
            _permissionDenied.value = !allGranted
            if (!allGranted) {
                ZelLogger.warn("MainActivity", "onCreate", "Required WiFi/Location permission denied")
            }
        }

        setContent {
            val vm: MainViewModel = viewModel()
            var tab by rememberSaveable { mutableStateOf(0) }
            var allowLimited by rememberSaveable { mutableStateOf(false) }

            val hasPerms by _hasPermissions
            val denied by _permissionDenied

            LaunchedEffect(Unit) {
                if (!_checkAllGranted()) {
                    try {
                        permissionLauncher.launch(_requiredPermissions())
                    } catch (e: Exception) {
                        ZelLogger.error("MainActivity", "LaunchedEffect", "Failed launching permission prompt", e)
                        _permissionDenied.value = true
                    }
                } else {
                    _hasPermissions.value = true
                }
            }

            ZelTheme {
                if (!hasPerms && denied && !allowLimited) {
                    val grantFocusRequester = remember { FocusRequester() }
                    LaunchedEffect(Unit) {
                        try {
                            grantFocusRequester.requestFocus()
                        } catch (e: Exception) {
                            ZelLogger.error("MainActivity", "PermissionUI", "Focus request failed", e)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Bg)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Permission needed",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Warn,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Zel WiFi Doctor needs Location / Nearby WiFi permission so Android allows reading SSID, RSSI signal samples, and nearby WiFi interference channels.",
                            fontSize = 14.sp,
                            color = Txt.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            FocusableButton(
                                text = "GRANT PERMISSIONS",
                                accent = Emerald,
                                onClick = {
                                    try {
                                        permissionLauncher.launch(_requiredPermissions())
                                    } catch (e: Exception) {
                                        ZelLogger.error("MainActivity", "GrantButton", "Permission launch failed", e)
                                    }
                                },
                                modifier = Modifier.focusRequester(grantFocusRequester)
                            )
                            FocusableButton(
                                text = "CONTINUE ANYWAY",
                                accent = Purple,
                                onClick = { allowLimited = true }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Bg)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "① Diagnostic",
                                fontSize = 12.sp,
                                fontWeight = if (tab == 0) FontWeight.Bold else FontWeight.Normal,
                                color = if (tab == 0) Emerald else Txt.copy(alpha = 0.45f)
                            )
                            Text(
                                text = "② Results",
                                fontSize = 12.sp,
                                fontWeight = if (tab == 1) FontWeight.Bold else FontWeight.Normal,
                                color = if (tab == 1) Emerald else Txt.copy(alpha = 0.45f)
                            )
                            Text(
                                text = "③ Fix",
                                fontSize = 12.sp,
                                fontWeight = if (tab == 2) FontWeight.Bold else FontWeight.Normal,
                                color = if (tab == 2) Emerald else Txt.copy(alpha = 0.45f)
                            )
                        }

                        when (tab) {
                            0 -> DiagnosticScreen(vm, onGoToResults = { tab = 1 })
                            1 -> ResultsScreen(vm, onBack = { tab = 0 }, onGoToFix = { tab = 2 })
                            2 -> FixScreen(vm, onBack = { tab = 1 })
                        }
                    }
                }
            }
        }
    }
}
