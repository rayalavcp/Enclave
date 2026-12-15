package io.github.rayalavcp.enclave.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.time.LocalDate
import java.time.ZoneId

/**
 * Today's screen time, from Android's usage events. Needs "Usage access", which the
 * user grants in the phone's settings. Counts the time apps were in the foreground
 * since midnight, leaving out Enclave itself — so it can differ a little from the
 * phone's Digital Wellbeing figure.
 */
object ScreenTime {
    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
            AppOpsManager.MODE_ALLOWED
    }

    /** Milliseconds of foreground time today, or null without usage access. */
    fun today(context: Context, now: Long = System.currentTimeMillis()): Long? {
        if (!hasAccess(context)) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = usm.queryEvents(start, now) ?: return null
        val list = mutableListOf<Triple<String, Int, Long>>()
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED || e.eventType == UsageEvents.Event.ACTIVITY_PAUSED) {
                list += Triple(e.packageName, e.eventType, e.timeStamp)
            }
        }
        return total(list, start, now, exclude = context.packageName)
    }

    /**
     * Adds up foreground time from (package, RESUMED/PAUSED, time) events in time order.
     * An app already open at [start] counts from [start]; one still open counts until [now].
     */
    fun total(events: List<Triple<String, Int, Long>>, start: Long, now: Long, exclude: String? = null): Long {
        val open = HashMap<String, Pair<Int, Long>>() // package → (open activities, since)
        var sum = 0L
        for ((pkg, type, t) in events) {
            if (pkg == exclude) continue
            val (count, since) = open[pkg] ?: (0 to 0L)
            if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                open[pkg] = (count + 1) to (if (count == 0) t else since)
            } else if (type == UsageEvents.Event.ACTIVITY_PAUSED) {
                when {
                    count > 1 -> open[pkg] = (count - 1) to since
                    count == 1 -> { sum += t - since; open.remove(pkg) }
                    else -> sum += t - start // was open since before midnight
                }
            }
        }
        open.values.forEach { (_, since) -> sum += now - since }
        return sum.coerceAtLeast(0)
    }

    /** "2 h 14 min", "45 min". */
    fun format(ms: Long): String {
        val min = ms / 60_000
        return if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
    }

    /**
     * Packages the user brought to the foreground since [since], most recent first, from
     * Android's usage events. Empty without usage access. Covers apps opened from anywhere
     * (notifications, the recents screen, other apps), not only from Enclave.
     */
    fun recentPackages(context: Context, since: Long, now: Long = System.currentTimeMillis()): List<String> {
        if (!hasAccess(context)) return emptyList()
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        val events = usm.queryEvents(since, now) ?: return emptyList()
        val list = mutableListOf<Pair<String, Long>>()
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) list += e.packageName to e.timeStamp
        }
        return byLastUse(list, exclude = context.packageName)
    }

    /** Distinct packages ordered by their latest event, newest first. */
    fun byLastUse(events: List<Pair<String, Long>>, exclude: String? = null): List<String> {
        val last = HashMap<String, Long>()
        for ((pkg, t) in events) if (pkg != exclude && t >= (last[pkg] ?: Long.MIN_VALUE)) last[pkg] = t
        return last.entries.sortedByDescending { it.value }.map { it.key }
    }
}
