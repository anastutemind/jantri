package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.graphicsLayer
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.EveningSky
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.IslamicMonth
import com.anaskhan.jantri.core.MonthRule
import com.anaskhan.jantri.core.MonthStep
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.shares
import com.anaskhan.jantri.core.steps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private fun pattern(p: String) = DateTimeFormatter.ofPattern(p, Locale.ENGLISH)
private val longDay = pattern("EEEE, d MMMM yyyy")
private val midDay = pattern("EEE, d MMM yyyy")
private val shortDay = pattern("EEE d MMM")
private val tinyDay = pattern("d MMM yyyy")

/** The band colours are chosen for a dark map; as lettering on a white card they need more depth. */
@Composable
private fun bandInk(zone: Crescent.Zone): Color =
    if (!zone.withAid) LocalScene.current.soft else bandColor(zone).let { if (LocalScene.current.dark) it else androidx.compose.ui.graphics.lerp(it, Color.Black, 0.5f) }

internal fun bandColor(zone: Crescent.Zone): Color = when (zone) {
    Crescent.Zone.A -> Color(MoonRender.EYE)
    Crescent.Zone.B -> Color(MoonRender.CLEAR)
    Crescent.Zone.C -> Color(MoonRender.AID)
    else -> Color(0xFF77839A)
}

private fun bandName(zone: Crescent.Zone): String = when (zone) {
    Crescent.Zone.A -> "Naked eye"
    Crescent.Zone.B -> "Eye, if very clear"
    Crescent.Zone.C -> "Telescope only"
    else -> "Not visible"
}

private class NightMap(val sky: EveningSky, val bands: Bitmap, val shares: Map<Crescent.Zone, Double>)

