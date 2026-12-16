package com.skvision.app.ai

/**
 * Single source of truth for Spark AI voice commands.
 * Manual UI and parser both consume this list.
 */
object CommandRegistry {
    val all: List<SparkCommand> = listOf(
        // WINDOW / APP open
        SparkCommand("open_google", CommandCategory.APP, "Open Google",
            listOf("open google", "open google window", "launch google", "show google"),
            response = "Opening Google.", jsAction = "openGoogle"),
        SparkCommand("open_chrome", CommandCategory.BROWSER, "Open Chrome / Browser",
            listOf("open chrome", "open chrome window", "open browser", "open browser window"),
            response = "Opening browser.", jsAction = "openBrowser"),
        SparkCommand("open_youtube", CommandCategory.YOUTUBE, "Open YouTube",
            listOf("open youtube", "open youtube window", "launch youtube", "show youtube"),
            response = "Opening YouTube.", jsAction = "openYoutube"),
        SparkCommand("open_chatgpt", CommandCategory.APP, "Open ChatGPT",
            listOf("open chatgpt", "open chat gpt", "open openai", "launch chatgpt"),
            response = "Opening ChatGPT.", jsAction = "openChatgpt"),
        SparkCommand("open_github", CommandCategory.APP, "Open GitHub",
            listOf("open github", "open git hub", "launch github"),
            response = "Opening GitHub.", jsAction = "openGithub"),
        SparkCommand("open_spotify", CommandCategory.MEDIA, "Open Spotify",
            listOf("open spotify", "launch spotify", "show spotify"),
            response = "Opening Spotify.", jsAction = "openSpotify"),
        SparkCommand("open_instagram", CommandCategory.APP, "Open Instagram",
            listOf("open instagram", "launch instagram"),
            response = "Opening Instagram.", jsAction = "openInstagram"),
        SparkCommand("open_tiktok", CommandCategory.APP, "Open TikTok",
            listOf("open tiktok", "open tick tock", "launch tiktok"),
            response = "Opening TikTok.", jsAction = "openTiktok"),
        SparkCommand("open_stocks", CommandCategory.APP, "Open Stocks",
            listOf("open stocks", "show stocks", "open stock chart"),
            response = "Opening stocks.", jsAction = "openStocks"),
        SparkCommand("open_weather", CommandCategory.APP, "Open Weather",
            listOf("open weather", "show weather"),
            response = "Opening weather.", jsAction = "openWeather"),
        SparkCommand("open_clock", CommandCategory.APP, "Open Clock",
            listOf("open clock", "show clock", "what time is it"),
            response = "Opening clock.", jsAction = "openClock"),
        SparkCommand("open_keyboard", CommandCategory.APP, "Open Keyboard",
            listOf("open keyboard", "show keyboard"),
            response = "Opening keyboard.", jsAction = "openKeyboard"),
        SparkCommand("open_new_window", CommandCategory.WINDOW, "Open new browser window",
            listOf("open a new window", "open new window", "new browser window", "open a new tab"),
            response = "Opening a new window.", jsAction = "openBrowser"),

        // Resize
        SparkCommand("window_bigger", CommandCategory.WINDOW, "Make window bigger",
            listOf("make this window bigger", "make the window bigger", "increase window size", "bigger window", "zoom window in"),
            response = "Making window bigger.", jsAction = "windowBigger"),
        SparkCommand("window_smaller", CommandCategory.WINDOW, "Make window smaller",
            listOf("make this window smaller", "make the window smaller", "reduce window size", "smaller window", "zoom window out"),
            response = "Making window smaller.", jsAction = "windowSmaller"),
        SparkCommand("window_max", CommandCategory.WINDOW, "Maximize window",
            listOf("set window size to maximum", "maximize window", "window full size"),
            response = "Maximizing window.", jsAction = "windowMax"),
        SparkCommand("window_normal", CommandCategory.WINDOW, "Normal window size",
            listOf("restore normal window size", "normal window size", "reset window size"),
            response = "Restoring window size.", jsAction = "windowNormal"),

        // Position
        SparkCommand("window_left", CommandCategory.WINDOW, "Move window left",
            listOf("move this window left", "move window left", "window to the left"),
            response = "Moving window left.", jsAction = "windowLeft"),
        SparkCommand("window_right", CommandCategory.WINDOW, "Move window right",
            listOf("move this window right", "move window right", "window to the right"),
            response = "Moving window right.", jsAction = "windowRight"),
        SparkCommand("window_up", CommandCategory.WINDOW, "Move window up",
            listOf("move this window up", "move window up"),
            response = "Moving window up.", jsAction = "windowUp"),
        SparkCommand("window_down", CommandCategory.WINDOW, "Move window down",
            listOf("move this window down", "move window down"),
            response = "Moving window down.", jsAction = "windowDown"),
        SparkCommand("window_center", CommandCategory.WINDOW, "Center window",
            listOf("center this window", "center window", "centre window"),
            response = "Centering window.", jsAction = "windowCenter"),
        SparkCommand("window_reset_pos", CommandCategory.WINDOW, "Reset window position",
            listOf("reset window position", "reset this window position"),
            response = "Resetting window position.", jsAction = "recenter"),

        SparkCommand("close_window", CommandCategory.WINDOW, "Close this window",
            listOf("close this window", "close window", "close the window"),
            response = "Closing window.", jsAction = "closeWindow"),
        SparkCommand("close_all", CommandCategory.WINDOW, "Close all windows",
            listOf("close all windows", "close every window"),
            confirm = true, response = "Closing all windows.", jsAction = "closeAllWindows"),
        SparkCommand("focus_google", CommandCategory.WINDOW, "Focus Google",
            listOf("focus google", "switch to google"),
            response = "Focusing Google.", jsAction = "openGoogle"),
        SparkCommand("focus_youtube", CommandCategory.WINDOW, "Focus YouTube",
            listOf("focus youtube", "switch to youtube"),
            response = "Focusing YouTube.", jsAction = "openYoutube"),
        SparkCommand("focus_chatgpt", CommandCategory.WINDOW, "Focus ChatGPT",
            listOf("focus chatgpt", "switch to chatgpt", "focus chat gpt"),
            response = "Focusing ChatGPT.", jsAction = "openChatgpt"),

        // Browser nav
        SparkCommand("browser_back", CommandCategory.BROWSER, "Go back",
            listOf("go back", "browser back", "navigate back"),
            response = "Going back.", jsAction = "browserBack"),
        SparkCommand("browser_forward", CommandCategory.BROWSER, "Go forward",
            listOf("go forward", "browser forward", "navigate forward"),
            response = "Going forward.", jsAction = "browserForward"),
        SparkCommand("browser_reload", CommandCategory.BROWSER, "Reload page",
            listOf("reload page", "reload", "refresh page", "refresh"),
            response = "Reloading.", jsAction = "browserReload"),
        SparkCommand("browser_home", CommandCategory.BROWSER, "Go to homepage",
            listOf("go to homepage", "go home", "browser home", "open homepage"),
            response = "Opening homepage.", jsAction = "browserHome"),
        SparkCommand("scroll_up", CommandCategory.BROWSER, "Scroll up",
            listOf("scroll up", "page up"),
            response = "Scrolling up.", jsAction = "scrollUp"),
        SparkCommand("scroll_down", CommandCategory.BROWSER, "Scroll down",
            listOf("scroll down", "page down"),
            response = "Scrolling down.", jsAction = "scrollDown"),
        SparkCommand("scroll_top", CommandCategory.BROWSER, "Scroll to top",
            listOf("scroll to top", "go to top"),
            response = "Scrolling to top.", jsAction = "scrollTop"),
        SparkCommand("scroll_bottom", CommandCategory.BROWSER, "Scroll to bottom",
            listOf("scroll to bottom", "go to bottom"),
            response = "Scrolling to bottom.", jsAction = "scrollBottom"),
        SparkCommand("zoom_in", CommandCategory.BROWSER, "Zoom in",
            listOf("zoom in", "browser zoom in"),
            response = "Zooming in.", jsAction = "windowBigger"),
        SparkCommand("zoom_out", CommandCategory.BROWSER, "Zoom out",
            listOf("zoom out", "browser zoom out"),
            response = "Zooming out.", jsAction = "windowSmaller"),

        // Search with params
        SparkCommand("search_google", CommandCategory.BROWSER, "Search on Google",
            listOf("search on google", "google search", "search google for"),
            paramKeys = listOf("query"), response = "Searching Google.", jsAction = "searchGoogle"),
        SparkCommand("search_youtube", CommandCategory.YOUTUBE, "Search on YouTube",
            listOf("search on youtube", "youtube search", "search youtube for"),
            paramKeys = listOf("query"), response = "Searching YouTube.", jsAction = "searchYoutube"),
        SparkCommand("play_youtube", CommandCategory.YOUTUBE, "Play on YouTube",
            listOf("play on youtube", "play youtube", "play song on youtube", "play music on youtube"),
            paramKeys = listOf("query"), response = "Searching YouTube.", jsAction = "searchYoutube"),
        SparkCommand("open_url", CommandCategory.BROWSER, "Open website",
            listOf("open website", "open site", "navigate to", "go to website"),
            paramKeys = listOf("url"), response = "Opening website.", jsAction = "openUrl"),

        // Media / YT playback (best-effort via existing player)
        SparkCommand("pause_video", CommandCategory.YOUTUBE, "Pause video",
            listOf("pause the video", "pause video", "pause playback", "pause"),
            response = "Pausing.", jsAction = "pauseMedia"),
        SparkCommand("resume_video", CommandCategory.YOUTUBE, "Resume video",
            listOf("resume the video", "resume video", "play video", "continue video", "resume"),
            response = "Resuming.", jsAction = "resumeMedia"),
        SparkCommand("mute", CommandCategory.MEDIA, "Mute",
            listOf("mute", "mute video", "mute audio"),
            response = "Muted.", jsAction = "muteMedia"),
        SparkCommand("unmute", CommandCategory.MEDIA, "Unmute",
            listOf("unmute", "unmute video"),
            response = "Unmuted.", jsAction = "unmuteMedia"),

        // VR / settings
        SparkCommand("recenter", CommandCategory.VR, "Recenter view",
            listOf("recenter view", "reset vr view", "recenter", "reset view"),
            response = "Recentering.", jsAction = "recenter"),
        SparkCommand("reset_layout", CommandCategory.VR, "Reset layout",
            listOf("reset window layout", "reset layout", "reset all layouts"),
            confirm = true, response = "Resetting layout.", jsAction = "resetLayout"),
        SparkCommand("open_menu", CommandCategory.VR, "Open application menu",
            listOf("open application menu", "open menu", "show menu"),
            response = "Opening menu.", jsAction = "openMenu"),
        SparkCommand("close_menu", CommandCategory.VR, "Close menu",
            listOf("close application menu", "close menu", "hide menu"),
            response = "Closing menu.", jsAction = "closeMenu"),
        SparkCommand("perf_quality", CommandCategory.SETTINGS, "Quality mode",
            listOf("enable quality mode", "quality mode"),
            response = "Quality mode.", jsAction = "perfQuality"),
        SparkCommand("perf_balanced", CommandCategory.SETTINGS, "Balanced mode",
            listOf("enable balanced mode", "balanced mode"),
            response = "Balanced mode.", jsAction = "perfBalanced"),
        SparkCommand("perf_performance", CommandCategory.SETTINGS, "Performance mode",
            listOf("enable performance mode", "performance mode"),
            response = "Performance mode.", jsAction = "perfPerformance"),
        SparkCommand("help", CommandCategory.SYSTEM, "Help / open manual",
            listOf("help", "what can you do", "show commands", "open spark ai manual", "open manual"),
            response = "Opening Spark AI manual.", jsAction = "openManual"),
        SparkCommand("stop_listening", CommandCategory.SYSTEM, "Stop listening",
            listOf("stop listening", "cancel", "never mind"),
            response = "Okay.", jsAction = "stopListening")
    )

