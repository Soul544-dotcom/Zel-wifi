package com.zelwifi.doctor.data

data class NetInfo(
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val freqMhz: Int,
    val channel: Int,
    val linkSpeedMbps: Int,
    val capabilities: String
) {
    val is5ghz: Boolean get() = freqMhz >= 5000
    val bars: Int
        get() = when {
            rssi >= -55 -> 4
            rssi >= -65 -> 3
            rssi >= -75 -> 2
            rssi >= -85 -> 1
            else -> 0
        }
}

data class PingResult(
    val host: String,
    val sent: Int,
    val received: Int,
    val avgMs: Float,
    val lossPct: Float
)

data class IpInfo(
    val ip: String,
    val gateway: String,
    val dns1: String,
    val dns2: String
) {
    val isLinkLocal: Boolean get() = ip.startsWith("169.254")
}

data class Evidence(
    val title: String,
    val detail: String,
    val severity: String
)

data class DiagnosticReport(
    val verdict: String,
    val confidence: Int,
    val summary: String,
    val evidence: List<Evidence>,
    val suggestions: List<String>,
    val rssiSamples: List<Int>,
    val meanRssi: Float,
    val stdRssi: Float,
    val currentNet: NetInfo?,
    val interferenceNetworks: List<NetInfo>,
    val gatewayPing: PingResult?,
    val dnsPing: PingResult?,
    val internetPing: PingResult?,
    val ipInfo: IpInfo?
)

data class FixAction(
    val id: String,
    val title: String,
    val detail: String,
    val canAuto: Boolean
)

data class FixResult(
    val actionId: String,
    val success: Boolean,
    val message: String,
    val openedSettings: Boolean = false
)
