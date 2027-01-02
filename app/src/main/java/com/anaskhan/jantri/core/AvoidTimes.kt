package com.anaskhan.jantri.core

/** A stretch of the day when prayer is held back, in minutes after midnight. */
data class AvoidTime(val name: String, val arabic: String, val title: String, val detail: String, val from: Int, val to: Int) {
    fun holds(minute: Int) = minute in from until to
}

/** The makruh times. The three in Sahih Muslim 831: the sun rising, standing overhead, and setting. */
object AvoidTimes {
    /** Timetables stop a little before the sun crosses the middle of the sky. */
    private const val NOON = 10

    fun of(t: DayTimes, s: Settings): List<AvoidTime> {
        // Some methods hold maghrib back until after the sun has gone.
        val sunset = PrayerComputer.sunAt(t.date, 0.833, false, s)?.plus(s.adjMaghrib)?.coerceAtMost(t.maghrib) ?: t.maghrib
        // The sun crosses the middle of the sky when it does, however late a mosque prays Dhuhr.
        val overhead = t.dhuhr - s.adjDhuhr
        return listOf(
            AvoidTime("Shuruq", "شُرُوق", "Sunrise", "Until the sun is fully up", t.sunrise, t.sunrise + s.sunMarginMin),
            AvoidTime("Zawal", "زَوَال", "Midday", "While the sun is overhead", overhead - NOON, overhead),
            AvoidTime("Ghurub", "غُرُوب", "Sunset", "From when the sun turns pale until it has set", sunset - s.sunMarginMin, sunset),
        )
    }
}