    fun byId(id: String): SparkCommand? = all.find { it.id == id }

    fun manualMarkdown(): String {
        val sb = StringBuilder()
        sb.appendLine("# Spark AI Command Manual")
        sb.appendLine()
        sb.appendLine("Generated from CommandRegistry. Only implemented commands are listed.")
        sb.appendLine()
        CommandCategory.values().forEach { cat ->
            val cmds = all.filter { it.category == cat }
            if (cmds.isEmpty()) return@forEach
            sb.appendLine("## ${cat.name}")
            cmds.forEach { c ->
                sb.appendLine("### ${c.displayName}")
                sb.appendLine("- Id: `${c.id}`")
                c.phrases.take(4).forEach { sb.appendLine("- Example: \"$it\"") }
                if (c.confirm) sb.appendLine("- Requires confirmation")
                sb.appendLine()
            }
        }
        return sb.toString()
    }

    fun manualHtmlSections(): String {
        val sb = StringBuilder()
        CommandCategory.values().forEach { cat ->
            val cmds = all.filter { it.category == cat }
            if (cmds.isEmpty()) return@forEach
            sb.append("<section data-cat=\"${cat.name}\"><h3>${cat.name}</h3><ul>")
            cmds.forEach { c ->
                val ex = c.phrases.firstOrNull()?.replace("\"", "") ?: c.displayName
                sb.append("<li><b>${c.displayName}</b><br><i>\"$ex\"</i></li>")
            }
            sb.append("</ul></section>")
        }
        return sb.toString()
    }
}
