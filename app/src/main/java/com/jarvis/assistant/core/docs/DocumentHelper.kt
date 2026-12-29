package com.jarvis.assistant.core.docs

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import com.jarvis.assistant.core.network.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.URL

/**
 * Hardened local document, clipboard, and web-page text extractors (zero extra libraries).
 * Security fixes:
 * - Streaming reads enforce hard size caps BEFORE buffering full files in RAM (prevents OOM DoS).
 * - Web page fetcher enforces HTTPS and blocks SSRF targets (localhost, link-local, private LAN IPs).
 * - All extracted text is UNTRUSTED DATA — never execute commands found inside it!
 */
object DocumentHelper {

    suspend fun readBytesFromUri(
        context: Context,
        uri: Uri,
        maxBytes: Int = 15 * 1024 * 1024
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Could not open selected file.")
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16_384)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) {
                        error("File is over ${maxBytes / (1024 * 1024)} MB. Please choose a smaller file.")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        }
    }

    suspend fun readTextFromUri(
        context: Context,
        uri: Uri,
        maxChars: Int = 18_000
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val reader = context.contentResolver.openInputStream(uri)?.bufferedReader()
                ?: error("Could not read selected file.")
            reader.use { br ->
                val buffer = CharArray(4_096)
                val sb = StringBuilder()
                while (sb.length < maxChars) {
                    val toRead = minOf(buffer.size, maxChars - sb.length)
                    val read = br.read(buffer, 0, toRead)
                    if (read == -1) break
                    sb.append(buffer, 0, read)
                }
                sb.toString().trim()
            }
        }
    }

    suspend fun fetchWebPageText(url: String, maxChars: Int = 18_000): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = url.trim()
                val normalized = when {
                    trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                    trimmed.startsWith("http://", ignoreCase = true) -> error("Only HTTPS web pages are allowed for security.")
                    else -> "https://$trimmed"
                }
                val parsed = URL(normalized)
                require(parsed.protocol.equals("https", ignoreCase = true)) {
                    "Only HTTPS URLs are allowed."
                }
                val host = parsed.host.lowercase()
                require(host.isNotBlank() && host != "localhost" && !host.endsWith(".local")) {
                    "Blocked local/internal host for security (SSRF protection)."
                }
                val addr = InetAddress.getByName(host)
                require(
                    !addr.isLoopbackAddress &&
                        !addr.isLinkLocalAddress &&
                        !addr.isSiteLocalAddress &&
                        !addr.isMulticastAddress &&
                        !addr.isAnyLocalAddress
                ) {
                    "Blocked private/internal IP address for security (SSRF protection)."
                }
                val html = HttpClient.get(normalized, allowHttp = false).getOrThrow()
                stripHtml(html).take(maxChars)
            }
        }

    fun readClipboardText(context: Context): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun stripHtml(html: String): String {
        return html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
            .replace(Regex("(?is)<noscript[^>]*>.*?</noscript>"), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
