package dev.phonetaskmanager.core

/** A usage event copied out of android.app.usage.UsageEvents so the maths can be unit-tested. */
data class UsageEvt(
    val pkg: String,
    val type: Int,
    val timeMs: Long,
    val className: String? = null,
)

/** Event type numbers, matching android.app.usage.UsageEvents.Event. */
object EvtType {
    const val ACTIVITY_RESUMED = 1
    const val ACTIVITY_PAUSED = 2
    const val SCREEN_INTERACTIVE = 15
    const val SCREEN_NON_INTERACTIVE = 16
    const val KEYGUARD_HIDDEN = 18
    const val FOREGROUND_SERVICE_START = 19
    const val FOREGROUND_SERVICE_STOP = 20
    const val ACTIVITY_STOPPED = 23
}

data class UsageSummary(
    /** Package -> milliseconds on screen inside the window. */
    val foregroundMs: Map<String, Long>,
    /** Package -> times it was opened inside the window. */
    val opens: Map<String, Int>,
    /** Package -> time of its last foreground moment. */
    val lastUsed: Map<String, Long>,
    /** Packages whose activity is on screen at the end of the window. */
    val inForegroundNow: Set<String>,
    /** Package -> foreground service class names still running at the end of the window (as far as the log shows). */
    val runningServices: Map<String, Set<String>>,
    /** Times the lock screen was dismissed inside the window. */
    val unlocks: Int,
)

object UsageMath {
    /** Two pauses and resumes closer than this are one visit (switching screens inside an app). */
    private const val SAME_VISIT_MS = 2_000L

    /**
     * Works out screen time per app from the usage event log, the same way Digital Wellbeing does:
     * time between an app's activity resuming and pausing. Events must be in time order.
     */
    fun summarize(events: List<UsageEvt>, windowStart: Long, windowEnd: Long): UsageSummary {
        val fg = HashMap<String, Long>()
        val opens = HashMap<String, Int>()
        val last = HashMap<String, Long>()
        val visitStart = HashMap<String, Long>()
        val openActivities = HashMap<String, MutableSet<String>>()
        val lastPause = HashMap<String, Long>()
        val seen = HashSet<String>()
        val services = HashMap<String, MutableSet<String>>()
        var unlocks = 0

        fun closeVisit(pkg: String, start: Long, end: Long) {
            addClipped(fg, pkg, start, end, windowStart, windowEnd)
            lastPause[pkg] = end
            last[pkg] = maxOf(last[pkg] ?: 0L, end)
        }

        for (e in events) {
            val cls = e.className ?: "?"
            when (e.type) {
                EvtType.ACTIVITY_RESUMED -> {
                    seen.add(e.pkg)
                    if (!visitStart.containsKey(e.pkg)) {
                        visitStart[e.pkg] = e.timeMs
                        val lp = lastPause[e.pkg]
                        if (e.timeMs >= windowStart && (lp == null || e.timeMs - lp > SAME_VISIT_MS)) {
                            opens[e.pkg] = (opens[e.pkg] ?: 0) + 1
                        }
                    }
                    openActivities.getOrPut(e.pkg) { HashSet() }.add(cls)
                    last[e.pkg] = maxOf(last[e.pkg] ?: 0L, e.timeMs)
                }
                EvtType.ACTIVITY_PAUSED, EvtType.ACTIVITY_STOPPED -> {
                    val open = openActivities[e.pkg]
                    if (open != null && open.remove(cls)) {
                        if (open.isEmpty()) {
                            openActivities.remove(e.pkg)
                            val start = visitStart.remove(e.pkg)
                            if (start != null) closeVisit(e.pkg, start, e.timeMs)
                        }
                    } else if (!seen.contains(e.pkg) && e.type == EvtType.ACTIVITY_PAUSED) {
                        // The app was already on screen when the log window started.
                        closeVisit(e.pkg, windowStart, e.timeMs)
                    }
                    seen.add(e.pkg)
                }
                EvtType.SCREEN_NON_INTERACTIVE -> {
                    // Screen went off: close every open visit.
                    for ((pkg, start) in visitStart) closeVisit(pkg, start, e.timeMs)
                    visitStart.clear()
                    openActivities.clear()
                }
                EvtType.KEYGUARD_HIDDEN -> if (e.timeMs >= windowStart) unlocks++
                EvtType.FOREGROUND_SERVICE_START -> {
                    services.getOrPut(e.pkg) { HashSet() }.add(e.className ?: "service")
                }
                EvtType.FOREGROUND_SERVICE_STOP -> {
                    val set = services[e.pkg]
                    if (set != null) {
                        set.remove(e.className ?: "service")
                        if (set.isEmpty()) services.remove(e.pkg)
                    }
                }
            }
        }
        for ((pkg, start) in visitStart) {
            addClipped(fg, pkg, start, windowEnd, windowStart, windowEnd)
            last[pkg] = windowEnd
        }
        return UsageSummary(
            foregroundMs = fg,
            opens = opens,
            lastUsed = last,
            inForegroundNow = visitStart.keys.toSet(),
            runningServices = services.mapValues { it.value.toSet() },
            unlocks = unlocks,
        )
    }

    private fun addClipped(
        into: MutableMap<String, Long>,
        pkg: String,
        start: Long,
        end: Long,
        windowStart: Long,
        windowEnd: Long,
    ) {
        val s = maxOf(start, windowStart)
        val e = minOf(end, windowEnd)
        if (e > s) into[pkg] = (into[pkg] ?: 0L) + (e - s)
    }
}
