package com.skvision.app.ai

/**
 * Deterministic phrase matching + simple parameter extraction.
 * No LLM. Longest phrase match wins among registered commands.
 */
object CommandParser {
    private val normalizeRegex = Regex("[^a-z0-9\\s.]+")

    fun normalize(text: String): String =
        text.lowercase().replace(normalizeRegex, " ").replace(Regex("\\s+"), " ").trim()

    fun parse(raw: String): ParsedCommand? {
        val text = normalize(raw)
        if (text.isEmpty()) return null

        // Affirmative for pending confirm handled outside
        if (text in listOf("yes", "yeah", "yep", "confirm", "do it", "sure", "ok", "okay")) {
            return ParsedCommand(
                SparkCommand("confirm_yes", CommandCategory.SYSTEM, "Confirm", listOf("yes"),
                    response = "Confirmed.", jsAction = "confirmYes"),
                confidence = 1f
            )
        }
        if (text in listOf("no", "nope", "cancel", "don't", "do not")) {
            return ParsedCommand(
                SparkCommand("confirm_no", CommandCategory.SYSTEM, "Cancel", listOf("no"),
                    response = "Cancelled.", jsAction = "confirmNo"),
                confidence = 1f
            )
        }

        // Compound: open youtube and search for ...
        matchCompound(text)?.let { return it }
        // Pattern: search X on youtube / google
        matchSearch(text)?.let { return it }
        // Pattern: play X on youtube
        matchPlayYoutube(text)?.let { return it }
        // Pattern: open domain.com
        matchOpenUrl(text)?.let { return it }

        var best: Pair<SparkCommand, Int>? = null
        for (cmd in CommandRegistry.all) {
            for (phrase in cmd.phrases) {
                val p = normalize(phrase)
                if (text == p || text.startsWith("$p ") || text.contains(p)) {
                    val score = p.length
                    if (best == null || score > best.second) best = cmd to score
                }
            }
        }
        return best?.let { ParsedCommand(it.first, confidence = 0.9f) }
    }

    private fun matchCompound(text: String): ParsedCommand? {
        val yt = Regex("""open\s+youtube(?:\s+window)?\s+and\s+search(?:\s+for)?\s+(.+)""").find(text)
        if (yt != null) {
            val q = yt.groupValues[1].trim()
            val cmd = CommandRegistry.byId("search_youtube")!!
            return ParsedCommand(cmd, mapOf("query" to q))
        }
        val g = Regex("""open\s+google(?:\s+window)?\s+and\s+search(?:\s+for)?\s+(.+)""").find(text)
        if (g != null) {
            val q = g.groupValues[1].trim()
            val cmd = CommandRegistry.byId("search_google")!!
            return ParsedCommand(cmd, mapOf("query" to q))
        }
        return null
    }

    private fun matchSearch(text: String): ParsedCommand? {
        val yt = Regex("(?:search(?:\\s+for)?\\s+)(.+?)\\s+on\\s+youtube").find(text)
        if (yt != null) {
            val q = yt.groupValues[1].trim()
            val cmd = CommandRegistry.byId("search_youtube")!!
            return ParsedCommand(cmd, mapOf("query" to q))
        }
        val g = Regex("(?:search(?:\\s+for)?\\s+)(.+?)\\s+on\\s+google").find(text)
        if (g != null) {
            val q = g.groupValues[1].trim()
            val cmd = CommandRegistry.byId("search_google")!!
            return ParsedCommand(cmd, mapOf("query" to q))
        }
        val g2 = Regex("(?:google|search google for)\\s+(.+)").find(text)
        if (g2 != null && !text.contains("youtube")) {
            val cmd = CommandRegistry.byId("search_google")!!
            return ParsedCommand(cmd, mapOf("query" to g2.groupValues[1].trim()))
        }
        val y2 = Regex("(?:youtube search|search youtube for)\\s+(.+)").find(text)
        if (y2 != null) {
            val cmd = CommandRegistry.byId("search_youtube")!!
            return ParsedCommand(cmd, mapOf("query" to y2.groupValues[1].trim()))
        }
        return null
    }

    private fun matchPlayYoutube(text: String): ParsedCommand? {
        val m = Regex("play\\s+(.+?)\\s+on\\s+youtube").find(text)
            ?: Regex("play\\s+(.+)").find(text)?.takeIf { text.contains("youtube") || text.contains("song") || text.contains("music") }
        if (m != null) {
            val q = m.groupValues[1].replace("on youtube", "").trim()
            if (q.isNotEmpty()) {
                val cmd = CommandRegistry.byId("play_youtube")!!
                return ParsedCommand(cmd, mapOf("query" to q))
            }
        }
        return null
    }

    private fun matchOpenUrl(text: String): ParsedCommand? {
        val m = Regex("(?:open|go to|navigate to)\\s+((?:[a-z0-9-]+\\.)+[a-z]{2,}(?:/\\S*)?)").find(text)
        if (m != null) {
            var url = m.groupValues[1]
            if (!url.startsWith("http")) url = "https://$url"
            val cmd = CommandRegistry.byId("open_url")!!
            return ParsedCommand(cmd, mapOf("url" to url))
        }
        return null
    }
}