@Composable
fun MoonScreen(
    settings: Settings,
    today: LocalDate = LocalDate.now(settings.zone),
    onChange: (Settings) -> Unit = {},
    onOpenRules: () -> Unit = {},
    first: Int = 0,
    top: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val context = LocalContext.current
    val months by produceState<List<IslamicMonth>?>(null, settings, today) {
        value = withContext(Dispatchers.Default) { HijriCalendar.upcoming(settings, today) }
    }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val list = months ?: run {
        Box(Modifier.fillMaxWidth().height(420.dp))
        return
    }
    val running = list.first()
    var shownYear by rememberSaveable { mutableIntStateOf(running.year) }
    val year by produceState(emptyList<IslamicMonth>(), settings, shownYear) {
        val wanted = shownYear // read on the screen's own thread
        value = withContext(Dispatchers.Default) { HijriCalendar.year(wanted, settings) }
    }
    val month = (year + list).firstOrNull { "${it.year}-${it.month}" == chosen }
        ?: list.firstOrNull { it.month in setOf(9, 10, 12) && !it.headline.date.isBefore(today) } ?: running

    var part by rememberSaveable { mutableIntStateOf(first) }
    // Zameen's evening ends in the colour of the page, so the page goes on in it: the second horizon at the foot of the screen would meet it in a hard line.
    val plain = LocalSkin.current.let { if (it.design == Design.ZAMEEN) it.base else Color.Transparent }
    Column(Modifier.fillMaxWidth().drawBehind { drawRect(plain, Offset(-size.width, 0f), Size(size.width * 3, size.height + 2000.dp.toPx())) }) {
        val evenings = month.evenings
        var picked by remember(month.year, month.month) {
            mutableIntStateOf(evenings.indexOf(month.calculated.minusDays(1)).coerceAtLeast(0))
        }
        val date = evenings[picked]
        val here by produceState<List<Crescent.Evening>>(emptyList(), evenings, settings.lat, settings.lng, settings.zoneId) {
            value = withContext(Dispatchers.Default) {
                evenings.map { Crescent.evening(settings.lat, settings.lng, 0.0, it, settings.zone) }
            }
        }
        val evening = here.getOrNull(picked)?.takeIf { it.date == date }
        val texture by produceState<Bitmap?>(null) {
            value = withContext(Dispatchers.IO) { MoonRender.moonTexture(context.resources) }
        }
        val skin = LocalSkin.current; val pale = !skin.dark
        val disc by produceState<Bitmap?>(null, texture, evening, pale) {
            val t = texture; val e = evening
            if (t != null && e != null) value = withContext(Dispatchers.Default) {
                MoonRender.disc(t, 560, e.skyElongation, e.northAngle, e.limbAngle, day = pale)
            }
        }

        val duskDisc by produceState<Bitmap?>(null, texture, evening, pale) {
            val t = texture; val e = evening
            if (t != null && e != null) value = withContext(Dispatchers.Default) {
                MoonRender.disc(t, 260, e.skyElongation, e.northAngle, e.limbAngle, twilight = !pale, day = pale)
            }
        }
        val all = remember(list) { list.sortedBy { it.year * 100 + it.month } }
        val at = all.indexOfFirst { it.year == month.year && it.month == month.month }
        MoonHero(
            settings, month, today, evening, evenings, here, picked, duskDisc, top, { picked = it },
            onBefore = all.getOrNull(at - 1)?.let { { chosen = "${it.year}-${it.month}" } }, onAfter = all.getOrNull(at + 1)?.let { { chosen = "${it.year}-${it.month}" } },
        )
        Choice(listOf("World map", "Your place", "Dates"), part, Modifier.fillMaxWidth().padding(vertical = 6.dp)) { part = it }
        if (part == 0) Panel(inside = 0.dp) {
            MonthHero(month, today, disc)
            MapCard(context, settings, month, evenings, here, picked, { MonthSteps(settings, month, today) }) { picked = it }
        }
        if (part == 1) {
            if (evening != null) SkyCard(settings, evening, duskDisc)
        }
        if (part == 2) {
            Panel {
                YearCard(
            shownYear, year, month, running, if (settings.fadePast) today else LocalDate.MIN, { shownYear = it },
            onToday = { shownYear = running.year; chosen = "${running.year}-${running.month}" },
        ) { chosen = "${it.year}-${it.month}" }

            }
            AdjustCard(settings, month, onChange)
            Panel { SettingRow("How a month is decided", settings.monthRule.label, "The same rule for every month", onOpenRules) }
            MonthsCard(settings, year, month, today) { chosen = "${it.year}-${it.month}" }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** The western sky on the evening that decides the month: when to look, which way, and how high. */
@Composable
private fun MoonHero(
    s: Settings, m: IslamicMonth, today: LocalDate, e: Crescent.Evening?, evenings: List<LocalDate>, here: List<Crescent.Evening>, picked: Int, disc: Bitmap?, top: androidx.compose.ui.unit.Dp,
    onPick: (Int) -> Unit, onBefore: (() -> Unit)?, onAfter: (() -> Unit)?,
) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val earth = skin.design == Design.ZAMEEN; val image = remember(disc) { disc?.asImageBitmap() }
    val clear = e != null && e.sunset != null && !e.moonSetsFirst && !e.conjunctionAfterSunset && e.moonAltitude > 0
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = (maxWidth / 412f).coerceAtMost(1.35.dp); val page = page(); val big = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f); val lines = 56.dp * big; val hang = 0.60f + ((big - 1.1f) * 0.2f).coerceIn(0f, 0.045f)
        // The evening, its times and the three views fill the page to the tabs; what is under them begins below. Large letters need more height, so that the moon hangs clear of them.
        val foot = maxOf(u * 512 + top * 0.6f + 380.dp * (big - 1.1f).coerceIn(0f, 1f), page.height - page.bar - lines - 40.dp)
        Box(Modifier.fillMaxWidth().height(foot)) {
            // The picture ends in the colour of the page, which goes on under it.
            when (skin.design) {
                Design.TASBIH -> {
                    // The evening's cloth thins out into the page's own at its foot, so no edge shows between the two.
                    Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent { drawContent(); drawRect(Brush.verticalGradient(0.72f to Color.Black, 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn) }) { Backdrop() }
                    Amulet(if (clear) image else null, hang, Modifier.fillMaxSize())
                }
                Design.ZAMEEN -> {
                    Picture(if (skin.dark) R.drawable.zameen_dusk else R.drawable.zameen_dusk_light, Modifier.fillMaxSize(), ContentScale.Crop, lift(0.26f))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to skin.veil(0.18f), 0.4f to Color.Transparent, 0.9f to Color.Transparent, 1f to skin.base)))
                }
                else -> Niche(if (clear) image else null, hang, Modifier.fillMaxSize())
            }
            if (clear && image != null) {
                // Five to fifteen degrees is where a new crescent stands; the picture keeps to that part of the sky.
                val up = ((e!!.moonAltitude - 3) / 14).coerceIn(0.0, 1.0).toFloat(); val y = foot * (0.665f - 0.16f * up)
                val x = if (earth) u * 214 else u * (if (skin.design == Design.SAAYA) 292 else 266); val size = 88.dp
                if (earth) { Image(image, "The moon as it will look", Modifier.offset(x = x - size / 2, y = y - size / 2).size(size)) }
                if (earth) Text(fists(e.moonAltitude), Modifier.offset(x = x + 54.dp, y = y - 26.dp).width((412 * u.value - x.value - 54 - 12).coerceIn(80f, 118f).dp), style = type.labelMedium.lifted(), color = skin.ink)
                else Text(fists(e.moonAltitude), Modifier.offset(y = foot * hang + (if (skin.design == Design.SAAYA) 126.dp else 94.dp)).fillMaxWidth().padding(horizontal = 24.dp), style = type.labelMedium.lifted(), color = skin.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            Column(Modifier.fillMaxWidth().padding(top = top, start = 22.dp, end = 16.dp)) {
                TopLine {
                    Text("${m.name} moon", Modifier.weight(1f), style = type.titleMedium.lifted(), color = skin.ink)
                    if (onBefore != null) GlassButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Month before", onClick = onBefore)
                    if (onAfter != null) GlassButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Month after", onClick = onAfter)
                }
                if (e != null) {
                    val day = e.date.format(pattern("EEEE"))
                    Fit(Modifier.padding(top = 8.dp)) { Text(
                        if (clear && e.bestTime != null && e.zone.withAid) "Look ${broad(e.moonAzimuth)} on\n$day, ${clock(e.bestTime, s)}" else "No moon to see\non $day",
                        style = type.displaySmall.lifted(), color = skin.ink, softWrap = false,
                    ) }
                    Note(
                        when (e.zone) {
                            Crescent.Zone.A -> "You should see it by eye if the sky is clear"; Crescent.Zone.B -> "You may see it by eye if the sky is very clear"
                            Crescent.Zone.C -> "Only a telescope could find it"; else -> "It is too close to the sun, even for a telescope"
                        }, Modifier.padding(top = 6.dp, end = 12.dp),
                    )
                    val h = m.headline; val away = ChronoUnit.DAYS.between(today, h.date)
                    Text(
                        "${h.title}: ${h.date.format(pattern("EEEE d MMMM"))}, " + when { away > 1 -> "in $away days"; away == 1L -> "tomorrow"; away == 0L -> "today"; else -> "${-away} days ago" },
                        Modifier.padding(top = 10.dp, end = 12.dp), style = type.titleMedium.lifted(), color = skin.accent,
                    )
                }
            }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                evenings.forEachIndexed { i, d ->
                    val on = i == picked; val z = here.getOrNull(i)?.zone; val shape = RoundedCornerShape(20.dp)
                    Column(
                        Modifier.weight(1f).clip(shape).background(if (on) skin.on else skin.sheet.copy(alpha = 0.92f)).border(1.dp, if (on) Color.Transparent else skin.rim, shape)
                            .clickable(role = Role.Tab) { onPick(i) }.semantics { selected = on }.padding(horizontal = 11.dp, vertical = 10.dp),
                    ) {
                        Fit { Text(d.format(shortDay), style = type.titleSmall, color = if (on) skin.onInk else skin.ink, maxLines = 1, softWrap = false) }
                        Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(11.dp).background(if (on && z != null) skin.sheet else Color.Transparent, CircleShape).padding(1.5.dp).background(z?.let { bandColor(it) } ?: Color.Transparent, CircleShape))
                            Fit(Modifier.padding(start = 5.dp)) { Text(if (z == null) " " else if (z == Crescent.Zone.B) "If very clear" else bandName(z), style = type.labelSmall, color = if (on) skin.onInk else skin.soft, maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }
    }
    if (clear && e != null) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("Sunset" to clock(e.sunset!!, s), "Best time" to (e.bestTime?.let { clock(it, s) } ?: "–"), "Moon sets" to clock(e.sunset.plusMinutes(Math.round(e.lagMinutes)), s), "Height" to String.format(Locale.ENGLISH, "%.1f°", e.moonAltitude)).forEach { (name, v) ->
            Column { Text(name, style = type.bodySmall.lifted(), color = skin.soft); Text(v, style = type.titleSmall.lifted(), color = skin.ink) }
        }
    }
}

/** Cuts a tall picture so that [part] of what is lost comes off its top. */
private fun lift(part: Float) = Alignment { size, space, _ -> IntOffset((space.width - size.width) / 2, ((space.height - size.height) * part).toInt()) }

/** The side of the sky in one word. */
private fun broad(az: Double) = listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")[((az + 22.5) / 45).toInt() % 8]

/** A height in the sky that needs no instrument: a fist at the end of a straight arm covers about ten degrees. */
private fun fists(degrees: Double): String {
    val n = degrees / 10
    return (when {
        n < 0.35 -> "Two fingers"; n < 0.65 -> "Half a fist"; n < 0.95 -> "Just under a fist"; n < 1.2 -> "One fist"; n < 1.75 -> "A fist and a half"; n < 2.4 -> "Two fists"; else -> "${Math.round(n)} fists"
    }) + " above the horizon, arm stretched"
}

/** The answer first: which day, how far off, and when to go outside. */
@Composable
private fun MonthHero(m: IslamicMonth, today: LocalDate, disc: Bitmap?) {
    val day = m.headline
    val away = ChronoUnit.DAYS.between(today, day.date)
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${day.hijriDay} ${m.name} ${m.year} AH, month ${m.month} of 12", style = MaterialTheme.typography.bodyMedium, color = LocalScene.current.soft)
                Whole(Modifier.padding(end = 12.dp)) { Text(day.title, style = MaterialTheme.typography.displaySmall, color = LocalScene.current.ink) }
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        away > 1 -> "in $away days"
                        away == 1L -> "tomorrow"
                        away == 0L -> "today"
                        else -> "${-away} days ago"
                    },
                    style = MaterialTheme.typography.titleMedium, color = LocalScene.current.accent,
                )
            }
            Box(Modifier.size(112.dp)) {
                Crossfade(disc, animationSpec = tween(500), label = "moon") { b ->
                    if (b != null) Image(b.asImageBitmap(), "The moon as it will look that evening", Modifier.size(112.dp))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(day.date.format(longDay), style = MaterialTheme.typography.titleLarge, color = LocalScene.current.ink)
        Text(
            if (m.shift == 0) "Expected, until your local committee announces it" else "Set by you, ${dayCount(m.shift)} from the calculation",
            style = MaterialTheme.typography.bodyMedium, color = LocalScene.current.soft,
        )
    }
}

