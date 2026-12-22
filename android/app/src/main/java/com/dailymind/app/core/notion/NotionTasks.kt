package com.dailymind.app.core.notion

/**
 * Tasks imported from Notion carry "From Notion: <page url>" (or just "From Notion") as their
 * description; the server writes it on import. That marker is how the app tells them apart.
 */
object NotionTasks {
    const val SOURCE_NAME = "Notion"
    private const val MARKER = "From Notion"

    fun isFromNotion(description: String?): Boolean =
        description?.trimStart()?.startsWith(MARKER) == true

    /** The Notion page link, when the description holds a valid one. */
    fun pageUrl(description: String?): String? {
        if (!isFromNotion(description)) return null
        return description!!.substringAfter(MARKER).trim().removePrefix(":").trim()
            .substringBefore('\n').trim()
            .takeIf { it.startsWith("https://") }
    }
}
