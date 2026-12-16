package com.skvision.app.ai

import org.junit.Assert.*
import org.junit.Test

class CommandParserTest {
    @Test fun openGoogle() {
        val p = CommandParser.parse("Open Google window")
        assertNotNull(p)
        assertEquals("open_google", p!!.command.id)
    }

    @Test fun searchYoutube() {
        val p = CommandParser.parse("Search artificial intelligence on YouTube")
        assertNotNull(p)
        assertEquals("search_youtube", p!!.command.id)
        assertEquals("artificial intelligence", p.params["query"])
    }

    @Test fun playYoutube() {
        val p = CommandParser.parse("Play English songs on YouTube")
        assertNotNull(p)
        assertEquals("play_youtube", p!!.command.id)
        assertTrue(p.params["query"]!!.contains("english songs", ignoreCase = true))
    }

    @Test fun openUrl() {
        val p = CommandParser.parse("Open github.com")
        assertNotNull(p)
        assertEquals("open_url", p!!.command.id)
        assertTrue(p.params["url"]!!.contains("github.com"))
    }

    @Test fun unknown() {
        assertNull(CommandParser.parse("teleport to the moon base"))
    }

    @Test fun registryManualSync() {
        assertTrue(CommandRegistry.all.isNotEmpty())
        val html = CommandRegistry.manualHtmlSections()
        assertTrue(html.contains("Open Google") || html.contains("GOOGLE") || html.contains("open google") || html.contains("Google"))
        assertEquals(CommandRegistry.all.size, CommandRegistry.all.map { it.id }.toSet().size)
    }

    @Test fun compoundYoutube() {
        val p = CommandParser.parse("Open YouTube and search for artificial intelligence tutorials")
        assertNotNull(p)
        assertEquals("search_youtube", p!!.command.id)
        assertTrue(p.params["query"]!!.contains("artificial intelligence"))
    }

    @Test fun confirmRequired() {
        val p = CommandParser.parse("Close all windows")
        assertNotNull(p)
        assertTrue(p!!.command.confirm)
    }
}
