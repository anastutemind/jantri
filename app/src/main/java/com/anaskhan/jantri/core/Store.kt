package com.anaskhan.jantri.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class City(val name: String, val state: String, val lat: Double, val lng: Double, val population: Int, val elevation: Int, val zone: String) {
    val label: String get() = if (state.isBlank() || state == name) name else "$name, $state"
}

/** Offline city list (GeoNames, places over 10k people), loaded once from assets. */
object Cities {

    private var cache: List<City>? = null

    fun all(context: Context): List<City> {
        cache?.let { return it }
        val text = context.assets.open("cities.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(text)
        val out = ArrayList<City>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                City(
                    name = o.getString("n"),
                    state = o.optString("s", ""),
                    lat = o.getDouble("lat"),
                    lng = o.getDouble("lng"),
                    population = o.optInt("p", 0),
                    elevation = o.optInt("e", 0),
                    zone = o.optString("z", "Asia/Kolkata"),
                )
            )
        }
        cache = out
        return out
    }

    /** Old and new names, and other spellings people type. */
    private val otherNames = mapOf(
        "bengaluru" to "bangalore", "bangalore" to "bengaluru", "bombay" to "mumbai", "calcutta" to "kolkata",
        "madras" to "chennai", "gurgaon" to "gurugram", "gurugram" to "gurgaon", "allahabad" to "prayagraj",
        "prayagraj" to "allahabad", "baroda" to "vadodara", "mysore" to "mysuru", "mysuru" to "mysore",
        "panjim" to "panaji", "madgaon" to "margao", "trivandrum" to "thiruvananthapuram", "poona" to "pune",
        "benares" to "varanasi", "banaras" to "varanasi", "kashi" to "varanasi", "cochin" to "kochi",
        "kochi" to "cochin", "calicut" to "kozhikode", "mangalore" to "mangaluru", "mangaluru" to "mangalore",
        "pondicherry" to "puducherry", "simla" to "shimla", "vizag" to "visakhapatnam", "makkah" to "mecca",
        "madinah" to "medina", "panaji" to "panjim",
    )

    /** Small letters without accents, so "sao paulo" finds São Paulo. */
    private fun plain(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase().trim()
    private var names: List<Triple<City, String, String>>? = null

    /** Names that start with what was typed, then names and states that hold it. The list runs from large to small. */
    fun search(context: Context, query: String, limit: Int = 40): List<City> {
        val q = plain(query)
        if (q.isEmpty()) return all(context).take(limit)
        val list = names ?: all(context).map { Triple(it, plain(it.name), plain(it.state)) }.also { names = it }
        val wanted = listOfNotNull(q, otherNames[q])
        fun score(name: String, state: String) = wanted.minOf { if (name == it) 0 else if (name.startsWith(it)) 1 else if (state.startsWith(it)) 2 else if (name.contains(it)) 3 else 9 }
        return list.map { it.first to score(it.second, it.third) }.filter { it.second < 9 }.sortedBy { it.second }.take(limit).map { it.first }
    }

    /** The town at a place, "Near" the closest one a little way off, or plain coordinates far from any. */
    fun nameNear(context: Context, lat: Double, lng: Double): String = nameNear(all(context), lat, lng)

    internal fun nameNear(list: List<City>, lat: Double, lng: Double): String {
        val east = Math.cos(Math.toRadians(lat))
        fun km(c: City): Double { val across = Math.abs(c.lng - lng).let { if (it > 180) 360 - it else it }; return Math.hypot(c.lat - lat, across * east) * 111.2 }
        val best = list.minByOrNull(::km)
        val away = best?.let(::km) ?: Double.MAX_VALUE
        return when {
            away < 12 -> best!!.label
            away < 80 -> "Near ${best!!.label}"
            else -> "%.2f, %.2f".format(java.util.Locale.ENGLISH, lat, lng)
        }
    }

    fun byLabel(context: Context, label: String): City? = all(context).firstOrNull { it.label == label }
}

/** Simple JSON-backed preference store; no external dependency, survives app updates. */
class Store(private val context: Context) {

