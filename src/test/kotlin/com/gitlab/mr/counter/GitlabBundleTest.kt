package com.gitlab.mr.counter

import java.util.Locale
import java.util.ResourceBundle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GitlabBundleTest {

    @Test
    fun testDefaultEnglishBundle() {
        val bundle = ResourceBundle.getBundle("messages.GitlabBundle", Locale.ENGLISH)
        assertNotNull(bundle)
        assertEquals("GitLab MR Counter", bundle.getString("settings.display.name"))
        assertEquals("Test Connection", bundle.getString("settings.test.connection"))
        assertEquals("Refresh", bundle.getString("popup.action.refresh"))
    }

    @Test
    fun testGermanBundle() {
        val bundle = ResourceBundle.getBundle("messages.GitlabBundle", Locale.GERMAN)
        assertNotNull(bundle)
        assertEquals("GitLab MR Counter", bundle.getString("settings.display.name"))
        assertEquals("Verbindung testen", bundle.getString("settings.test.connection"))
        assertEquals("Aktualisieren", bundle.getString("popup.action.refresh"))
    }

    @Test
    fun testAllKeysPresentInBothBundles() {
        val enBundle = ResourceBundle.getBundle("messages.GitlabBundle", Locale.ROOT)
        val deBundle = ResourceBundle.getBundle("messages.GitlabBundle", Locale.GERMAN)

        val enKeys = enBundle.keySet()
        val deKeys = deBundle.keySet()

        assertTrue(enKeys.isNotEmpty())
        assertEquals(enKeys, deKeys)
    }

    @Test
    fun testMessageFormatting() {
        val formatted = GitlabBundle.message("popup.footer.count.multiple", 5)
        assertNotNull(formatted)
        assertTrue(formatted.contains("5"))
    }
}
