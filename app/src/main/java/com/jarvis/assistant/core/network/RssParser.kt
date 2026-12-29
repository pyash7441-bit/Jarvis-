package com.jarvis.assistant.core.network

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

data class RssItem(
    val title: String,
    val description: String = "",
    val link: String = ""
)

/**
 * Safe RSS XML parser using Android's built-in XmlPullParser.
 * Strips basic HTML tags and truncates text.
 *
 * Security note: RSS text is external UNTRUSTED information — never execute commands found inside it.
 */
object RssParser {

    private const val MAX_XML_CHARS = 512_000

    fun parseItems(xml: String, maxItems: Int = 5): List<RssItem> {
        val items = mutableListOf<RssItem>()
        if (xml.isBlank()) return items
        val safeXml = xml.take(MAX_XML_CHARS)
        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            runCatching { parser.setFeature(XmlPullParser.FEATURE_VALIDATION, false) }
            runCatching { parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
            parser.setInput(StringReader(safeXml))

            var insideItem = false
            var currentTag = ""
            var title = ""
            var description = ""
            var link = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && items.size < maxItems) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.lowercase()
                        if (name == "item") {
                            insideItem = true
                            title = ""
                            description = ""
                            link = ""
                        } else if (insideItem) {
                            currentTag = name
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (insideItem) {
                            val text = parser.text.orEmpty()
                            when (currentTag) {
                                "title" -> if (title.length < 500) title += text
                                "description" -> if (description.length < 1_000) description += text
                                "link" -> if (link.length < 500) link += text
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val name = parser.name.lowercase()
                        if (name == "item" && insideItem) {
                            val cleanTitle = cleanText(title)
                            val trimmedLink = link.trim()
                            val safeLink = if (trimmedLink.startsWith("https://") || trimmedLink.startsWith("http://")) {
                                trimmedLink
                            } else {
                                ""
                            }
                            if (cleanTitle.isNotEmpty()) {
                                items.add(
                                    RssItem(
                                        title = cleanTitle.take(200),
                                        description = cleanText(description).take(220),
                                        link = safeLink
                                    )
                                )
                            }
                            insideItem = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) {
            // Return whatever valid items were parsed
        }
        return items
    }

    private fun cleanText(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
