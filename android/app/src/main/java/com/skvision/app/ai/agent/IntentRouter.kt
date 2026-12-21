package com.skvision.app.ai.agent

/**
 * Lightweight NLU over free-form English / Hinglish without a cloud LLM.
 * Returns structured intents for the agent / JS executor.
 */
object IntentRouter {
    data class Intent(
        val name: String,
        val slots: Map<String, String> = emptyMap(),
        val needsWindow: Boolean = false,
        val ambiguousApps: List<String> = emptyList()
    )

    private val appAliases = mapOf(
        "chatgpt" to "chatgpt",
        "chat gpt" to "chatgpt",
        "claude" to "claude",
        "grok" to "grok",
        "youtube" to "youtube",
        "github" to "github",
        "music" to "music",
        "spark music" to "music",
        "files" to "files",
        "file manager" to "files",
        "downloads" to "files",
        "keyboard" to "keyboard",
        "google" to "google"
    )

    fun route(text: String, contextApp: String?): Intent {
        var t = text.lowercase().trim()
        t = t.replace(Regex("^(hey\\s+)?spark[,\\s]+"), "")
            .replace(Regex("^(spark[,\\s]+)"), "")
        // Hindi/Hinglish common verbs normalized
        t = t.replace(" kholo", " open").replace(" khol do", " open")
            .replace(" karo", "").replace(" kar do", "")
            .replace(" band karo", " close").replace(" band", " close")
            .replace(" bhejo", " send").replace(" chalao", " play")
            .replace(" pehli", " first").replace(" pehli video", " first video")

        if (t.matches(Regex("stop( spark)?|cancel( task)?|रुक|बंद करो")))
            return Intent("stop_agent")

        if (t.contains("what are you doing") || t.contains("current task"))
            return Intent("status")

        if (t.contains("what is open") || t.contains("what's open") || t.contains("which windows"))
            return Intent("list_windows")

        if (t.contains("read this page") || t.contains("summarize") || t.contains("what does this page"))
            return Intent("read_page", needsWindow = true)

        if (t.contains("scroll down") || t.contains("neeche"))
            return Intent("scroll", slots = mapOf("dir" to "down"), needsWindow = true)
        if (t.contains("scroll up") || t.contains("upar scroll"))
            return Intent("scroll", slots = mapOf("dir" to "up"), needsWindow = true)

        if (t.contains("go back") || t.contains("back"))
            return Intent("navigate", slots = mapOf("action" to "back"), needsWindow = true)

        if (Regex("switch to (\\w+) workspace").find(t) != null || t.contains("workspace")) {
            val m = Regex("switch to ([\\w]+)").find(t)
            val name = m?.groupValues?.getOrNull(1) ?: t.substringAfter("workspace").trim()
            return Intent("workspace", slots = mapOf("name" to name))
        }

        if (t.contains("close") && (t.contains("window") || t.contains("this")))
            return Intent("close_window", needsWindow = true)

        if (t.contains("play") && (t.contains("music") || t.contains("playlist") || t.contains("song")))
            return Intent("music_play")

        if (t.contains("open downloads") || (t.contains("downloads") && t.contains("open")))
            return Intent("open_app", slots = mapOf("app" to "files", "path" to "downloads"))

        // open settings — may be ambiguous
        if (t.contains("settings") || t.contains("setting")) {
            val app = detectApp(t)
            if (app != null) return Intent("open_settings", slots = mapOf("app" to app), needsWindow = true)
            return Intent("open_settings", needsWindow = true, ambiguousApps = listOf("ChatGPT", "Claude", "Grok", "YouTube"))
        }

        if (t.contains("chat history") || t.contains("history")) {
            val app = detectApp(t) ?: contextApp ?: "chatgpt"
            return Intent("click_named", slots = mapOf("app" to app, "name" to "history"), needsWindow = true)
        }

        if (t.contains("send ") || t.startsWith("send")) {
            val msg = t.substringAfter("send").trim().ifEmpty { "hi" }
            return Intent("send_message", slots = mapOf("text" to msg), needsWindow = true)
        }

        if (t.contains("search") && t.contains("youtube")) {
            val q = t.substringAfter("search").replace("on youtube", "").replace("youtube", "").trim()
            return Intent("youtube_search", slots = mapOf("query" to q))
        }

        if (t.contains("play") && (t.contains("first video") || t.contains("pehli video")))
            return Intent("play_first_video", needsWindow = true)

        val openApp = detectApp(t)
        if ((t.contains("open") || t.endsWith("open") || t.contains("launch")) && openApp != null)
            return Intent("open_app", slots = mapOf("app" to openApp))

        // "ChatGPT open karo" style after normalization
        if (openApp != null && (t.contains("open") || t.split(" ").size <= 3))
            return Intent("open_app", slots = mapOf("app" to openApp))

        if (t.contains("move") && t.contains("left"))
            return Intent("move_window", slots = mapOf("dir" to "left"), needsWindow = true)
        if (t.contains("move") && t.contains("right"))
            return Intent("move_window", slots = mapOf("dir" to "right"), needsWindow = true)

        return Intent("unknown", slots = mapOf("text" to text))
    }

    private fun detectApp(t: String): String? {
        for ((k, v) in appAliases) {
            if (t.contains(k)) return v
        }
        return null
    }
}
