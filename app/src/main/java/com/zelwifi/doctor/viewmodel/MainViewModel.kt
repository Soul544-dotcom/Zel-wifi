package com.zelwifi.doctor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zelwifi.doctor.data.DiagnosisEngine
import com.zelwifi.doctor.data.DiagnosticReport
import com.zelwifi.doctor.data.FixAction
import com.zelwifi.doctor.data.FixEngine
import com.zelwifi.doctor.data.FixResult
import com.zelwifi.doctor.data.NetworkPinger
import com.zelwifi.doctor.data.WifiScanner
import com.zelwifi.doctor.data.ZelLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val scanner = WifiScanner(app)
    private val fixer = FixEngine(app, scanner)

    val isScanning = MutableStateFlow(false)
    val report = MutableStateFlow<DiagnosticReport?>(null)
    val fixes = MutableStateFlow<List<FixAction>>(emptyList())
    val fixRunning = MutableStateFlow<String?>(null)
    val fixResults = MutableStateFlow<List<FixResult>>(emptyList())
    val logs = MutableStateFlow<List<String>>(emptyList())

    private fun _log(msg: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val updated = listOf("[$ts] $msg") + logs.value
        logs.value = if (updated.size > 200) updated.take(200) else updated
    }

    fun runDiagnostic() {
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            _log("Starting diagnostic…")
            try {
                _log("Sampling RSSI (20x)…")
                val samples = scanner.sampleRssi(20, 400L)
                val current = scanner.currentNetwork()
                _log("Current SSID: ${current?.ssid ?: "none"}")
                val scans = scanner.scanNetworks()
                _log("Nearby APs found: ${scans.size}")
                val ip = scanner.ipInfo()
                _log("IP: ${ip?.ip ?: "none"} GW: ${ip?.gateway ?: "none"}")

                val gw = ip?.gateway?.takeIf { it.isNotBlank() }?.let {
                    _log("Pinging gateway $it…")
                    NetworkPinger.ping(it, 4, 1000)
                }
                _log("Pinging DNS 8.8.8.8…")
                val dns = NetworkPinger.ping("8.8.8.8", 4, 1000)
                _log("Pinging internet google.com…")
                val net = NetworkPinger.ping("google.com", 4, 1000)

                val rep = DiagnosisEngine.diagnose(samples, current, scans, gw, dns, net, ip)
                report.value = rep
                fixes.value = fixer.suggestFixes(rep)
                _log("Verdict: ${rep.verdict} (${rep.confidence}%)")
            } catch (e: Exception) {
                ZelLogger.error("VM", "runDiagnostic", e.message ?: "Diagnostic failed", e)
                _log("Diagnostic failed: ${e.message}")
            } finally {
                isScanning.value = false
            }
        }
    }

    fun runFix(action: FixAction) {
        if (fixRunning.value != null) return
        viewModelScope.launch {
            fixRunning.value = action.id
            _log("Running fix: ${action.title}")
            try {
                val res = fixer.execute(action)
                fixResults.value = fixResults.value + res
                _log(if (res.success) "Fix OK: ${res.message}" else "Fix failed: ${res.message}")
            } catch (e: Exception) {
                ZelLogger.error("VM", "runFix", e.message ?: "Fix execution failed", e)
                val errRes = FixResult(action.id, false, e.message ?: "Fix error")
                fixResults.value = fixResults.value + errRes
                _log("Fix error: ${e.message}")
            } finally {
                fixRunning.value = null
            }
        }
    }

    fun clearResults() {
        report.value = null
        fixes.value = emptyList()
        fixResults.value = emptyList()
        logs.value = emptyList()
    }
}
