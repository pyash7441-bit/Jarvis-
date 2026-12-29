package com.jarvis.assistant.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Hardened zero-dependency HTTP GET client using Android's built-in HttpURLConnection.
 * Security fixes:
 * - Enforces HTTPS by default (rejects cleartext/file/content schemes unless explicitly opted in).
 * - Streams responses with a strict 2 MB cap to prevent OutOfMemoryError DoS crashes.
 * - Strict connect/read timeouts and disabled caches.
 */
object HttpClient {

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024 // 2 MB cap

    suspend fun get(
        urlString: String,
        allowHttp: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(urlString.trim())
            val protocol = url.protocol.lowercase()
            require(protocol == "https" || (allowHttp && protocol == "http")) {
                "Blocked non-HTTPS URL scheme: $protocol"
            }

            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", "JarvisAndroidAssistant/1.0")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(Exception("HTTP $code from server"))
            }

            // Guard against huge responses causing OOM
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8_192)
            var total = 0
            connection.inputStream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > MAX_RESPONSE_BYTES) {
                        return@withContext Result.failure(
                            Exception("Response exceeded 2 MB safety limit.")
                        )
                    }
                    out.write(buffer, 0, read)
                }
            }
            Result.success(out.toString(Charsets.UTF_8.name()))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }
}