/** From the new moon to the first day, and how sure each evening is. */
@Composable
private fun MonthSteps(s: Settings, m: IslamicMonth, today: LocalDate) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)) {
        val steps = m.steps(s)
        steps.forEachIndexed { i, step ->
            StepLine(step, s, first = i == 0, last = i == steps.lastIndex, past = step.at.toLocalDate().isBefore(today))
        }
        if (m.shift == 0) certainty(m, s)?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, Modifier.even(), style = MaterialTheme.typography.bodyMedium, color = LocalScene.current.ink)
        }
    }
}

/** One stop on the way from new moon to the day itself, joined to its neighbours by a line. */
@Composable
private fun StepLine(step: MonthStep, s: Settings, first: Boolean, last: Boolean, past: Boolean) {
    val scene = LocalScene.current
    Row(
        Modifier.fillMaxWidth().drawBehind {
            val x = 5.dp.toPx(); val y = size.height / 2
            val line = scene.ink.copy(alpha = 0.25f)
            if (!first) drawLine(line, Offset(x, 0f), Offset(x, y - x), 1.5.dp.toPx())
            if (!last) drawLine(line, Offset(x, y + x), Offset(x, size.height), 1.5.dp.toPx())
            drawCircle(if (past) scene.soft.copy(alpha = 0.5f) else scene.accent, 4.dp.toPx(), Offset(x, y))
        }.padding(start = 22.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(step.label, style = MaterialTheme.typography.bodyMedium, color = LocalScene.current.soft, modifier = Modifier.weight(1f))
        Text(
            step.at.format(shortDay) + if (step.timed) ", ${clock(step.at, s)}" else "",
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = LocalScene.current.ink,
        )
    }
}

/** The whole Islamic year at once, in order, with the month that is running marked. */
@Composable
private fun YearCard(
    year: Int, months: List<IslamicMonth>, selected: IslamicMonth, running: IslamicMonth, over: LocalDate,
    onYear: (Int) -> Unit, onToday: () -> Unit, onPick: (IslamicMonth) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val rule = scheme.outlineVariant
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Islamic year $year AH", Modifier.even(), style = MaterialTheme.typography.titleLarge)
                val ready = months.takeIf { it.size == 12 && it.first().year == year }
                Text(
                    if (ready == null) " " else "${ready.first().start.format(tinyDay)} to ${ready.last().let { it.start.plusDays(it.days - 1L) }.format(tinyDay)}",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                )
            }
            val away = year != running.year || selected.month != running.month || selected.year != running.year
            FilledTonalButton(onClick = onToday, enabled = away, contentPadding = PaddingValues(horizontal = 16.dp)) { Text("Today") }
            IconButton(enabled = year > running.year - 1, onClick = { onYear(year - 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Year ${year - 1}") }
            IconButton(enabled = year < running.year + 5, onClick = { onYear(year + 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Year ${year + 1}") }
        }
        // Twelve blank places hold the height while a year is worked out. The longest name decides the size of all twelve, and
        // letters too large for three in a row stand two in a row.
        val named = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, letterSpacing = 0.sp); val measurer = rememberTextMeasurer()
        androidx.compose.foundation.layout.BoxWithConstraints {
            val longest = HijriCalendar.names.maxOf { measurer.measure(it, named, softWrap = false).size.width }
            val wide = constraints.maxWidth; val sides = with(androidx.compose.ui.platform.LocalDensity.current) { 18.dp.toPx() }
            fun share(n: Int) = (wide / n - sides) / longest
            val across = if (share(3) > 0.86f) 3 else 2; val face = named.copy(fontSize = named.fontSize * share(across).coerceAtMost(1f))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { (0 until 12).chunked(across).forEach { row ->
            Row(Modifier.drawBehind { drawLine(rule, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { i ->
                    val m = months.getOrNull(i)
                    val on = m != null && m.month == selected.month && m.year == selected.year
                    val now = m != null && m.month == running.month && m.year == running.year
                    val text = if (on) scheme.onPrimary else scheme.onSurface
                    Column(
                        Modifier.weight(1f).alpha(if (m != null && !on && m.start.plusDays(m.days.toLong()) <= over) 0.42f else 1f).clip(RoundedCornerShape(6.dp))
                            .background(if (on) scheme.primary else Color.Transparent)
                            .border(2.dp, if (now) JantriGold else Color.Transparent, RoundedCornerShape(6.dp))
                            .clickable(enabled = m != null, role = Role.Button) { m?.let(onPick) }
                            .semantics { this.selected = on }
                            .padding(horizontal = 7.dp, vertical = 7.dp),
                    ) {
                        Row {
                            Text("${i + 1}", style = MaterialTheme.typography.bodySmall, color = text.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
                            if (now) Text("Now", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (on) scheme.onPrimary else scheme.primary)
                        }
                        Text(HijriCalendar.names[i], maxLines = 1, softWrap = false, color = text, style = face)
                        Text(m?.start?.format(tinyDay) ?: " ", style = MaterialTheme.typography.bodySmall, maxLines = 1, color = text.copy(alpha = 0.75f))
                    }
                }
            }
        } } }
        Text(
            "Muharram is the 1st month and Dhul Hijjah the 12th. Dates are each month's first day. Tap one for its moon.",
            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
        )
    }
}

/** What is certain and what is left to the sky, in one or two sentences. */
private fun certainty(m: IslamicMonth, s: Settings): String? {
    if (s.monthRule == MonthRule.UMM_AL_QURA) return "From the printed Saudi calendar, which does not wait for a sighting."
    val seen = m.sighting ?: return null
    val earlier = m.before
    val sure = when (earlier?.zone) {
        Crescent.Zone.D, Crescent.Zone.NONE ->
            "On ${earlier.date.format(shortDay)} the moon cannot be seen from ${s.placeName}, even with a telescope. "
        Crescent.Zone.C -> "On ${earlier.date.format(shortDay)} only a telescope could find it from ${s.placeName}. "
        else -> ""
    }
    val then = when (seen.zone) {
        Crescent.Zone.A -> "On ${seen.date.format(shortDay)} it should be easy to see if the sky is clear."
        Crescent.Zone.B -> "On ${seen.date.format(shortDay)} it needs a very clear sky, so the month could begin a day later."
        else -> "On ${seen.date.format(shortDay)} it needs a telescope, so many places may begin a day later."
    }
    return sure + then
}

@Composable
private fun MapCard(
    context: Context, s: Settings, m: IslamicMonth, evenings: List<LocalDate>,
    here: List<Crescent.Evening>, picked: Int, between: @Composable () -> Unit, onPick: (Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val earth by produceState<Bitmap?>(null) {
        value = withContext(Dispatchers.IO) { MoonRender.earth(context.resources) }
    }
    val maps by produceState<List<NightMap>>(emptyList(), evenings) {
        value = emptyList()
        for (d in evenings) {
            val next = withContext(Dispatchers.Default) {
                val sky = EveningSky(d)
                val field = sky.field()
                NightMap(sky, MoonRender.bands(field, 1080), shares(field))
            }
            value = value + next
        }
    }
    var spot by remember { mutableStateOf<Offset?>(null) }
    val map = maps.getOrNull(picked)

    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)) {
            Text("Where the moon can be seen", style = MaterialTheme.typography.titleLarge, color = LocalScene.current.ink)
            Text("Three evenings around the new moon, at each place's own sunset", Modifier.even(), style = MaterialTheme.typography.bodyMedium, color = LocalScene.current.soft)
        }
        WorldMap(
            earth = earth, bands = map?.bands,
            home = MapPlace(s.placeName.substringBefore(','), s.lat, s.lng), picked = spot,
            description = "World map of crescent visibility on ${evenings[picked].format(longDay)}",
            onPick = { lat, lng -> spot = Offset(lng.toFloat(), lat.toFloat()) },
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            evenings.forEachIndexed { i, d ->
                EveningTab(i, d, here.getOrNull(i), earth, maps.getOrNull(i)?.bands, i == picked, Modifier.weight(1f)) { onPick(i) }
            }
        }
        between()
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            val sharesNow = map?.shares
            LegendRow(Crescent.Zone.A, "Naked eye", "Easy to see in a clear sky", sharesNow)
            LegendRow(Crescent.Zone.B, "Eye, if very clear", "Find it with binoculars first", sharesNow)
            LegendRow(Crescent.Zone.C, "Telescope only", "Not by eye", sharesNow)
            LegendRow(Crescent.Zone.D, "Not visible", "Not even with a telescope", sharesNow)
            Spacer(Modifier.height(8.dp))
            AnimatedContent(spot to map, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "spot") { (at, on) ->
                Text(
                    if (at == null || on == null) "Tap anywhere on the map for that place. Pinch or double tap to zoom."
                    else {
                        val p = on.sky.point(at.y.toDouble(), at.x.toDouble())
                        val where = nearest(at) ?: coordinates(at)
                        if (p == null) "$where: the sun does not set that day."
                        else "$where: ${bandName(p.zone).lowercase()}" +
                            if (p.lagHours > 0 && p.ageHours > 0) ", moon sets ${Math.round(p.lagHours * 60)} min after the sun" else ""
                    },
                    style = MaterialTheme.typography.bodyMedium, color = LocalScene.current.ink,
                )
            }
            Text(
                "Calculated from the positions of the sun and moon with the Odeh criterion. Cloud, dust and haze can still hide it.",
                style = MaterialTheme.typography.bodySmall, color = LocalScene.current.soft, modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(
                enabled = earth != null && map != null,
                onClick = {
                    val e = earth; val b = map
                    if (e != null && b != null) scope.launch {
                        runCatching { shareMap(context, e, b.bands, m, evenings[picked]) }
                    }
                },
                modifier = Modifier.padding(vertical = 4.dp), contentPadding = PaddingValues(0.dp),
            ) { Text("Share this map", color = LocalScene.current.accent) }
        }
    }
}

@Composable
private fun EveningTab(
    index: Int, date: LocalDate, local: Crescent.Evening?, earth: Bitmap?, bands: Bitmap?,
    selected: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) LocalScene.current.chipOn else LocalScene.current.chip)
            .border(1.5.dp, if (selected) LocalScene.current.accent else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected },
    ) {
        if (earth != null) Box(Modifier.fillMaxWidth().aspectRatio(MAP_ASPECT)) {
            for (b in listOf(earth, bands)) if (b != null) {
                Image(remember(b) { b.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            }
        }
        Column(Modifier.padding(10.dp)) {
            Text("Evening ${index + 1}", style = MaterialTheme.typography.labelSmall, color = LocalScene.current.soft)
            Fit { Text(date.format(shortDay), style = MaterialTheme.typography.titleMedium, color = LocalScene.current.ink, maxLines = 1, softWrap = false) }
            if (local != null) Text(
                bandName(local.zone), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                color = bandInk(local.zone), minLines = 2,
            )
        }
    }
}

@Composable
private fun LegendRow(zone: Crescent.Zone, title: String, detail: String, shares: Map<Crescent.Zone, Double>?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(16.dp).clip(RoundedCornerShape(3.dp))
                .background(if (zone == Crescent.Zone.D) Color(0xFF1B2538) else bandColor(zone))
                .border(1.dp, LocalScene.current.soft.copy(alpha = 0.5f), RoundedCornerShape(3.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = LocalScene.current.ink)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = LocalScene.current.soft)
        }
        if (shares != null) {
            val pct = shares[zone] ?: 0.0
            Text(
                if (pct > 0 && pct < 1) "<1%" else "${Math.round(pct)}%",
                style = MaterialTheme.typography.titleMedium, color = LocalScene.current.ink,
            )
        }
    }
}

/** The western sky from the user's own place: which way to face and how high to look. */
@Composable
private fun SkyCard(s: Settings, e: Crescent.Evening, disc: Bitmap?) {
    SectionCard(title = "From ${s.placeName}") {
        Text("${bandName(e.zone)} on ${e.date.format(shortDay)}", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text(advice(e, s), Modifier.even(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val sunset = e.sunset
        if (sunset == null || e.moonSetsFirst || e.moonAltitude <= 0) return@SectionCard
        Spacer(Modifier.height(14.dp))
        SkyView(e, disc)
        Spacer(Modifier.height(12.dp))
        Stat("Sunset", clock(sunset, s))
        e.bestTime?.let { Stat("Best time to look", clock(it, s)) }
        Stat("Moon sets", clock(sunset.plusMinutes(Math.round(e.lagMinutes)), s))
        Stat("Height at sunset", String.format(Locale.ENGLISH, "%.1f°", e.moonAltitude))
        Stat("Direction", "${compass(e.moonAzimuth)}, ${Math.round(e.moonAzimuth)}°")
        Stat("Age of the moon", String.format(Locale.ENGLISH, "%.0f hours", e.ageHours))
        Stat("Lit", String.format(Locale.ENGLISH, "%.1f%%", e.illumination * 100))
    }
}

@Composable
private fun SkyView(e: Crescent.Evening, disc: Bitmap?) {
    val scene = LocalScene.current
    val measurer = rememberTextMeasurer()
    val top = max(20.0, e.moonAltitude + 7)
    val span = max(36.0, abs(turn(e.sunAzimuth, e.moonAzimuth)) + 24)
    val mid = e.sunAzimuth + turn(e.sunAzimuth, e.moonAzimuth) / 2
    val image = remember(disc) { disc?.asImageBitmap() }
    Canvas(
        Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(16.dp)).semantics {
            contentDescription = "The moon is ${Math.round(e.moonAltitude)} degrees above the horizon to the ${compass(e.moonAzimuth)} at sunset"
        },
    ) {
        val ground = size.height * 0.86f
        fun x(az: Double) = (size.width * (0.5 + turn(mid, az) / span)).toFloat()
        fun y(alt: Double) = (ground * (1 - alt / top)).toFloat()
        drawRect(
            Brush.verticalGradient(
                *(if (scene.dark) arrayOf(0f to Color(0xFF14264A), 0.45f to Color(0xFF3F5A86), 0.72f to Color(0xFFB08A83), 0.90f to Color(0xFFE9A765), 1f to Color(0xFFF6C37A))
                else arrayOf(0f to Color(0xFFAFC6EC), 0.45f to Color(0xFFD3D6EC), 0.72f to Color(0xFFF6D3C4), 0.90f to Color(0xFFFFD09B), 1f to Color(0xFFFFDFA8))), endY = ground,
            ),
            size = Size(size.width, ground),
        )
        val sun = Offset(x(e.sunAzimuth), ground)
        clipRect(bottom = ground) {
            drawCircle(
                Brush.radialGradient(listOf(Color(0xB3FFE3A6), Color(0x00FFC46B)), sun, size.width * 0.42f),
                size.width * 0.42f, sun,
            )
        }
        val style = TextStyle(color = scene.ink.copy(alpha = 0.85f), fontSize = 11.sp)
        var alt = 5.0
        while (alt < top - 1) {
            drawLine(scene.ink.copy(alpha = 0.16f), Offset(0f, y(alt)), Offset(size.width, y(alt)), 1.dp.toPx())
            drawText(measurer.measure("${alt.toInt()}°", style), topLeft = Offset(8.dp.toPx(), y(alt) - 16.sp.toPx()))
            alt += if (top > 40) 10.0 else 5.0
        }
        drawRect(
            Brush.verticalGradient(if (scene.dark) listOf(Color(0xFF2A2224), Color(0xFF120F14)) else listOf(Color(0xFFB9C6B4), Color(0xFFD3DDCE)), ground, size.height),
            Offset(0f, ground), Size(size.width, size.height - ground),
        )
        for (az in listOf(225.0, 247.5, 270.0, 292.5, 315.0)) {
            if (abs(turn(mid, az)) > span / 2 - 2) continue
            val t = measurer.measure(compass(az), style.copy(fontWeight = FontWeight.SemiBold))
            drawText(t, topLeft = Offset(x(az) - t.size.width / 2f, ground + 6.dp.toPx()))
        }
        if (image != null) {
            val r = 25.dp.toPx()
            val c = Offset(x(e.moonAzimuth), y(e.moonAltitude))
            if (!scene.dark) drawCircle(Color(0xFF22304E), r, c)
            drawImage(
                image, dstOffset = IntOffset((c.x - r).toInt(), (c.y - r).toInt()),
                dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()),
            )
        }
    }
    Text(
        "The sky at sunset. The moon is drawn much larger than it looks.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun AdjustCard(s: Settings, m: IslamicMonth, onChange: (Settings) -> Unit) {
    SectionCard(
        title = "Announced on another day?",
        subtitle = "Move ${m.name} to the day your masjid announces." +
            if (m.month == 9) " The timetable and alerts move with it." else "",
    ) {
        Stepper(
            "First day", m.shift, { onChange(HijriCalendar.shifted(s, m.year, m.month, it)) },
            range = -HijriCalendar.MAX_SHIFT..HijriCalendar.MAX_SHIFT, suffix = if (abs(m.shift) == 1) "day" else "days",
        )
        Text(m.start.format(longDay), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun MonthsCard(s: Settings, list: List<IslamicMonth>, selected: IslamicMonth, today: LocalDate, onPick: (IslamicMonth) -> Unit) {
    SectionCard(
        title = "Every month of ${list.firstOrNull()?.year ?: ""} AH",
        subtitle = "Each one begins at maghrib on the evening its moon is seen. Tap a month to see its map.",
    ) {
        list.forEachIndexed { i, m ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            Column(
                Modifier
                    .fillMaxWidth()
                    .alpha(if (s.fadePast && m.start.plusDays(m.days.toLong()) <= today) 0.42f else 1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (m == selected) JantriGold.copy(alpha = 0.12f) else Color.Transparent)
                    .clickable { onPick(m) }
                    .padding(horizontal = 6.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Whole(Modifier.weight(1f).padding(end = 10.dp)) { Text("${m.month}. ${m.name}", style = MaterialTheme.typography.titleMedium) }
                    Text(m.start.format(midDay), style = MaterialTheme.typography.titleMedium, color = if (s.fadePast && m.start.plusDays(m.days.toLong()) <= today) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
                }
                Text(
                    (if (m.start.isAfter(today)) "Moon on ${m.lookOn.format(shortDay)}, begins ${PrayerComputer.fmt(m.opensAt, s.use24Hour)}" else if (m.start.plusDays(m.days.toLong()).isAfter(today)) "This month" else "Past") +
                        ", ${m.days} days" + if (m.shift != 0) ", moved ${dayCount(m.shift)}" else "",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                m.keyDays.filter { it.hijriDay > 1 || it.title.startsWith("Eid") }.forEach { k ->
                    Text(
                        "${k.title}: " + if (k.night) "night of ${k.date.minusDays(1).format(shortDay)}" else k.date.format(shortDay),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        Text(
            "Hajj and the Day of Arafah in Makkah follow the Saudi announcement, which can differ from your local date.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
internal fun RulesCard(s: Settings, onChange: (Settings) -> Unit) {
    SectionCard(title = "How a month is decided", subtitle = "Communities differ. Choose the one yours follows.") {
        MonthRule.entries.forEach { r ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.RadioButton) { onChange(s.copy(monthRule = r)) }.padding(vertical = 8.dp),
            ) {
                androidx.compose.material3.RadioButton(selected = s.monthRule == r, onClick = null)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(r.label, style = MaterialTheme.typography.bodyLarge)
                    Text(r.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun advice(e: Crescent.Evening, s: Settings): String = when {
    e.sunset == null -> "The sun does not set here that day, so there is no evening to look in."
    e.conjunctionAfterSunset -> "The new moon comes after sunset, so there is no crescent yet."
    e.moonSetsFirst -> "The moon goes down before the sun, so there is nothing to look for."
    e.zone == Crescent.Zone.A -> "Face ${compass(e.moonAzimuth)} from about ${clock(e.bestTime!!, s)}. With a clear horizon you should find it without help."
    e.zone == Crescent.Zone.B -> "Face ${compass(e.moonAzimuth)} around ${clock(e.bestTime!!, s)}. Find it with binoculars first, then try by eye."
    e.zone == Crescent.Zone.C -> "Only a telescope or good binoculars could find it, low in the ${compass(e.moonAzimuth)} around ${clock(e.bestTime!!, s)}."
    else -> "The moon is too close to the sun. No one here can see it, even with a telescope."
}

private fun clock(t: ZonedDateTime, s: Settings) = PrayerComputer.fmt(t.plusSeconds(30).let { it.hour * 60 + it.minute }, s.use24Hour)
private fun dayCount(n: Int) = "${if (n > 0) "+" else ""}$n ${if (abs(n) == 1) "day" else "days"}"
private fun turn(from: Double, to: Double): Double = ((to - from + 540) % 360) - 180

private fun compass(az: Double): String {
    val names = listOf(
        "north", "north-northeast", "northeast", "east-northeast", "east", "east-southeast", "southeast", "south-southeast",
        "south", "south-southwest", "southwest", "west-southwest", "west", "west-northwest", "northwest", "north-northwest",
    )
    return names[(Math.round(az / 22.5).toInt() % 16 + 16) % 16]
}

private fun nearest(at: Offset): String? = worldPlaces.minByOrNull { gap(it, at) }?.takeIf { gap(it, at) < 3.5 }?.let { "Near ${it.name}" }
private fun gap(p: MapPlace, at: Offset) = kotlin.math.hypot(p.lat - at.y, p.lng - at.x)
private fun coordinates(at: Offset) = String.format(
    Locale.ENGLISH, "%.0f°%s, %.0f°%s", abs(at.y), if (at.y < 0) "S" else "N", abs(at.x), if (at.x < 0) "W" else "E",
)

/** A single picture with the date and key on it, so it still makes sense once forwarded. */
private suspend fun shareMap(context: Context, earth: Bitmap, bands: Bitmap, m: IslamicMonth, date: LocalDate) {
    val file = withContext(Dispatchers.IO) {
        val w = 1600; val h = (w / MAP_ASPECT).toInt(); val head = 150; val foot = 130
        val out = Bitmap.createBitmap(w, head + h + foot, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        c.drawColor(0xFF070D1A.toInt())
        val smooth = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        val box = android.graphics.Rect(0, head, w, head + h)
        c.drawBitmap(earth, null, box, smooth); c.drawBitmap(bands, null, box, smooth)
        fun text(t: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false) = c.drawText(
            t, x, y,
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; isFakeBoldText = bold },
        )
        text("${m.name} ${m.year}: moon on the evening of ${date.format(longDay)}", 40f, 66f, 44f, -1, true)
        text("Calculated visibility at each place's own sunset. Not an announcement.", 40f, 118f, 30f, 0xFFAEBBCB.toInt())
        var x = 40f
        for (z in listOf(Crescent.Zone.A, Crescent.Zone.B, Crescent.Zone.C, Crescent.Zone.D)) {
            val y = head + h + 48f
            val fill = android.graphics.Paint().apply {
                color = when (z) { Crescent.Zone.A -> MoonRender.EYE; Crescent.Zone.B -> MoonRender.CLEAR; Crescent.Zone.C -> MoonRender.AID; else -> 0xFF35425A.toInt() }
            }
            c.drawRect(x, y - 24, x + 28, y + 4, fill)
            text(bandName(z), x + 42, y, 30f, -1)
            x += 380f
        }
        text("Jantri, Odeh criterion. Earth: NASA Blue Marble", 40f, head + h + 104f, 26f, 0xFFAEBBCB.toInt())
        File(context.cacheDir, "share").apply { mkdirs() }.resolve("moon-$date.jpg").also { f ->
            f.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "Share moon map"))
}
