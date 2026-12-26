package com.zelwifi.doctor.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.InetAddress

class FixEngine(private val context: Context, private val scanner: WifiScanner) {
    private val wm: WifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    fun suggestFixes(report: DiagnosticReport): List<FixAction> {
        val actions = mutableListOf<FixAction>()
        when (report.verdict) {
            "HARDWARE_LIKELY" -> {
                actions.add(
                    FixAction(
                        id = "buy_dongle",
                        title = "Buy USB dongle (manual)",
                        detail = "Use a supported USB WiFi dongle (RTL8811AU/8812BU) or plug in Ethernet.",
                        canAuto = false
                    )
                )
                actions.add(
                    FixAction(
                        id = "open_settings",
                        title = "Open WiFi settings",
                        detail = "Open system WiFi settings.",
                        canAuto = false
                    )
                )
            }

            "SOFTWARE_LIKELY" -> {
                val isDhcp = report.ipInfo?.isLinkLocal == true
                val isDns = report.gatewayPing != null &&
                    report.gatewayPing.received > 0 &&
                    report.dnsPing != null &&
                    report.dnsPing.lossPct >= 50f
                val isCongestion = report.interferenceNetworks.size >= 3

                when {
                    isDhcp -> {
                        actions.add(
                            FixAction(
                                id = "toggle_wifi",
                                title = "Toggle WiFi off/on",
                                detail = "Reset the WiFi interface to renew DHCP lease.",
                                canAuto = true
                            )
                        )
                        actions.add(
                            FixAction(
                                id = "forget_reconnect",
                                title = "Forget & reconnect",
                                detail = "Remove saved WiFi profile and open settings to reconnect.",
                                canAuto = true
                            )
                        )
                        actions.add(
                            FixAction(
                                id = "open_settings",
                                title = "Open WiFi settings",
                                detail = "Open system WiFi settings.",
                                canAuto = false
                            )
                        )
                    }

                    isDns -> {
                        actions.add(
                            FixAction(
                                id = "set_dns",
                                title = "Set static DNS 1.1.1.1",
                                detail = "Attempt to configure Cloudflare 1.1.1.1 / Google 8.8.8.8 DNS.",
                                canAuto = true
                            )
                        )
                        actions.add(
                            FixAction(
                                id = "open_settings",
                                title = "Open WiFi settings",
                                detail = "Open system WiFi settings to configure static IP/DNS.",
                                canAuto = false
                            )
                        )
                    }

                    isCongestion -> {
                        actions.add(
                            FixAction(
                                id = "switch_24ghz",
                                title = "Switch to 2.4GHz twin network",
                                detail = "Look for a 2.4GHz SSID with the same prefix.",
                                canAuto = true
                            )
                        )
                        actions.add(
                            FixAction(
                                id = "open_settings",
                                title = "Open WiFi settings (change AP side)",
                                detail = "Open system WiFi settings or adjust router channel.",
                                canAuto = false
                            )
                        )
                    }

                    else -> {
                        actions.add(
                            FixAction(
                                id = "toggle_wifi",
                                title = "Toggle WiFi off/on",
                                detail = "Reset the WiFi interface and re-associate.",
                                canAuto = true
                            )
                        )
                        actions.add(
                            FixAction(
                                id = "switch_24ghz",
                                title = "Try 2.4GHz if on 5GHz",
                                detail = "Check nearby 2.4GHz networks for stronger range.",
                                canAuto = true
                            )
                        )
                        actions.add(
                            FixAction(
                                id = "open_settings",
                                title = "Open WiFi settings",
                                detail = "Open system WiFi settings.",
                                canAuto = false
                            )
                        )
                    }
                }
            }

            "SIGNAL_WEAK" -> {
                actions.add(
                    FixAction(
                        id = "switch_24ghz",
                        title = "Try 2.4GHz if on 5GHz",
                        detail = "2.4GHz travels farther through walls than 5GHz.",
                        canAuto = true
                    )
                )
                actions.add(
                    FixAction(
                        id = "open_settings",
                        title = "Open WiFi settings",
                        detail = "Open system WiFi settings.",
                        canAuto = false
                    )
                )
            }

            "OK" -> {
                actions.add(
                    FixAction(
                        id = "no_fix",
                        title = "No fix needed",
                        detail = "WiFi connection looks healthy.",
                        canAuto = false
                    )
                )
                actions.add(
                    FixAction(
                        id = "open_settings",
                        title = "Open WiFi settings",
                        detail = "Open system WiFi settings.",
                        canAuto = false
                    )
                )
            }

            else -> {
                actions.add(
                    FixAction(
                        id = "rerun_info",
                        title = "Run diagnostic again",
                        detail = "Go back and run diagnostic on a live WiFi connection.",
                        canAuto = false
                    )
                )
                actions.add(
                    FixAction(
                        id = "open_settings",
                        title = "Open WiFi settings",
                        detail = "Open system WiFi settings.",
                        canAuto = false
                    )
                )
            }
        }
        return actions
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    suspend fun execute(action: FixAction): FixResult = withContext(Dispatchers.IO) {
        when (action.id) {
            "toggle_wifi" -> {
                try {
                    val offOk = scanner.setWifiEnabled(false)
                    delay(1500)
                    val onOk = scanner.setWifiEnabled(true)
                    delay(2000)
                    val enabled = scanner.isWifiEnabled()
                    if (offOk && onOk && enabled) {
                        FixResult(action.id, true, "WiFi toggled")
                    } else {
                        openWifiSettings()
                        FixResult(
                            action.id,
                            false,
                            "Failed to toggle WiFi automatically — opened WiFi settings",
                            openedSettings = true
                        )
                    }
                } catch (e: Exception) {
                    ZelLogger.error("FixEngine", "execute", "toggle_wifi failed", e)
                    FixResult(action.id, false, "Failed to toggle WiFi: ${e.message}")
                }
            }

            "set_dns" -> {
                try {
                    val info = wm.connectionInfo
                    val config = wm.configuredNetworks?.firstOrNull { it.SSID == info?.ssid }
                    if (config != null) {
                        // Reflection attempt on legacy/hidden IpConfiguration; blocked on API 29+ non-system apps.
                        val dnsList = listOf(
                            InetAddress.getByName("1.1.1.1"),
                            InetAddress.getByName("8.8.8.8")
                        )
                        val getIpConfig = config.javaClass.getMethod("getIpConfiguration")
                        val ipConfig = getIpConfig.invoke(config)
                        val staticIpField = ipConfig?.javaClass?.getMethod("getStaticIpConfiguration")?.invoke(ipConfig)
                        if (staticIpField != null) {
                            val dnsField = staticIpField.javaClass.getField("dnsServers")
                            @Suppress("UNCHECKED_CAST")
                            val servers = dnsField.get(staticIpField) as? MutableList<InetAddress>
                            servers?.clear()
                            servers?.addAll(dnsList)
                        }
                        val netId = wm.updateNetwork(config)
                        if (netId != -1) {
                            wm.saveConfiguration()
                            wm.reconnect()
                            return@withContext FixResult(
                                action.id,
                                true,
                                "DNS set to 1.1.1.1 / 8.8.8.8 (may need WiFi re-toggle to apply)"
                            )
                        }
                    }
                    openAdvancedWifiSettings()
                    FixResult(
                        action.id,
                        false,
                        "Android blocked DNS change — open WiFi settings and set static DNS manually",
                        openedSettings = true
                    )
                } catch (e: Exception) {
                    ZelLogger.error("FixEngine", "execute", "set_dns failed", e)
                    openAdvancedWifiSettings()
                    FixResult(
                        action.id,
                        false,
                        "Android blocked DNS change — open WiFi settings and set static DNS manually",
                        openedSettings = true
                    )
                }
            }

            "forget_reconnect" -> {
                try {
                    val info = wm.connectionInfo
                    val config = wm.configuredNetworks?.firstOrNull { it.SSID == info?.ssid }
                    if (config != null) {
                        val removed = wm.removeNetwork(config.networkId)
                        if (removed) {
                            wm.saveConfiguration()
                        }
                    }
                    openWifiSettings()
                    FixResult(
                        action.id,
                        false,
                        "Password required — open WiFi settings to re-add",
                        openedSettings = true
                    )
                } catch (e: Exception) {
                    ZelLogger.error("FixEngine", "execute", "forget_reconnect failed", e)
                    openWifiSettings()
                    FixResult(
                        action.id,
                        false,
                        "Android blocked network removal — open WiFi settings to reconnect",
                        openedSettings = true
                    )
                }
            }

            "switch_24ghz" -> {
                try {
                    val current = scanner.currentNetwork()
                    val scans = scanner.scanNetworks()
                    val basePrefix = (current?.ssid ?: "")
                        .replace("_5G", "", ignoreCase = true)
                        .replace("-5G", "", ignoreCase = true)
                        .replace("5G", "", ignoreCase = true)
                        .trim()
                    val found = scans.firstOrNull { net ->
                        !net.is5ghz &&
                            net.ssid != current?.ssid &&
                            basePrefix.isNotEmpty() &&
                            net.ssid.contains(basePrefix, ignoreCase = true)
                    } ?: scans.firstOrNull { !it.is5ghz && it.ssid != current?.ssid }

                    openWifiSettings()
                    if (found != null) {
                        FixResult(
                            action.id,
                            true,
                            "Found ${found.ssid} — opened WiFi settings to connect",
                            openedSettings = true
                        )
                    } else {
                        FixResult(
                            action.id,
                            true,
                            "Opened WiFi settings",
                            openedSettings = true
                        )
                    }
                } catch (e: Exception) {
                    ZelLogger.error("FixEngine", "execute", "switch_24ghz failed", e)
                    openWifiSettings()
                    FixResult(
                        action.id,
                        false,
                        "Failed to scan 2.4GHz networks — opened WiFi settings",
                        openedSettings = true
                    )
                }
            }

            "open_settings" -> {
                openWifiSettings()
                FixResult(action.id, true, "Opened WiFi settings", openedSettings = true)
            }

            "no_fix" -> FixResult(action.id, true, "No fix needed")

            "buy_dongle", "rerun_info" -> FixResult(action.id, false, action.detail)

            else -> FixResult(action.id, false, "Unknown action")
        }
    }

    fun openWifiSettings() {
        try {
            val intent = Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            ZelLogger.error("FixEngine", "openWifiSettings", e.message ?: "Failed to open WiFi settings", e)
        }
    }

    fun openAdvancedWifiSettings() {
        try {
            val intent = Intent(Settings.ACTION_WIFI_IP_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            ZelLogger.error("FixEngine", "openAdvancedWifiSettings", e.message ?: "Failed to open advanced WiFi settings", e)
            openWifiSettings()
        }
    }
}
