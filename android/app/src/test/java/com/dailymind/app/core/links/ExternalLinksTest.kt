package com.dailymind.app.core.links

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalLinksTest {
    @Test
    fun gmailLinksGoToTheGmailApp() {
        assertEquals(ExternalLinks.GMAIL_PACKAGE, ExternalLinks.appFor("https://mail.google.com/mail/?authuser=0#all/18c2f"))
    }

    @Test
    fun notionLinksGoToTheNotionApp() {
        assertEquals(ExternalLinks.NOTION_PACKAGE, ExternalLinks.appFor("https://www.notion.so/Plan-trip-1a2b3c"))
        assertEquals(ExternalLinks.NOTION_PACKAGE, ExternalLinks.appFor("https://notion.so/1a2b3c"))
        assertEquals(ExternalLinks.NOTION_PACKAGE, ExternalLinks.appFor("https://team.notion.site/Page-1a2b"))
    }

    @Test
    fun otherLinksUseTheBrowser() {
        assertNull(ExternalLinks.appFor("https://example.com/notion.so"))
        assertNull(ExternalLinks.appFor("https://notnotion.so/x"))
        assertNull(ExternalLinks.appFor("not a url"))
    }
}
