package com.zelwifi.doctor.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.Inet4Address

class WifiScanner(private val context: Context) {
    private val wm: WifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    suspend fun currentNetwork(): NetInfo? = withContext(Dispatchers.IO) {
        try {
            val info = wm.connectionInfo ?: return@withContext null
            val rawSsid = info.ssid ?: return@withContext null
            val cleanSsid = rawSsid.removeSurrounding("\"")
            if (cleanSsid.isBlank() || cleanSsid == "<unknown ssid>") {
                return@withContext null
            }
            val freq = info.frequency
            NetInfo(
                ssid = cleanSsid,
                bssid = info.bssid ?: "",
                rssi = info.rssi,
                freqMhz = freq,
                channel = _freqToChannel(freq),
                linkSpeedMbps = info.linkSpeed,
                capabilities = ""
            )
        } catch (e: Exception) {
            ZelLogger.error("WifiScanner", "currentNetwork", e.message ?: "Failed to read current network", e)
            null
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    suspend fun scanNetworks(): List<NetInfo> = withContext(Dispatchers.IO) {
        try {
            try {
                wm.startScan()
            } catch (e: Exception) {
                ZelLogger.error("WifiScanner", "scanNetworks", "startScan blocked or failed", e)
            }
            val results = wm.scanResults ?: emptyList()
            results.mapNotNull { result ->
                val ssid = (result.SSID ?: "").removeSurrounding("\"")
                if (ssid.isBlank()) {
                    null
                } else {
                    val freq = result.frequency
                    NetInfo(
                        ssid = ssid,
                        bssid = result.BSSID ?: "",
                        rssi = result.level,
                        freqMhz = freq,
                        channel = _freqToChannel(freq),
                        linkSpeedMbps = 0,
                        capabilities = result.capabilities ?: ""
                    )
                }
            }.sortedByDescending { it.rssi }
        } catch (e: Exception) {
            ZelLogger.error("WifiScanner", "scanNetworks", e.message ?: "Failed to scan networks", e)
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    suspend fun sampleRssi(samples: Int = 20, intervalMs: Long = 400L): List<Int> = withContext(Dispatchers.IO) {
        if (!isWifiEnabled()) {
            return@withContext emptyList()
        }
        val list = mutableListOf<Int>()
        try {
            repeat(samples) {
                try {
                    val rssi = wm.connectionInfo?.rssi
                    if (rssi != null) {
                        list.add(rssi)
                    }
                } catch (e: Exception) {
                    ZelLogger.error("WifiScanner", "sampleRssi", "Failed reading RSSI sample", e)
                }
                delay(intervalMs)
            }
        } catch (e: Exception) {
            ZelLogger.error("WifiScanner", "sampleRssi", e.message ?: "RSSI sampling interrupted", e)
        }
        list
    }

    @SuppressLint("MissingPermission")
    suspend fun ipInfo(): IpInfo? = withContext(Dispatchers.IO) {
        try {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val active = cm.activeNetwork ?: return@withContext null
            val lp = cm.getLinkProperties(active) ?: return@withContext null
            val primaryAddr = lp.linkAddresses.firstOrNull { it.address is Inet4Address }
                ?: lp.linkAddresses.firstOrNull()
            val ip = primaryAddr?.address?.hostAddress ?: ""
            val gateway = lp.routes.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress ?: ""
            val dns1 = lp.dnsServers.firstOrNull()?.hostAddress ?: ""
            val dns2 = lp.dnsServers.getOrNull(1)?.hostAddress ?: ""
            IpInfo(ip = ip, gateway = gateway, dns1 = dns1, dns2 = dns2)
        } catch (e: Exception) {
            ZelLogger.error("WifiScanner", "ipInfo", e.message ?: "Failed to read IP info", e)
            null
        }
    }

    fun isWifiEnabled(): Boolean {
        return try {
            wm.isWifiEnabled
        } catch (e: Exception) {
            ZelLogger.error("WifiScanner", "isWifiEnabled", e.message ?: "Failed to check WiFi state", e)
            false
        }
    }

    @Suppress("DEPRECATION")
    suspend fun setWifiEnabled(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        try {
            wm.isWifiEnabled = enabled
            delay(1500)
            wm.isWifiEnabled == enabled
        } catch (e: Exception) {
            ZelLogger.error("WifiScanner", "setWifiEnabled", e.message ?: "Failed to set WiFi state", e)
            false
        }
    }

    private fun _freqToChannel(freq: Int): Int {
        return when {
            freq in 2412..2484 -> (freq - 2407) / 5
            freq in 5180..5825 -> (freq - 5000) / 5
            else -> 0
        }
    }
}
