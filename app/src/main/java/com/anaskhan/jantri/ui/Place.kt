package com.anaskhan.jantri.ui

import android.Manifest
import android.content.Context
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Cities
import com.anaskhan.jantri.core.City
import com.anaskhan.jantri.core.LocationHelper
import com.anaskhan.jantri.core.Settings
import java.time.ZoneId

fun Settings.at(city: City) = copy(placeName = city.label, lat = city.lat, lng = city.lng, elevationMetres = 0, zoneId = city.zone, placeAsked = true, placeIsGuess = false)

/** The phone's own place, named after the nearest town the app knows. */
fun Settings.at(context: Context, l: Location) = copy(
    placeName = Cities.nameNear(context, l.latitude, l.longitude), lat = l.latitude, lng = l.longitude,
    elevationMetres = 0, zoneId = ZoneId.systemDefault().id, placeAsked = true, placeIsGuess = false,
)

/** A point typed in by hand, named after the nearest town and kept on that town's clock. */
internal fun Settings.atPoint(context: Context, lat: Double, lng: Double) = copy(placeName = Cities.nameNear(context, lat, lng), lat = lat, lng = lng, placeAsked = true, placeIsGuess = false)

/** The town alone, without its state. A bare point on the map has no name. */
internal val Settings.town get() = if (placeName.startsWith("Custom") || placeName.first().isDigit() || placeName.startsWith("-")) "Your point" else placeName.substringBefore(",")

/** Finding the phone: what is happening, and the tap that starts it. */
class Finder(val looking: Boolean, val note: String?, val start: () -> Unit)

@Composable
fun rememberFinder(onFound: (Location) -> Unit): Finder {
    val context = LocalContext.current
    var looking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val found by rememberUpdatedState(onFound)
    fun locate() {
        looking = true; note = null
        LocationHelper.requestFix(context) { loc ->
            looking = false
            if (loc == null) note = "No location found. Turn on location, or pick a city." else found(loc)
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate() else note = "Location is not allowed. You can still pick a city."
    }
    return Finder(looking, note) {
        if (LocationHelper.hasPermission(context)) locate()
        else ask.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }
}

/** Asked once, when the app first opens and no place has been chosen. */
@Composable
fun PlaceQuestion(s: Settings, onChange: (Settings) -> Unit) {
    val context = LocalContext.current
    var cities by rememberSaveable { mutableStateOf(false) }
    val finder = rememberFinder { onChange(s.at(context, it)) }
    if (cities) return CityPickerDialog(onDismiss = { cities = false }, onPick = { onChange(s.at(it)) })
    val later = { onChange(s.copy(placeAsked = true, placeIsGuess = true)) }
    Popup("Where are you?", later, "Not now, use ${s.placeName.substringBefore(",")}") {
        Text("Sehri, iftar, prayer times and the new moon are worked out for your place.", Modifier.even())
        Button(onClick = finder.start, enabled = !finder.looking, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp)) { Text(if (finder.looking) "Finding you" else "Use my location", style = MaterialTheme.typography.titleMedium) }
        OutlinedButton(onClick = { cities = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Choose a city", style = MaterialTheme.typography.titleMedium) }
        Text(
            finder.note ?: "Your location is read once and stays on this phone.", Modifier.even(), style = MaterialTheme.typography.bodyMedium,
            color = if (finder.note == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
    }
}

/** The town as Today names it, with a word about setting it while it is only a guess. */
internal fun townLine(s: Settings) = s.placeName.substringBefore(",") + if (s.placeIsGuess) ", set yours" else ""

/** The place every time on the page belongs to, one tap from being changed. A [plain] one is the town alone; [broken] sets it on two lines, and [under] stands below it. */
@Composable
fun PlaceLine(s: Settings, onChange: (Settings) -> Unit, plain: Boolean = false, broken: Boolean = false, under: (@Composable () -> Unit)? = null) {
    var open by rememberSaveable { mutableStateOf(false) }; val ink = LocalSkin.current.ink; val style = MaterialTheme.typography.bodyMedium.let { if (plain) it.lifted() else it }
    Row(
        Modifier.clickable(onClickLabel = "Change place") { open = true }.heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Outlined.Place, null, Modifier.size(18.dp), tint = if (plain) ink else LocalContentColor.current)
        if (!plain) Whole { Text(if (s.placeIsGuess) townLine(s) else s.placeName, style = style, textDecoration = TextDecoration.Underline) }
        else Column {
            val town = townLine(s); val measurer = rememberTextMeasurer(); val two = if (broken) halves(town) { measurer.measure(it, style).size.width } else null
            // Read out as one name, however it is set.
            Fit(Modifier.clearAndSetSemantics { text = AnnotatedString(town) }) { Text(if (two == null) town else "${two.first}\n${two.second}", style = if (two == null) style else style.copy(lineHeight = style.fontSize * 1.12f), color = ink, softWrap = false) }
            under?.invoke()
        }
    }
    if (open) PlacePicker(s, { open = false }) { onChange(it); open = false }
}

@Composable
private fun PlacePicker(s: Settings, onClose: () -> Unit, onChange: (Settings) -> Unit) {
    val context = LocalContext.current
    val finder = rememberFinder { onChange(s.at(context, it)) }
    CityPickerDialog(onDismiss = onClose, onPick = { onChange(s.at(it)) }, finder = finder)
}
