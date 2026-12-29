package com.jarvis.assistant.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

/**
 * Hardened local HTTP POST helper for:
 * - Smart Home webhooks (Home Assistant, ESP32/local hub, Node-RED — zero paid cloud!)
 * - Laptop LAN sync (pair with a tiny local Python/Node HTTP endpoint on your Wi-Fi)
 *
 * Security fix:
 * - Requires HTTPS for public internet hosts.
 * - Allows HTTP ONLY for private LAN addresses (`192.168.*`, `10.*`, `172.16-31.*`, `localhost`, `.local`).
 */
object LocalWebhookHelper {

    suspend fun postJson(urlString: String, jsonBody: String): Result<Int> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        runCatching {
            val clean = urlString.trim()
            val url = URL(clean)
            val protocol = url.protocol.lowercase()
            require(protocol == "https" || protocol == "http") {
                "URL must start with https:// or http://"
            }
            val host = url.host.lowercase()
            require(host.isNotBlank()) { "URL host is missing." }

            if (protocol == "http") {
                val isLocalName = host == "localhost" || host.endsWith(".local")
                val isPrivateIp = isLocalName || runCatching {
                    val addr = InetAddress.getByName(host)
                    addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress
                }.getOrDefault(false)
                require(isPrivateIp) {
                    "Use HTTPS for public internet URLs. HTTP is allowed only for local LAN devices."
                }
            }

            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6_000
                readTimeout = 6_000
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn = connection
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
            }
            val code = connection.responseCode
            if (code !in 200..299) error("Endpoint returned HTTP $code")
            code
        }.also {
            conn?.disconnect()
        }
    }
}
