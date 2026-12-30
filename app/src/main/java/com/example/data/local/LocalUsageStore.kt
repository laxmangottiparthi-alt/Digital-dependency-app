package com.example.data.local

import android.content.Context
import com.example.data.model.AppUsageRecord
import com.example.data.model.AppUsageSession
import com.example.data.model.DailyRecord
import com.example.data.model.DailyTrackingMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class LocalUsageCache(
    val dailyRecords: List<DailyRecord> = emptyList(),
    val appUsage: List<AppUsageRecord> = emptyList(),
    val sessions: List<AppUsageSession> = emptyList(),
    val dailyMeta: Map<String, DailyTrackingMeta> = emptyMap(),
    val lastSyncedAtMillis: Long = 0L
)

/**
 * Private on-device usage history store scoped per authenticated Firebase user ID.
 * Keeps usage history available offline and when cloud synchronization is disabled.
 */
class LocalUsageStore(private val context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isCloudSyncEnabled(uid: String): Boolean {
        return prefs.getBoolean(syncPrefKey(uid), true)
    }

    fun setCloudSyncEnabled(uid: String, enabled: Boolean) {
        prefs.edit().putBoolean(syncPrefKey(uid), enabled).apply()
    }

    fun getLastSyncedAtMillis(uid: String): Long {
        return prefs.getLong(lastSyncKey(uid), 0L)
    }

    fun setLastSyncedAtMillis(uid: String, millis: Long) {
        prefs.edit().putLong(lastSyncKey(uid), millis).apply()
    }

    suspend fun loadCache(uid: String): LocalUsageCache = withContext(Dispatchers.IO) {
        val file = cacheFile(uid)
        if (!file.exists()) {
            return@withContext LocalUsageCache(lastSyncedAtMillis = getLastSyncedAtMillis(uid))
        }
        runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val dailyList = parseDailyRecords(root.optJSONArray("dailyRecords"))
            val appList = parseAppUsage(root.optJSONArray("appUsage"))
            val sessionList = parseSessions(root.optJSONArray("sessions"))
            val metaMap = parseDailyMeta(root.optJSONArray("dailyMeta"))
            val lastSync = root.optLong("lastSyncedAtMillis", getLastSyncedAtMillis(uid))
            LocalUsageCache(
                dailyRecords = dailyList,
                appUsage = appList,
                sessions = sessionList,
                dailyMeta = metaMap,
                lastSyncedAtMillis = lastSync
            )
        }.getOrDefault(LocalUsageCache(lastSyncedAtMillis = getLastSyncedAtMillis(uid)))
    }

    suspend fun saveCache(uid: String, cache: LocalUsageCache) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("lastSyncedAtMillis", cache.lastSyncedAtMillis)
                put("dailyRecords", serializeDailyRecords(cache.dailyRecords))
                put("appUsage", serializeAppUsage(cache.appUsage))
                put("sessions", serializeSessions(cache.sessions.takeLast(MAX_STORED_SESSIONS)))
                put("dailyMeta", serializeDailyMeta(cache.dailyMeta))
            }
            val file = cacheFile(uid)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
            setLastSyncedAtMillis(uid, cache.lastSyncedAtMillis)
        }
    }

    suspend fun clearUserCache(uid: String) = withContext(Dispatchers.IO) {
        runCatching {
            cacheFile(uid).delete()
            prefs.edit().remove(lastSyncKey(uid)).apply()
        }
    }

    private fun cacheFile(uid: String): File {
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "default" }
        return File(context.applicationContext.filesDir, "usage_cache_$safeUid.json")
    }

    private fun syncPrefKey(uid: String) = "cloud_sync_enabled_${uid.take(64)}"
    private fun lastSyncKey(uid: String) = "last_sync_millis_${uid.take(64)}"

    private fun serializeDailyRecords(items: List<DailyRecord>): JSONArray = JSONArray().apply {
        items.forEach { d ->
            put(
                JSONObject().apply {
                    put("dateKey", d.dateKey)
                    put("totalMinutes", d.totalMinutes)
                    put("appCount", d.appCount)
                    put("educationalMinutes", d.educationalMinutes)
                    put("productivityMinutes", d.productivityMinutes)
                    put("socialMediaMinutes", d.socialMediaMinutes)
                    put("entertainmentMinutes", d.entertainmentMinutes)
                    put("gamingMinutes", d.gamingMinutes)
                    put("otherMinutes", d.otherMinutes)
                    put("wellnessScore", d.wellnessScore)
                    put("longSessions", d.longSessions)
                    put("rapidReopens", d.rapidReopens)
                    put("focusWindowMinutes", d.focusWindowMinutes)
                    put("lateNightMinutes", d.lateNightMinutes)
                }
            )
        }
    }

    private fun parseDailyRecords(arr: JSONArray?): List<DailyRecord> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    DailyRecord(
                        id = o.optString("dateKey"),
                        dateKey = o.optString("dateKey"),
                        totalMinutes = o.optLong("totalMinutes"),
                        appCount = o.optLong("appCount"),
                        educationalMinutes = o.optLong("educationalMinutes"),
                        productivityMinutes = o.optLong("productivityMinutes"),
                        socialMediaMinutes = o.optLong("socialMediaMinutes"),
                        entertainmentMinutes = o.optLong("entertainmentMinutes"),
                        gamingMinutes = o.optLong("gamingMinutes"),
                        otherMinutes = o.optLong("otherMinutes"),
                        wellnessScore = o.optLong("wellnessScore"),
                        longSessions = o.optLong("longSessions"),
                        rapidReopens = o.optLong("rapidReopens"),
                        focusWindowMinutes = o.optLong("focusWindowMinutes"),
                        lateNightMinutes = o.optLong("lateNightMinutes")
                    )
                )
            }
        }
    }

    private fun serializeAppUsage(items: List<AppUsageRecord>): JSONArray = JSONArray().apply {
        items.forEach { a ->
            put(
                JSONObject().apply {
                    put("id", a.id)
                    put("packageName", a.packageName)
                    put("appName", a.appName)
                    put("dateKey", a.dateKey)
                    put("minutes", a.minutes)
                    put("launchCount", a.launchCount)
                    put("longestSessionMinutes", a.longestSessionMinutes)
                    put("category", a.category)
                    put("manual", a.manual)
                }
            )
        }
    }

    private fun parseAppUsage(arr: JSONArray?): List<AppUsageRecord> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    AppUsageRecord(
                        id = o.optString("id"),
                        packageName = o.optString("packageName"),
                        appName = o.optString("appName"),
                        dateKey = o.optString("dateKey"),
                        minutes = o.optLong("minutes"),
                        launchCount = o.optLong("launchCount"),
                        longestSessionMinutes = o.optLong("longestSessionMinutes"),
                        category = o.optString("category", "OTHER"),
                        manual = o.optBoolean("manual", false)
                    )
                )
            }
        }
    }

    private fun serializeSessions(items: List<AppUsageSession>): JSONArray = JSONArray().apply {
        items.forEach { s ->
            put(
                JSONObject().apply {
                    put("dateKey", s.dateKey)
                    put("packageName", s.packageName)
                    put("appName", s.appName)
                    put("startMillis", s.startMillis)
                    put("endMillis", s.endMillis)
                    put("durationMinutes", s.durationMinutes)
                    put("ongoing", s.ongoing)
                }
            )
        }
    }

    private fun parseSessions(arr: JSONArray?): List<AppUsageSession> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    AppUsageSession(
                        dateKey = o.optString("dateKey"),
                        packageName = o.optString("packageName"),
                        appName = o.optString("appName"),
                        startMillis = o.optLong("startMillis"),
                        endMillis = o.optLong("endMillis"),
                        durationMinutes = o.optInt("durationMinutes"),
                        ongoing = o.optBoolean("ongoing", false)
                    )
                )
            }
        }
    }

    private fun serializeDailyMeta(items: Map<String, DailyTrackingMeta>): JSONArray = JSONArray().apply {
        items.values.forEach { m ->
            put(
                JSONObject().apply {
                    put("dateKey", m.dateKey)
                    put("firstUsedAtMillis", m.firstUsedAtMillis ?: 0L)
                    put("lastUsedAtMillis", m.lastUsedAtMillis ?: 0L)
                    put("usedFallbackPackages", JSONArray(m.usedFallbackPackages))
                    put("totalLaunches", m.totalLaunches)
                    put("longestSessionMinutes", m.longestSessionMinutes)
                    put("longestSessionAppName", m.longestSessionAppName ?: "")
                    put("launchCountReliable", m.launchCountReliable)
                }
            )
        }
    }

    private fun parseDailyMeta(arr: JSONArray?): Map<String, DailyTrackingMeta> {
        if (arr == null) return emptyMap()
        val result = mutableMapOf<String, DailyTrackingMeta>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val key = o.optString("dateKey")
            if (key.isBlank()) continue
            val first = o.optLong("firstUsedAtMillis", 0L).takeIf { it > 0L }
            val last = o.optLong("lastUsedAtMillis", 0L).takeIf { it > 0L }
            val fallbackArr = o.optJSONArray("usedFallbackPackages")
            val fallbackSet = buildSet {
                if (fallbackArr != null) {
                    for (j in 0 until fallbackArr.length()) {
                        fallbackArr.optString(j).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            val longestName = o.optString("longestSessionAppName").takeIf { it.isNotBlank() }
            result[key] = DailyTrackingMeta(
                dateKey = key,
                firstUsedAtMillis = first,
                lastUsedAtMillis = last,
                usedFallbackPackages = fallbackSet,
                totalLaunches = o.optInt("totalLaunches"),
                longestSessionMinutes = o.optInt("longestSessionMinutes"),
                longestSessionAppName = longestName,
                launchCountReliable = o.optBoolean("launchCountReliable", true)
            )
        }
        return result
    }

    private companion object {
        const val PREFS_NAME = "digital_dependency_local_store"
        const val MAX_STORED_SESSIONS = 400
    }
}
