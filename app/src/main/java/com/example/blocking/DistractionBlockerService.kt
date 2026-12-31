package com.example.blocking

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Calendar

/**
 * Transparent, optional, user-authorized AccessibilityService that detects distracting
 * full apps or in-app sections (e.g. YouTube Shorts, Instagram Reels/Explore) using
 * structural view IDs and tab labels only — never collecting messages, passwords, or personal text.
 */
class DistractionBlockerService : AccessibilityService() {

    private var lastScanMillis = 0L
    private var lastTriggerMillis = 0L
    private var lastTriggerKey = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui" || pkg.contains("launcher")) {
            return
        }

        val now = System.currentTimeMillis()
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            now - lastScanMillis < MIN_SCAN_INTERVAL_MS
        ) {
            return
        }
        lastScanMillis = now

        val config = BlockingStore.getConfig(this)
        if (config.isPausedNow(now)) return

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

        // 1. Check full-app blocks / daily limits / Focus Mode app blocks
        val todayMins = BlockingStore.getTodayUsageMinutesFor(this, pkg)
        val (appBlocked, appReason) = config.isAppBlockedNow(pkg, todayMins, hour, now)
        if (appBlocked) {
            val label = config.appLimits[pkg]?.appName ?: pkg
            triggerRestriction(pkg, label, appReason ?: "$label is restricted.", now)
            return
        }

        // 2. Check supported YouTube sections
        if (pkg == YOUTUBE_PKG) {
            detectYouTubeSection(config, hour, now)
            return
        }

        // 3. Check supported Instagram sections
        if (pkg == INSTAGRAM_PKG) {
            if (config.isRuleActiveNow(ContentRuleId.IG_FULL_BLOCK, hour, now)) {
                triggerRestriction(
                    INSTAGRAM_PKG,
                    "Instagram",
                    "Complete Instagram restriction is active.",
                    now
                )
                return
            }
            detectInstagramSection(config, hour, now)
        }
    }

    private fun detectYouTubeSection(config: BlockingConfig, hour: Int, now: Long) {
        val blockShorts = config.isRuleActiveNow(ContentRuleId.YT_SHORTS, hour, now)
        val blockHome = config.isRuleActiveNow(ContentRuleId.YT_HOME_FEED, hour, now)
        val blockExplore = config.isRuleActiveNow(ContentRuleId.YT_EXPLORE, hour, now)
        val blockSuggested = config.isRuleActiveNow(ContentRuleId.YT_RECOMMENDATIONS, hour, now)
        if (!blockShorts && !blockHome && !blockExplore && !blockSuggested) return

        val root = rootInActiveWindow ?: return
        try {
            val hit = scanTreeForMatch(root) { id, desc, isSelected ->
                when {
                    blockShorts && (
                        id.contains("reel_player") ||
                            id.contains("reel_watch") ||
                            id.contains("shorts_player") ||
                            id.contains("shorts_container") ||
                            (isSelected && desc == "shorts")
                        ) -> ContentRuleId.YT_SHORTS to "YouTube Shorts is restricted."

                    blockExplore && isSelected && (
                        desc == "explore" || desc == "trending" || id.contains("explore")
                        ) -> ContentRuleId.YT_EXPLORE to "YouTube Explore & Trending is restricted."

                    blockHome && isSelected && desc == "home" ->
                        ContentRuleId.YT_HOME_FEED to "YouTube Home feed is restricted."

                    blockSuggested && (id.contains("related_videos") || id.contains("watch_next")) ->
                        ContentRuleId.YT_RECOMMENDATIONS to "Suggested video feed is restricted."

                    else -> null
                }
            }
            if (hit != null) {
                triggerRestriction(YOUTUBE_PKG, "YouTube", hit.second, now)
            }
        } finally {
            @Suppress("DEPRECATION")
            root.recycle()
        }
    }

    private fun detectInstagramSection(config: BlockingConfig, hour: Int, now: Long) {
        val blockReels = config.isRuleActiveNow(ContentRuleId.IG_REELS, hour, now)
        val blockExplore = config.isRuleActiveNow(ContentRuleId.IG_EXPLORE, hour, now)
        val blockSuggested = config.isRuleActiveNow(ContentRuleId.IG_SUGGESTED, hour, now)
        if (!blockReels && !blockExplore && !blockSuggested) return

        val root = rootInActiveWindow ?: return
        try {
            val hit = scanTreeForMatch(root) { id, desc, isSelected ->
                when {
                    blockReels && (
                        id.contains("clips_viewer") ||
                            id.contains("clips_video_container") ||
                            id.contains("reel_viewer") ||
                            (isSelected && desc == "reels")
                        ) -> ContentRuleId.IG_REELS to "Instagram Reels is restricted."

                    blockExplore && (
                        id.contains("explore_grid") ||
                            id.contains("discover_grid") ||
                            (isSelected && (desc == "search and explore" || desc == "explore"))
                        ) -> ContentRuleId.IG_EXPLORE to "Instagram Explore is restricted."

                    blockSuggested && id.contains("suggested_content") ->
                        ContentRuleId.IG_SUGGESTED to "Suggested posts section is restricted."

                    else -> null
                }
            }
            if (hit != null) {
                triggerRestriction(INSTAGRAM_PKG, "Instagram", hit.second, now)
            }
        } finally {
            @Suppress("DEPRECATION")
            root.recycle()
        }
    }

    /**
     * Bounded BFS inspecting only structural resource IDs and short navigation labels.
     * Deliberately skips EditText and general message/body text nodes to protect user privacy.
     */
    private fun scanTreeForMatch(
        root: AccessibilityNodeInfo,
        matcher: (viewId: String, descLower: String, selected: Boolean) -> Pair<ContentRuleId, String>?
    ): Pair<ContentRuleId, String>? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODES_PER_SCAN) {
            val node = queue.removeFirst()
            visited++
            val cls = node.className?.toString().orEmpty()
            if (!cls.contains("EditText", ignoreCase = true)) {
                val id = node.viewIdResourceName?.lowercase().orEmpty()
                val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                val safeDesc = if (desc.length <= 28) desc else ""
                val matched = matcher(id, safeDesc, node.isSelected)
                if (matched != null) {
                    return matched
                }
            }
            val childCount = node.childCount.coerceAtMost(24)
            for (i in 0 until childCount) {
                val child = node.getChild(i) ?: continue
                queue.add(child)
            }
        }
        return null
    }

    private fun triggerRestriction(pkg: String, appLabel: String, reason: String, now: Long) {
        val key = "$pkg:$reason"
        if (key == lastTriggerKey && now - lastTriggerMillis < BLOCK_COOLDOWN_MS) {
            return
        }
        lastTriggerKey = key
        lastTriggerMillis = now

        BlockingStore.recordRestrictionEvent(this, pkg, appLabel, reason)
        // Return the user safely out of the distracting section before showing the reminder card.
        performGlobalAction(GLOBAL_ACTION_BACK)

        val intent = Intent(this, RestrictionWarningActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(RestrictionWarningActivity.EXTRA_APP_LABEL, appLabel)
            putExtra(RestrictionWarningActivity.EXTRA_REASON, reason)
        }
        runCatching { startActivity(intent) }
    }

    override fun onInterrupt() {
        // No persistent resources to release.
    }

    companion object {
        const val YOUTUBE_PKG = "com.google.android.youtube"
        const val INSTAGRAM_PKG = "com.instagram.android"
        private const val MIN_SCAN_INTERVAL_MS = 650L
        private const val BLOCK_COOLDOWN_MS = 3_500L
        private const val MAX_NODES_PER_SCAN = 120

        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context.applicationContext, DistractionBlockerService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val component = ComponentName.unflattenFromString(splitter.next())
                if (component != null && component == expected) {
                    return true
                }
            }
            return false
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
