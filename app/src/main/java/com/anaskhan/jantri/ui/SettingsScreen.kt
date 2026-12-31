package com.anaskhan.jantri.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.AsrJuristic
import com.anaskhan.jantri.core.Cities
import com.anaskhan.jantri.core.City
import com.anaskhan.jantri.core.HighLatitudeRule
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.LocationHelper
import com.anaskhan.jantri.core.Methods
import com.anaskhan.jantri.core.PrayerAlert
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val prettyDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)

/** The pages behind Settings, in the order people need them. */
enum class SettingsPage(val title: String, val icon: ImageVector) {
    PLACE("Place", Icons.Outlined.Place), TIMES("Prayer times", Icons.Outlined.Schedule), DATES("Islamic dates", Icons.Outlined.DarkMode),
    ALERTS("Alerts and alarm", Icons.Outlined.NotificationsActive), DESIGN("Design", Icons.Outlined.Palette), LOOK("Light and clock", Icons.Outlined.Contrast), ABOUT("About", Icons.Outlined.Info),
}

/** What a page is set to now, so most questions are answered without opening it. */
private fun summary(p: SettingsPage, s: Settings): String = when (p) {
    SettingsPage.PLACE -> s.placeName
    SettingsPage.TIMES -> "${s.method.label.substringBefore(" (")}, ${if (s.asr == AsrJuristic.HANAFI) "Hanafi" else "Shafi'i"} Asr" + if (s.adjusted) ", adjusted" else ""
    SettingsPage.DATES -> "${s.monthRule.label}, Ramadan from ${Ramadan.monthOf(LocalDate.now(s.zone), s).start.format(shortDate)}"
    SettingsPage.ALERTS -> {
        val on = listOf(s.notifySehriLeadEnabled, s.notifySehriEndEnabled, s.notifyIftarLeadEnabled, s.notifyIftarEnabled).count { it } + s.prayerAlerts.size
        (if (on == 0) "All off" else "$on on") + if (s.ringAsAlarm) ", ringing like an alarm" else ""
    }
    SettingsPage.DESIGN -> s.design.title
    SettingsPage.LOOK -> listOf("Phone's theme", "Light", "Dark")[s.look.ordinal] + if (s.use24Hour) ", 24 hour clock" else ", 12 hour clock"
    SettingsPage.ABOUT -> "How it works, and sources"
}

/** Settings is a short list; each line opens a page of its own. */
@Composable
fun SettingsScreen(
    settings: Settings,
    onChange: (Settings) -> Unit,
    onRequestNotifications: () -> Unit,
    page: SettingsPage? = null,
    onPage: (SettingsPage?) -> Unit = {},
) {
    val context = LocalContext.current
    var showCities by remember { mutableStateOf(false) }
    var showMethods by remember { mutableStateOf(false) }
    var showAsr by remember { mutableStateOf(false) }
    var showHighLat by remember { mutableStateOf(false) }
    var editLatLng by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            PageTitle(page?.title ?: "Settings", if (page != null) ({ onPage(null) }) else null)
        }
        Spacer(Modifier.height(8.dp))
        when (page) {
            null -> {
                MosqueCard(settings, onChange)
                (SettingsPage.entries.map { p -> Tile(p.title, p.icon, summary(p, settings)) { onPage(p) } }.toMutableList().apply { add(6, Tile("Print a jantri", Icons.Outlined.Print, "Any month, or a year", LocalPrint.current)) }).chunked(2).forEachIndexed { k, pair ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.5.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) { pair.forEachIndexed { i, q -> SettingsTile(q, k * 2 + i, Modifier.weight(1f)) } }
                }
            }
            SettingsPage.PLACE -> {
        SectionCard(title = "Location") {
            SettingRow(
                title = settings.placeName,
                description = "Tap to pick a city",
                value = "Change",
                onClick = { showCities = true },
            )
            SettingRow(
                title = "Coordinates",
                description = "%.4f, %.4f".format(Locale.ENGLISH, settings.lat, settings.lng),
                value = "Edit",
                onClick = { editLatLng = true },
            )
            val finder = rememberFinder { onChange(settings.at(context, it)) }
            Link(if (finder.looking) "Finding you" else "Use my current location", enabled = !finder.looking, onClick = finder.start)
            finder.note?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }

            }
            SettingsPage.TIMES -> {
        val today = LocalDate.now(settings.zone)
        val now = remember(settings, today) { PrayerComputer.compute(today, settings) }
        fun at(minutes: Int) = "${PrayerComputer.fmt(minutes, settings.use24Hour)} today"
        SectionCard(title = "Adjust prayer times", subtitle = "Add or take away minutes until each time agrees with your mosque. Alerts, the timetable, widgets and prints follow.") {
            Stepper("Fajr", settings.adjFajr, { onChange(settings.copy(adjFajr = it)) }, detail = at(now.fajr))
            Stepper("Sunrise", settings.adjSunrise, { onChange(settings.copy(adjSunrise = it)) }, detail = at(now.sunrise))
            Stepper("Dhuhr", settings.adjDhuhr, { onChange(settings.copy(adjDhuhr = it)) }, detail = at(now.dhuhr))
            Stepper("Asr", settings.adjAsr, { onChange(settings.copy(adjAsr = it)) }, detail = at(now.asr))
            Stepper("Maghrib", settings.adjMaghrib, { onChange(settings.copy(adjMaghrib = it)) }, detail = at(now.maghrib))
            Stepper("Isha", settings.adjIsha, { onChange(settings.copy(adjIsha = it)) }, detail = at(now.isha))
            if (settings.adjusted) Link("Set all back to 0") { onChange(settings.copy(adjFajr = 0, adjSunrise = 0, adjDhuhr = 0, adjAsr = 0, adjMaghrib = 0, adjIsha = 0)) }
        }

        SectionCard(title = "Calculation method") {
            SettingRow(
                title = settings.method.label,
                description = "Fajr ${settings.fajrAngle}°" + (settings.ishaAngle?.let { ", Isha $it°" } ?: ", Isha ${settings.method.ishaMinutes ?: 90} min after maghrib"),
                value = "Change",
                onClick = { showMethods = true },
            )
            SettingRow(
                title = "Asr",
                value = if (settings.asr == AsrJuristic.HANAFI) "Hanafi" else "Shafi'i",
                onClick = { showAsr = true },
            )
            SettingRow(
                title = "High latitude rule",
                description = "Only matters far from the equator",
                value = settings.highLatitudeRule.label.substringBefore(" ("),
                onClick = { showHighLat = true },
            )
            Link("Why the angles differ") { showMethods = true }
        }

        SectionCard(
            title = "Match your mosque's sheet",
            subtitle = "Printed jantris add a safety margin. Shift sehri earlier and iftar later until the app agrees with the sheet on your wall.",
        ) {
            Stepper("Sehri safety margin", settings.sehriSafetyMin, { onChange(settings.copy(sehriSafetyMin = it)) }, -15..30, detail = "Sehri ends ${at(PrayerComputer.sehriEnd(now, settings))}")
            Stepper("Iftar safety margin", settings.iftarSafetyMin, { onChange(settings.copy(iftarSafetyMin = it)) }, -15..30, detail = "Iftar ${at(PrayerComputer.iftar(now, settings))}")
            Stepper("No prayer near sunrise and sunset", settings.sunMarginMin, { onChange(settings.copy(sunMarginMin = it)) }, 5..30)
        }

            }
            SettingsPage.DATES -> {
        SectionCard(
            title = "Ramadan start",
            subtitle = "Worked out from the crescent over ${settings.placeName}. If your masjid announces another day, move it here.",
        ) {
            val month = Ramadan.monthOf(LocalDate.now(settings.zone), settings)
            val calculated = remember(settings, month.year) { HijriCalendar.calculated(month.year, 9, settings) }
            val offset = java.time.temporal.ChronoUnit.DAYS.between(calculated, month.start).toInt()
            Text(month.start.format(prettyDate), style = MaterialTheme.typography.titleMedium)
            Stepper(
                "Move by",
                offset,
                { onChange(HijriCalendar.shifted(settings, month.year, 9, it)) },
                range = -HijriCalendar.MAX_SHIFT..HijriCalendar.MAX_SHIFT,
                suffix = if (offset == 1 || offset == -1) "day" else "days",
            )
            Text(
                "Calculated: ${calculated.format(prettyDate)}. Move any other month under Moon, Dates.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        RulesCard(settings, onChange)
            }
            SettingsPage.ALERTS -> {
        AlarmCard(settings, onChange, onRequestNotifications)
        SectionCard(title = "Fasting alerts") {
            ToggleRow("Sehri warning", "Before sehri ends", settings.notifySehriLeadEnabled) {
                onChange(settings.copy(notifySehriLeadEnabled = it))
            }
            if (settings.notifySehriLeadEnabled) {
                Stepper("Warn me", settings.notifySehriLeadMinutes, { onChange(settings.copy(notifySehriLeadMinutes = it)) }, 5..120)
            }
            ToggleRow("Sehri ends", "At Fajr", settings.notifySehriEndEnabled) {
                onChange(settings.copy(notifySehriEndEnabled = it))
            }
            ToggleRow("Iftar warning", "Before maghrib", settings.notifyIftarLeadEnabled) {
                onChange(settings.copy(notifyIftarLeadEnabled = it))
            }
            if (settings.notifyIftarLeadEnabled) {
                Stepper("Warn me", settings.notifyIftarLeadMinutes, { onChange(settings.copy(notifyIftarLeadMinutes = it)) }, 5..120)
            }
            ToggleRow("Iftar time", "At maghrib", settings.notifyIftarEnabled) {
                onChange(settings.copy(notifyIftarEnabled = it))
            }
            ToggleRow("Alerts outside Ramadan", "For voluntary and make-up fasts", settings.notifyOutsideRamadan) {
                onChange(settings.copy(notifyOutsideRamadan = it))
            }
        }

        SectionCard(title = "Prayer alerts", subtitle = "These ring every day of the year.") {
            PrayerAlert.entries.forEach { p ->
                ToggleRow(p.label, p.detail, p in settings.prayerAlerts) { on ->
                    onChange(settings.copy(prayerAlerts = if (on) settings.prayerAlerts + p else settings.prayerAlerts - p))
                }
            }
        }

            }
            SettingsPage.DESIGN -> DesignPage(settings.design)
            SettingsPage.LOOK -> {
        SectionCard(title = "Theme") {
            Choice(listOf("Phone's setting", "Light", "Dark"), settings.look.ordinal, Modifier.fillMaxWidth()) {
                onChange(settings.copy(look = com.anaskhan.jantri.core.Look.entries[it]))
            }
        }
        SectionCard(title = "Dates and times") {
            ToggleRow("Grey out past dates", "In the Ramadan timetable and the list of months", settings.fadePast) { onChange(settings.copy(fadePast = it)) }
            ToggleRow("24 hour clock", "18:30 instead of 6:30 PM", settings.use24Hour) { onChange(settings.copy(use24Hour = it)) }
        }
            }
            SettingsPage.ABOUT -> {
        SectionCard(title = "How the times are worked out") {
            Text(
                "Jantri calculates sehri and iftar from the sun's position at your coordinates, the same way a printed timetable is prepared, and keeps the two controls that differ between mosques: the twilight angle and the safety margin. " +
                    "All calculation happens on the phone; nothing is sent anywhere.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionCard(title = "Sources") {
            Text(
                "City coordinates: GeoNames (CC BY 4.0). Earth and Moon photographs: NASA Earth Observatory Blue Marble and city lights, and NASA's Scientific Visualization Studio (LRO). Moon positions: Astronomy Engine (MIT). Arabic lettering: based on DigitalKhatt IndoPak, © Amine Anane and Tarteel Inc. (SIL Open Font License 1.1). Azaan: recited by Aaqib Azeez, Wikimedia Commons (CC0). Lettering: Hanken Grotesk, Space Grotesk and Fraunces (SIL Open Font License 1.1). The beads and cloth of Tasbih and the clouds of Zameen were made for this app. NASA does not endorse this app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    if (showCities) {
        CityPickerDialog(
            onDismiss = { showCities = false },
            onPick = { city ->
                onChange(settings.at(city))
                showCities = false
            },
        )
    }

    if (showMethods) {
        ChoiceDialog(
            title = "Calculation method",
            items = Methods.ALL.map { it.id to it.label },
            onDismiss = { showMethods = false },
            onPick = { id ->
                onChange(settings.copy(methodId = id, customFajrAngle = null, customIshaAngle = null))
                showMethods = false
            },
        )
    }

    if (showAsr) {
        ChoiceDialog(
            title = "Asr calculation",
            items = AsrJuristic.entries.map { it.name to it.label },
            onDismiss = { showAsr = false },
            onPick = { id ->
                onChange(settings.copy(asr = AsrJuristic.valueOf(id)))
                showAsr = false
            },
        )
    }

    if (showHighLat) {
        ChoiceDialog(
            title = "High latitude rule",
            items = HighLatitudeRule.entries.map { it.name to it.label },
            onDismiss = { showHighLat = false },
            onPick = { id ->
                onChange(settings.copy(highLatitudeRule = HighLatitudeRule.valueOf(id)))
                showHighLat = false
            },
        )
    }

    if (editLatLng) {
        CoordinatesDialog(
            lat = settings.lat,
            lng = settings.lng,
            onDismiss = { editLatLng = false },
            onSave = { lat, lng ->
                onChange(settings.copy(lat = lat, lng = lng, placeName = "Custom (%.3f, %.3f)".format(Locale.ENGLISH, lat, lng)))
                editLatLng = false
            },
        )
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    items: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 420.dp)) {
                LazyColumn {
                    items(items) { (id, label) ->
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(id) }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
internal fun CityPickerDialog(onDismiss: () -> Unit, onPick: (City) -> Unit, finder: Finder? = null) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val results = remember(query) { Cities.search(context, query, 60) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("City") },
        text = {
            Column(Modifier.heightIn(max = 460.dp)) {
                finder?.let { f ->
                    androidx.compose.material3.Button(onClick = f.start, enabled = !f.looking, modifier = Modifier.fillMaxWidth()) { Text(if (f.looking) "Finding you" else "Use my location") }
                    f.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("Search a town or city") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                if (results.isEmpty()) Text("No place by that name. Try the nearest large town.", style = MaterialTheme.typography.bodyMedium)
                LazyColumn {
                    items(results) { city ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(city) }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(city.name, style = MaterialTheme.typography.bodyLarge)
                            Text(city.state, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CoordinatesDialog(
    lat: Double,
    lng: Double,
    onDismiss: () -> Unit,
    onSave: (Double, Double) -> Unit,
) {
    var latText by remember { mutableStateOf(lat.toString()) }
    var lngText by remember { mutableStateOf(lng.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Coordinates") },
        text = {
            Column {
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text("Latitude") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = lngText,
                    onValueChange = { lngText = it },
                    label = { Text("Longitude") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val la = latText.toDoubleOrNull()
                val lo = lngText.toDoubleOrNull()
                if (la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0) onSave(la, lo)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The two margins people set to agree with the sheet on the mosque's wall, before anything else. */
@Composable
private fun MosqueCard(s: Settings, onChange: (Settings) -> Unit) {
    val today = LocalDate.now(s.zone); val t = remember(s, today) { PrayerComputer.compute(today, s) }; val type = MaterialTheme.typography; val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Panel {
        Text("Match your mosque's sheet", style = type.titleMedium)
        @Composable fun one(name: String, note: String, time: Int, less: () -> Unit, more: () -> Unit, low: Boolean, high: Boolean, modifier: Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, style = type.bodyMedium, color = soft); Text(PrayerComputer.fmt(time, s.use24Hour).substringBefore(' '), style = type.displaySmall.copy(fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false); Text(note, style = type.bodySmall, color = soft, maxLines = 1)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) { StepButton(up = false, enabled = low, says = "$name earlier", onClick = less); StepButton(up = true, enabled = high, says = "$name later", onClick = more) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            one("Sehri ends", Moments.rule(Mark.SEHRI, s), PrayerComputer.sehriEnd(t, s), { onChange(s.copy(sehriSafetyMin = s.sehriSafetyMin + 1)) }, { onChange(s.copy(sehriSafetyMin = s.sehriSafetyMin - 1)) }, s.sehriSafetyMin < 30, s.sehriSafetyMin > -15, Modifier.weight(1f))
            one("Iftar", Moments.rule(Mark.IFTAR, s), PrayerComputer.iftar(t, s), { onChange(s.copy(iftarSafetyMin = s.iftarSafetyMin - 1)) }, { onChange(s.copy(iftarSafetyMin = s.iftarSafetyMin + 1)) }, s.iftarSafetyMin > -15, s.iftarSafetyMin < 30, Modifier.weight(1f))
        }
    }
}

private class Tile(val title: String, val icon: ImageVector, val now: String, val open: () -> Unit)

/** One of the pages behind Settings: one of the design's own objects, its name, and what it is set to. */
@Composable
private fun SettingsTile(q: Tile, i: Int, modifier: Modifier) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography
    Panel(modifier.fillMaxHeight().padding(vertical = 0.dp), inside = 0.dp, gap = 0.dp) {
        Box(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = q.open)) {
            Ornament(i, Modifier.align(Alignment.TopEnd).padding(end = 14.dp).size(width = 44.dp, height = 62.dp))
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 12.dp)) {
                Icon(q.icon, null, Modifier.size(24.dp), tint = skin.key)
                Text(q.title, Modifier.padding(top = 21.dp), style = type.titleMedium, color = skin.ink, maxLines = 1)
                Text(q.now, style = type.bodySmall, color = skin.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
