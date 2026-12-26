package com.zelwifi.doctor.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress

object NetworkPinger {
    suspend fun ping(host: String, count: Int = 4, timeoutMs: Int = 1000): PingResult =
        withContext(Dispatchers.IO) {
            if (count <= 0) {
                return@withContext PingResult(host, 0, 0, 0f, 100f)
            }
            val address = try {
                InetAddress.getByName(host)
            } catch (e: Exception) {
                ZelLogger.error("Pinger", "ping", "DNS resolution failed for $host", e)
                return@withContext PingResult(host, count, 0, 0f, 100f)
            }

            var received = 0
            var totalMs = 0f

            repeat(count) { attempt ->
                try {
                    val startNs = System.nanoTime()
                    val ok = address.isReachable(timeoutMs)
                    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000f
                    if (ok) {
                        received++
                        totalMs += elapsedMs
                    }
                } catch (e: Exception) {
                    ZelLogger.error("Pinger", "ping", "Attempt ${attempt + 1} failed for $host", e)
                }
            }

            val avgMs = if (received > 0) totalMs / received else 0f
            val lossPct = ((count - received).toFloat() / count.toFloat()) * 100f
            ZelLogger.info("Pinger", "ping", "$host rx=$received/$count avg=${avgMs}ms")
            PingResult(
                host = host,
                sent = count,
                received = received,
                avgMs = avgMs,
                lossPct = lossPct
            )
        }
}
