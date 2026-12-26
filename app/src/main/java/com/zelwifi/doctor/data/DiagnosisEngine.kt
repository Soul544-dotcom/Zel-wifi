package com.zelwifi.doctor.data

import kotlin.math.sqrt

object DiagnosisEngine {
    fun diagnose(
        rssiSamples: List<Int>,
        currentNet: NetInfo?,
        scanResults: List<NetInfo>,
        gatewayPing: PingResult?,
        dnsPing: PingResult?,
        internetPing: PingResult?,
        ipInfo: IpInfo?
    ): DiagnosticReport {
        val mean = if (rssiSamples.isEmpty()) 0f else rssiSamples.average().toFloat()
        val std = if (rssiSamples.size <= 1) {
            0f
        } else {
            val variance = rssiSamples.map { sample ->
                val diff = sample - mean
                (diff * diff).toDouble()
            }.average()
            sqrt(variance).toFloat()
        }
        val min = rssiSamples.minOrNull() ?: 0
        val max = rssiSamples.maxOrNull() ?: 0

        val interferenceNetworks = if (currentNet == null) {
            emptyList()
        } else {
            scanResults.filter { it.channel == currentNet.channel && it.ssid != currentNet.ssid }
        }

        val evidence = mutableListOf<Evidence>()
        val verdict: String
        val confidence: Int
        val summary: String
        val suggestions: List<String>

        when {
            rssiSamples.size >= 5 && mean < -80f && max < -70 -> {
                verdict = "HARDWARE_LIKELY"
                confidence = 90
                summary = "Signal not reaching the radio even at close range — antenna/module fault likely."
                evidence.add(Evidence("RSSI mean", "$mean dBm", "ERROR"))
                evidence.add(Evidence("RSSI max", "$max dBm", "ERROR"))
                suggestions = listOf(
                    "Plug a USB WiFi dongle (RTL8811AU/8812BU recommended).",
                    "Or use Ethernet if the TV has a port.",
                    "If confident, open TV and reseat antenna coax."
                )
            }

            rssiSamples.size >= 5 && std > 15f -> {
                verdict = "HARDWARE_LIKELY"
                confidence = 80
                summary = "RSSI unstable (large variance) — intermittent antenna or failing radio."
                evidence.add(Evidence("RSSI std dev", "$std dB", "ERROR"))
                evidence.add(Evidence("RSSI range", "$min to $max", "WARN"))
                suggestions = listOf(
                    "Likely hardware. USB WiFi dongle is the fastest fix.",
                    "Try a different band (2.4GHz if currently 5GHz)."
                )
            }

            currentNet != null && currentNet.linkSpeedMbps in 1..12 && mean > -65f -> {
                verdict = "HARDWARE_LIKELY"
                confidence = 75
                summary = "Strong signal but very low link speed — radio/firmware issue."
                evidence.add(Evidence("Link speed", "${currentNet.linkSpeedMbps} Mbps", "ERROR"))
                evidence.add(Evidence("RSSI mean", "$mean dBm", "INFO"))
                suggestions = listOf(
                    "Try a USB WiFi dongle.",
                    "Update TV firmware if available."
                )
            }

            ipInfo != null && ipInfo.isLinkLocal -> {
                verdict = "SOFTWARE_LIKELY"
                confidence = 85
                summary = "DHCP failed — TV got a 169.254.x.x link-local IP."
                evidence.add(Evidence("IP", ipInfo.ip, "ERROR"))
                suggestions = listOf(
                    "Reboot router and TV.",
                    "Try 'Forget network' then reconnect.",
                    "Check DHCP pool on router."
                )
            }

            gatewayPing != null && gatewayPing.lossPct >= 50f -> {
                verdict = "SOFTWARE_LIKELY"
                confidence = 70
                summary = "Gateway unreachable — link/association issue."
                evidence.add(
                    Evidence(
                        "Gateway ping",
                        "${gatewayPing.received}/${gatewayPing.sent}, ${gatewayPing.lossPct}% loss",
                        "ERROR"
                    )
                )
                suggestions = listOf(
                    "Reconnect to WiFi.",
                    "Move closer to router.",
                    "Check router channel (1/6/11 for 2.4GHz)."
                )
            }

            gatewayPing != null && gatewayPing.received > 0 && dnsPing != null && dnsPing.lossPct >= 50f -> {
                verdict = "SOFTWARE_LIKELY"
                confidence = 85
                summary = "DNS resolution failing — gateway works but 8.8.8.8 unreachable."
                evidence.add(Evidence("DNS ping", "${dnsPing.received}/${dnsPing.sent}", "ERROR"))
                suggestions = listOf(
                    "Set static DNS 1.1.1.1 in TV WiFi settings.",
                    "Or use Fix button to attempt DNS change."
                )
            }

            interferenceNetworks.size >= 3 -> {
                verdict = "SOFTWARE_LIKELY"
                confidence = 65
                summary = "Channel ${currentNet?.channel} is congested (${interferenceNetworks.size} other networks)."
                evidence.add(
                    Evidence(
                        "Channel",
                        "${currentNet?.channel} (${interferenceNetworks.size} co-channel APs)",
                        "WARN"
                    )
                )
                suggestions = listOf(
                    "Change router to a less crowded channel.",
                    "Prefer 2.4GHz channels 1, 6, or 11.",
                    "Or move TV closer to router."
                )
            }

            currentNet != null && currentNet.is5ghz && mean < -75f -> {
                verdict = "SOFTWARE_LIKELY"
                confidence = 60
                summary = "Weak 5GHz signal — 5GHz chain may be degraded."
                evidence.add(Evidence("Band", "5GHz, RSSI $mean dBm", "WARN"))
                suggestions = listOf(
                    "Force 2.4GHz on the TV band.",
                    "Or split SSID into 2.4G / 5G and connect TV to 2.4G."
                )
            }

            rssiSamples.size >= 5 && mean >= -65f -> {
                verdict = "OK"
                confidence = 90
                summary = "WiFi health looks good."
                suggestions = listOf("No action needed.")
            }

            rssiSamples.size >= 5 && mean in -80f..-65f -> {
                verdict = "SIGNAL_WEAK"
                confidence = 70
                summary = "Signal weak but not hardware-dead — likely distance/walls."
                suggestions = listOf(
                    "Move router closer or add mesh node.",
                    "Prefer 2.4GHz for range."
                )
            }

            else -> {
                verdict = "INCONCLUSIVE"
                confidence = 30
                summary = "Not enough data collected. Try again on a live WiFi connection."
                suggestions = listOf("Ensure WiFi is enabled and connected, then run diagnostic again.")
            }
        }

        if (currentNet != null) {
            evidence.add(Evidence("SSID", currentNet.ssid, "INFO"))
            evidence.add(Evidence("Band", if (currentNet.is5ghz) "5GHz" else "2.4GHz", "INFO"))
            evidence.add(Evidence("Link speed", "${currentNet.linkSpeedMbps} Mbps", "INFO"))
        }

        return DiagnosticReport(
            verdict = verdict,
            confidence = confidence,
            summary = summary,
            evidence = evidence,
            suggestions = suggestions,
            rssiSamples = rssiSamples,
            meanRssi = mean,
            stdRssi = std,
            currentNet = currentNet,
            interferenceNetworks = interferenceNetworks,
            gatewayPing = gatewayPing,
            dnsPing = dnsPing,
            internetPing = internetPing,
            ipInfo = ipInfo
        )
    }
}