    private val prefs = context.getSharedPreferences("jantri", Context.MODE_PRIVATE)

    fun load(): Settings {
        val raw = prefs.getString(KEY, null) ?: return start()
        return runCatching { decode(JSONObject(raw)) }.getOrElse { start() }
    }

    /**
     * Nothing has been chosen yet. A new phone opens in the beads; one that had the app while the Earth came first
     * keeps the Earth it has always shown. That is settled once, so no later update can change it.
     */
    private fun start(): Settings {
        val name = prefs.getString(FIRST, null) ?: (if (updated()) Design.ZAMEEN else Settings().design).name.also { prefs.edit().putString(FIRST, it).apply() }
        return Settings(design = Design.kept(name))
    }
    private fun updated() = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).let { it.firstInstallTime != it.lastUpdateTime } }.getOrDefault(false)

    fun save(s: Settings) {
        prefs.edit().putString(KEY, encode(s).toString()).apply()
    }

    internal fun encode(s: Settings): JSONObject = JSONObject().apply {
        put("placeName", s.placeName)
        put("lat", s.lat)
        put("lng", s.lng)
        put("elevationMetres", s.elevationMetres)
        put("zoneId", s.zoneId)
        put("methodId", s.methodId)
        put("customFajrAngle", s.customFajrAngle ?: JSONObject.NULL)
        put("customIshaAngle", s.customIshaAngle ?: JSONObject.NULL)
        put("asr", s.asr.name)
        put("highLatitudeRule", s.highLatitudeRule.name)
        put("adjFajr", s.adjFajr)
        put("adjSunrise", s.adjSunrise)
        put("adjDhuhr", s.adjDhuhr)
        put("adjAsr", s.adjAsr)
        put("adjMaghrib", s.adjMaghrib)
        put("adjIsha", s.adjIsha)
        put("sehriSafetyMin", s.sehriSafetyMin)
        put("iftarSafetyMin", s.iftarSafetyMin)
        put("ramadanStartOverride", s.ramadanStartOverride ?: JSONObject.NULL)
        put("monthRule", s.monthRule.name)
        put("monthShifts", JSONObject(s.monthShifts))
        put("notifySehriLeadMinutes", s.notifySehriLeadMinutes)
        put("notifySehriLeadEnabled", s.notifySehriLeadEnabled)
        put("notifySehriEndEnabled", s.notifySehriEndEnabled)
        put("notifyIftarLeadMinutes", s.notifyIftarLeadMinutes)
        put("notifyIftarLeadEnabled", s.notifyIftarLeadEnabled)
        put("notifyIftarEnabled", s.notifyIftarEnabled)
        put("notifyAdhanEnabled", s.notifyAdhanEnabled)
        put("notifyOutsideRamadan", s.notifyOutsideRamadan)
        put("prayerAlerts", JSONArray(s.prayerAlerts.map { it.name }))
        put("quiet", JSONArray(s.quiet.toList()))
        put("touchTaps", s.touchTaps)
        put("ringAsAlarm", s.ringAsAlarm)
        put("alarmSound", s.alarmSound)
        put("alarmSoundName", s.alarmSoundName)
        put("use24Hour", s.use24Hour)
        put("fadePast", s.fadePast)
        put("sunMarginMin", s.sunMarginMin)
        put("look", s.look.name)
        put("design", s.design.name)
        put("skyFromGround", s.skyFromGround)
        put("placeAsked", s.placeAsked)
        put("placeIsGuess", s.placeIsGuess)
    }

    internal fun decode(o: JSONObject): Settings {
        val d = Settings()
        fun num(key: String, def: Int) = if (o.has(key)) o.getInt(key) else def
        fun flag(key: String, def: Boolean) = if (o.has(key)) o.getBoolean(key) else def
        fun str(key: String) = if (o.has(key) && !o.isNull(key)) o.getString(key) else null
        return Settings(
            placeName = str("placeName") ?: d.placeName,
            lat = if (o.has("lat")) o.getDouble("lat") else d.lat,
            lng = if (o.has("lng")) o.getDouble("lng") else d.lng,
            // No screen ever set this by hand; it came from the city list, where 21 of 2500
            // rows carried height above the sea and pushed iftar minutes late.
            elevationMetres = 0,
            zoneId = str("zoneId") ?: d.zoneId,
            methodId = str("methodId") ?: d.methodId,
            customFajrAngle = if (o.has("customFajrAngle") && !o.isNull("customFajrAngle")) o.getDouble("customFajrAngle") else null,
            customIshaAngle = if (o.has("customIshaAngle") && !o.isNull("customIshaAngle")) o.getDouble("customIshaAngle") else null,
            asr = runCatching { AsrJuristic.valueOf(str("asr") ?: d.asr.name) }.getOrDefault(d.asr),
            highLatitudeRule = runCatching { HighLatitudeRule.valueOf(str("highLatitudeRule") ?: d.highLatitudeRule.name) }.getOrDefault(d.highLatitudeRule),
            adjFajr = num("adjFajr", d.adjFajr),
            adjSunrise = num("adjSunrise", d.adjSunrise),
            adjDhuhr = num("adjDhuhr", d.adjDhuhr),
            adjAsr = num("adjAsr", d.adjAsr),
            adjMaghrib = num("adjMaghrib", d.adjMaghrib),
            adjIsha = num("adjIsha", d.adjIsha),
            sehriSafetyMin = num("sehriSafetyMin", d.sehriSafetyMin),
            iftarSafetyMin = num("iftarSafetyMin", d.iftarSafetyMin),
            ramadanStartOverride = str("ramadanStartOverride"),
            monthRule = runCatching { MonthRule.valueOf(str("monthRule") ?: d.monthRule.name) }.getOrDefault(d.monthRule),
            monthShifts = o.optJSONObject("monthShifts")?.let { m -> m.keys().asSequence().associateWith { m.getInt(it) } } ?: emptyMap(),
            notifySehriLeadMinutes = num("notifySehriLeadMinutes", d.notifySehriLeadMinutes),
            notifySehriLeadEnabled = flag("notifySehriLeadEnabled", d.notifySehriLeadEnabled),
            notifySehriEndEnabled = flag("notifySehriEndEnabled", d.notifySehriEndEnabled),
            notifyIftarLeadMinutes = num("notifyIftarLeadMinutes", d.notifyIftarLeadMinutes),
            notifyIftarLeadEnabled = flag("notifyIftarLeadEnabled", d.notifyIftarLeadEnabled),
            notifyIftarEnabled = flag("notifyIftarEnabled", d.notifyIftarEnabled),
            notifyAdhanEnabled = flag("notifyAdhanEnabled", d.notifyAdhanEnabled),
            // Installs from before this switch had daily alerts, so keep them on for those.
            notifyOutsideRamadan = flag("notifyOutsideRamadan", true),
            prayerAlerts = o.optJSONArray("prayerAlerts")?.let { a ->
                (0 until a.length()).mapNotNull { i -> PrayerAlert.entries.firstOrNull { it.name == a.optString(i) } }.toSet()
            } ?: emptySet(),
            quiet = o.optJSONArray("quiet")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(),
            touchTaps = flag("touchTaps", d.touchTaps),
            ringAsAlarm = flag("ringAsAlarm", d.ringAsAlarm),
            alarmSound = o.optString("alarmSound", d.alarmSound),
            alarmSoundName = o.optString("alarmSoundName", d.alarmSoundName),
            use24Hour = flag("use24Hour", d.use24Hour),
            fadePast = flag("fadePast", d.fadePast),
            sunMarginMin = num("sunMarginMin", d.sunMarginMin),
            look = Look.entries.firstOrNull { it.name == str("look") } ?: d.look,
            design = Design.kept(str("design")),
            skyFromGround = flag("skyFromGround", d.skyFromGround),
            // Anyone who had already moved away from the starting place chose theirs.
            placeAsked = flag("placeAsked", o.has("lat") && o.getDouble("lat") != d.lat),
            placeIsGuess = flag("placeIsGuess", false),
        )
    }

    companion object {
        private const val KEY = "settings_v1"
        private const val FIRST = "first_design"
    }
}
