package com.anaskhan.jantri.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.print.Ink
import com.anaskhan.jantri.print.PageArt
import com.anaskhan.jantri.print.Paper
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.print.PrintData
import com.anaskhan.jantri.print.SheetLook
import com.anaskhan.jantri.print.PrintJob
import com.anaskhan.jantri.print.PrintPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/** Opens the print page; set once at the top of the app. */
val LocalPrint = staticCompositionLocalOf { {} }

/** The file being made. It outlives the page, so turning the phone does not stop it. */
private object Saving {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    var done by mutableFloatStateOf(-1f)
    var saved by mutableStateOf<Uri?>(null)
    var problem by mutableStateOf<String?>(null)

    fun start(context: Context, name: String, paper: Paper, bleed: Double, pages: List<PrintPage>) {
        done = 0f; saved = null; problem = null
        job = scope.launch {
            try { saved = PrintJob.save(context.applicationContext, name, paper, bleed, pages, PageArt(context.applicationContext)) { done = it } }
            catch (e: CancellationException) { throw e }
            catch (e: Throwable) { problem = "The PDF could not be saved. Check that the phone has space, then try again." }
            finally { done = -1f }
        }
    }
    fun stop() { job?.cancel() }
    fun clear() { saved = null; problem = null }
}

private val MIXED = SheetLook.entries.size

private fun styleFor(d: Design) = when (d) { Design.ZAMEEN -> SheetLook.ZAMEEN; Design.TASBIH -> SheetLook.TASBIH; Design.ZEENA -> SheetLook.ZEENA; Design.SAAYA -> SheetLook.KHAJOOR; Design.SAAHUL -> SheetLook.NAAM }

/** What the sheet of buttons shows besides its first page. */
private enum class Ask { NONE, STYLE, PAPER, EDGE, MONTHS }

/** A page that is on the wall: its picture, its shape, and which one it is. */
private class Hung(val picture: ImageBitmap, val tall: Float, val key: List<Any>)

/** The room the wall keeps free, worked out as the page is laid out and read as it is drawn. */
private class Free { var at by mutableStateOf(Rect.Zero) }

/**
 * What to print, and in what style. The sheet hangs on the design's own wall and is printed there. It is always whole and in
 * sight: nothing on this page scrolls it away, and every choice is made on the sheet of buttons under it, which keeps its height.
 */
@Composable
fun PrintScreen(settings: Settings, onClose: () -> Unit, top: Dp = 0.dp, today: LocalDate = LocalDate.now(settings.zone), first: Int = 0) = PrintRoom(settings, onClose, top, today, first)

/** The page itself. Tests can hold a printing still at [show], and open one of the choices with [ask]. */
@Composable
internal fun PrintRoom(settings: Settings, onClose: () -> Unit, top: Dp, today: LocalDate, first: Int, show: Press? = null, ask: Int = 0) {
    val context = LocalContext.current; val skin = LocalSkin.current; val page = page()
    val now = remember(settings) { HijriCalendar.current(settings, today) }
    var what by rememberSaveable { mutableIntStateOf(first) }
    var english by rememberSaveable { mutableStateOf(false) }
    var paperAt by rememberSaveable { mutableIntStateOf(1) }
    var fastYear by rememberSaveable { mutableIntStateOf(Ramadan.monthOf(today, settings).year) }
    var hijriYear by rememberSaveable { mutableIntStateOf(now.first) }
    var hijriMonth by rememberSaveable { mutableIntStateOf(now.second) }
    // Late in a year it is next year's sheets that people print.
    var year by rememberSaveable { mutableIntStateOf(if (today.monthValue > 10) today.year + 1 else today.year) }
    var month by rememberSaveable { mutableIntStateOf(if (today.monthValue > 10) 1 else today.monthValue) }
    // It opens on the style that belongs to the app's own design.
    var look by rememberSaveable { mutableIntStateOf(styleFor(skin.design).ordinal) }
    var bleed by rememberSaveable { mutableStateOf(false) }
    var open by rememberSaveable { mutableIntStateOf(ask) }

    val edge = if (bleed) 3.0 else 0.0
    val paper = Paper.entries[paperAt]; val fast = what == 0; val whole = what == 2
    val y = if (fast) fastYear else if (english) year else hijriYear; val m = if (fast) 9 else if (english) month else hijriMonth; val inEnglish = english && !fast
    fun styleOf(m: Int, look: Int) = SheetLook.entries[if (look == MIXED) (m - 1) % MIXED else look]
    fun sheet(m: Int, style: SheetLook = styleOf(m, look)) = PrintPage(style) { if (inEnglish) PrintData.english(YearMonth.of(y, m), settings) else PrintData.islamic(y, m, settings) }
    fun turn(by: Int) {
        if (fast) { fastYear += by; return }
        val at = m - 1 + by; val over = if (whole) 0 else Math.floorDiv(at, 12)
        if (english) { month = at.mod(12) + 1; year += over } else { hijriMonth = at.mod(12) + 1; hijriYear += over }
    }
    fun nameOf(m: Int) = if (inEnglish) YearMonth.of(y, m).month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) else HijriCalendar.names[m - 1]
    val name = nameOf(m); val back = if (inEnglish) y > 1940 else y > 1360; val on = if (inEnglish) y < 2075 else y < 1500
    if (fast && look == MIXED) look = styleFor(skin.design).ordinal
    if (fast && open == Ask.MONTHS.ordinal) open = 0

    // The file is often ready before the eye has seen the sheet printed, so the wall follows it at a walking pace.
    val still = LocalStill.current || remember { !android.animation.ValueAnimator.areAnimatorsEnabled() }; val ready = remember { Animatable(0f) }; val part = remember { Animatable(0f) }; var all by remember { mutableIntStateOf(1) }
    val making = Saving.done >= 0; var onWall by remember { mutableStateOf(false) }; var hurry by remember { mutableStateOf(false) }; val play = LocalPlay.current
    LaunchedEffect(making) {
        if (making && !onWall) { onWall = true; hurry = false; open = 0; all = if (whole) 12 else 1; part.snapTo(0f); if (still) ready.snapTo(1f) else ready.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
        if (!onWall) return@LaunchedEffect
        val full = if (still) 1f else if (all > 1) 15_000f else 4_200f; var last = withFrameNanos { it }; var heard = 0
        while (part.value < 1f) {
            val t = withFrameNanos { it }; val step = ((t - last) / 1e6f).coerceIn(0f, 60f) / (if (hurry) 350f else full); last = t
            // With animations off nothing moves over the sheet: it stays blank until it is printed.
            val goal = if (Saving.done >= 0) (if (still) 0f else Saving.done) else if (Saving.saved != null) 1f else break
            part.snapTo((part.value + (goal - part.value).coerceIn(0f, if (still) 1f else step)).let { if (it > 0.9995f) 1f else it })
            val stage = (part.value * all * 4).toInt(); if (stage > heard) { heard = stage; if (skin.design == Design.ZEENA && stage % 4 != 0) play.hit(Sfx.BALL, 0.45f) }
        }
        if (Saving.done >= 0) return@LaunchedEffect
        if (part.value >= 1f) when (skin.design) { Design.TASBIH -> play.hit(Sfx.BEADS, 0.6f); Design.SAAHUL -> play.hit(Sfx.CLAY, 0.6f); else -> Unit }
        if (still) ready.snapTo(0f) else ready.animateTo(0f, tween(620, easing = FastOutSlowInEasing))
        part.snapTo(0f); onWall = false
    }
    // While a year is printed its pages hang there one after another.
    val leaf = if (onWall && all > 1) (part.value * all).toInt().coerceIn(0, all - 1) else -1
    val shownMonth = if (leaf >= 0 && ready.value >= 1f) leaf + 1 else m
    fun press(): Press = show ?: if (!onWall) Press(1f, 0f) else Press(if (all > 1) (part.value * all).let { if (part.value >= 1f) 1f else it - it.toInt() } else part.value, ready.value)

    val key = listOf<Any>(inEnglish, y, shownMonth, settings, paper, look, edge); val ink = remember { Ink(context) }; val wide = with(LocalDensity.current) { (300.dp.toPx()).roundToInt().coerceIn(600, 1100) }
    val hung by produceState<Hung?>(null, key, wide) {
        val p = sheet(shownMonth)
        value = withContext(Dispatchers.Default) { PrintJob.preview(context, p, paper, PageArt(context), ink, wide, edge) }.let { Hung(it.asImageBitmap(), it.height / it.width.toFloat(), key) }
    }
    val tall = hung?.tall ?: ((paper.height + edge * 2) / (paper.width + edge * 2)).toFloat()

    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val room = remember { Free() }; val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Wide windows put the buttons beside the wall. On small ones the month's arrows move onto the wall, and the sheet of buttons gets lower.
        val beside = maxWidth > maxHeight; val short = !beside && maxHeight - top - page.bar < 560.dp + 190.dp * (scale - 1f).coerceAtLeast(0f); val side = if (short) 48.dp else 0.dp
        val design = skin.design
        PrintWall(
            // A page of the year that is not drawn yet is still blank.
            hung?.takeIf { leaf < 0 || ready.value < 1f || it.key == key }?.picture,
            { hang(design, room.at, tall) }, ::press, "The printed page, $name $y", swipe = if (onWall || making) Modifier else Modifier.turns(back, on) { turn(it) },
        )
        Layout(content = {
            Box {
                if (!short) PageTitle("Print a jantri", onClose)
                else TopLine {
                    IconButton(onClick = onClose, Modifier.offset(x = (-8).dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = skin.ink) }
                    Fit(Modifier.weight(1f)) { Text("$name $y", style = MaterialTheme.typography.headlineMedium.lifted(), color = skin.ink, maxLines = 1, softWrap = false) }
                }
            }
            // On a small screen very large letters stop a little sooner here, so that the page on the wall keeps its room.
            CompositionLocalProvider(LocalDensity provides if (short && scale > 1.2f) Density(LocalDensity.current.density, 1.2f) else LocalDensity.current) { Buttons(scroll = true) {
                val chosen = Ask.entries[open]
                if (chosen != Ask.NONE) Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { open = 0 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back to the choices") }
                    Text(when (chosen) { Ask.STYLE -> "Style"; Ask.PAPER -> "Paper"; Ask.EDGE -> "Extra edge"; else -> if (whole) "Months and year" else "Months" }, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Spacer(Modifier.width(48.dp))
                } else if (!short) Turner("$name $y", if (fast) "Ramadan before" else "Previous month", if (fast) "Next Ramadan" else "Next month", back, on) { turn(it) }
                SameHeight(chosen != Ask.NONE, first = {
                    Column {
                        Choice(listOf("Ramadan", "One month", "Whole year"), what, Modifier.fillMaxWidth()) { what = it }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Fact("Style", if (look == MIXED) "Mixed" else SheetLook.entries[look].label, Modifier.weight(1f)) { open = Ask.STYLE.ordinal }
                            Fact("Paper", if (fast) "${paper.label}, ${paper.note.replace("inches", "in")}" else paper.label, Modifier.weight(if (fast) 1.45f else 0.8f)) { open = Ask.PAPER.ordinal }
                            Fact(if (fast) "Extra edge" else "Edge", if (bleed) "3 mm" else "None", Modifier.weight(if (fast) 1f else 0.85f)) { open = Ask.EDGE.ordinal }
                            if (!fast) Fact(if (whole) "Year" else "Months", if (whole) "$y" else if (english) "English" else "Islamic", Modifier.weight(1f)) { open = Ask.MONTHS.ordinal }
                        }
                    }
                }) {
                    when (chosen) {
                        Ask.STYLE -> Styles(look, !fast, listOf(inEnglish, y, m, settings, paper), { style -> PrintJob.preview(context, sheet(m, style), paper, PageArt(context), ink, 180, 0.0) }, (paper.height / paper.width).toFloat()) { look = it }
                        Ask.PAPER -> Papers(paperAt) { paperAt = it }
                        Ask.EDGE -> ToggleRow("Extra edge for a print shop", if (bleed) "The PDF is ${paper.size(edge)}. They cut it to ${paper.size(0.0)} along the dashed line." else "Adds 3 mm on every side, to be cut away", bleed) { bleed = it }
                        Ask.MONTHS -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Choice(listOf("Islamic months", "English months"), if (english) 1 else 0, Modifier.fillMaxWidth()) { english = it == 1 }
                            if (whole) Turner("$y", "Year before", "Year after", back, on) { if (english) year += it else hijriYear += it }
                        }
                        Ask.NONE -> Unit
                    }
                }
                Spacer(Modifier.height(if (short) 9.dp else 12.dp))
                Button(onClick = {
                    val pages = if (whole) (1..12).map { sheet(it) } else listOf(sheet(m)); val file = if (whole) "Jantri $y" else "Jantri $name $y"
                    Saving.start(context, "$file ${paper.label}.pdf", paper, edge, pages)
                }, modifier = Modifier.fillMaxWidth().heightIn(min = if (short) 48.dp else 54.dp)) { Icon(Icons.Filled.Print, null, Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)); Text(if (whole) "Print all twelve as a PDF" else "Print as a PDF", style = MaterialTheme.typography.titleMedium) }
            } }
            // While it prints, and once it has, a smaller sheet lies in the same place.
            val busy = show != null || making || onWall; val saved = Saving.saved; val problem = Saving.problem
            if (busy || saved != null || problem != null) Buttons(scroll = true) {
                if (busy) {
                    val far = show?.part ?: if (still) Saving.done.coerceAtLeast(0f) else part.value
                    Text("Printing", style = MaterialTheme.typography.titleLarge)
                    Text(if (all > 1) "${nameOf(leaf.coerceAtLeast(0) + 1)}, page ${leaf.coerceAtLeast(0) + 1} of 12" else "$name $y, ${paper.label}, ${paper.note}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Bar(far, Modifier.weight(1f))
                        Text("${(far * 100).toInt()}%", Modifier.padding(start = 14.dp).widthIn(min = 44.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
                    }
                    FilledTonalButton(onClick = { if (making) Saving.stop() else hurry = true }, enabled = !hurry, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = ButtonDefaults.filledTonalButtonColors(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)) { Text(if (making || show != null) "Stop" else "It is saved. Show it now", style = MaterialTheme.typography.titleSmall) }
                } else if (saved != null) {
                    val shared = saved.scheme == "content"
                    Text("Printed", style = MaterialTheme.typography.titleLarge)
                    Text(if (shared) "The PDF is in Downloads, full size and in CMYK. Ask your printer for one proof first." else "The PDF is in this app's own files.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    if (shared) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, saved).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share PDF")) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text("Share", style = MaterialTheme.typography.titleMedium) }
                        Button(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(saved, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) } }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text("Open", style = MaterialTheme.typography.titleMedium) }
                    }
                    TextButton(onClick = Saving::clear, modifier = Modifier.fillMaxWidth()) { Text("Print another", style = MaterialTheme.typography.titleSmall) }
                } else if (problem != null) {
                    Text("Not printed", style = MaterialTheme.typography.titleLarge); Text(problem, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = Saving::clear, modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 50.dp)) { Text("Back to the choices") }
                }
            } else Spacer(Modifier)
            if (short) { GlassButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, if (fast) "Ramadan before" else "Previous month", enabled = back && !busy) { turn(-1) }; GlassButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, if (fast) "Next Ramadan" else "Next month", enabled = on && !busy) { turn(1) } }
        }, modifier = Modifier.fillMaxSize()) { things, c ->
            // The wall goes to both edges. What is read or pressed stays clear of the phone's own buttons at a side.
            val l = sides.getLeft(this, layoutDirection); val w = c.maxWidth - sides.getRight(this, layoutDirection); val h = c.maxHeight; val pad = 12.dp.roundToPx(); val above = top.roundToPx(); val foot = h - page.bar.roundToPx() - 6.dp.roundToPx()
            val panelWide = if (beside) min((w - l) / 2, 420.dp.roundToPx()) else min(w - l - 2 * pad, 560.dp.roundToPx())
            val title = things[0].measure(Constraints(maxWidth = w - l - 2 * 16.dp.roundToPx()))
            val highest = (if (beside) foot - above - title.height else ((foot - above - title.height) * 0.68f).toInt()).coerceAtLeast(0)
            val loose = Constraints(minWidth = panelWide, maxWidth = panelWide, maxHeight = highest)
            val panel = things[1].measure(loose); val over = things[2].measure(loose); val arrows = things.drop(3).map { it.measure(Constraints()) }
            val head = above + title.height; val left = if (beside) w - panelWide - pad else 0
            // The room of the wall is the same whatever lies on the sheet of buttons, so the page on it never jumps.
            val at = if (beside) Rect(l.toFloat(), head.toFloat(), left.toFloat(), foot.toFloat()) else Rect(l + side.toPx(), head.toFloat(), w - side.toPx(), (foot - panel.height - 4.dp.roundToPx()).toFloat())
            if (room.at != at) room.at = at
            layout(c.maxWidth, h) {
                title.place(l + 16.dp.roundToPx(), above)
                val x = if (beside) left else l + (w - l - panelWide) / 2; fun low(p: Placeable) = if (beside) head + (foot - head - p.height) / 2 else foot - p.height
                if (over.height > 0) over.place(x, low(over)) else panel.place(x, low(panel))
                val mid = ((at.top + at.bottom) / 2).roundToInt(); arrows.forEachIndexed { i, a -> a.place(if (i == 0) l + 4.dp.roundToPx() else w - a.width - 4.dp.roundToPx(), mid - a.height / 2) }
            }
        }
    }
}

/** The sheet of buttons. If a small screen with large letters has no room for all of it, it scrolls by itself. */
@Composable
private fun Buttons(scroll: Boolean, content: @Composable ColumnScope.() -> Unit) = Panel(inside = 0.dp, gap = 0.dp) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), scroll).padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp), content = content)
}

/** The choices, or in their place and at their height what one of them asks. Nothing around it moves. */
@Composable
private fun SameHeight(other: Boolean, first: @Composable () -> Unit, second: @Composable () -> Unit) = Layout(content = { Box { first() }; Box(contentAlignment = Alignment.Center) { if (other) second() } }, modifier = Modifier.fillMaxWidth()) { (a, b), c ->
    val one = a.measure(c.copy(minHeight = 0)); val high = one.height; val two = b.measure(c.copy(minWidth = c.maxWidth, minHeight = high))
    layout(c.maxWidth, maxOf(high, if (other) two.height else 0)) { if (other) two.place(0, 0) else one.place(0, 0) }
}

/** One thing that can be changed, with what it is now. */
@Composable
private fun Fact(title: String, now: String, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
) {
    Fit { Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false) }
    Fit { Text(now, style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false) }
}

/** The styles as small sheets of this very month. */
@Composable
private fun Styles(at: Int, mixed: Boolean, key: List<Any>, draw: (SheetLook) -> Bitmap, tall: Float, onPick: (Int) -> Unit) {
    val small by produceState(emptyList<ImageBitmap>(), key) { value = emptyList(); withContext(Dispatchers.Default) { for (l in SheetLook.entries) { val b = draw(l).asImageBitmap(); value = value + b } } }
    val scheme = MaterialTheme.colorScheme; val names = SheetLook.entries.map { it.label } + if (mixed) listOf("Mixed") else emptyList()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        names.forEachIndexed { i, n ->
            val on = i == at
            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(role = Role.RadioButton) { onPick(i) }.semantics { selected = on }, horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.padding(3.dp).widthIn(max = 58.dp).fillMaxWidth().aspectRatio(1 / tall).border(if (on) 2.5.dp else 1.dp, if (on) scheme.primary else scheme.outlineVariant, RoundedCornerShape(5.dp)).padding(if (on) 4.5.dp else 3.dp).clip(RoundedCornerShape(1.dp))) {
                    drawRect(Color(0xFFFBF8F1)); val all = IntSize(size.width.roundToInt(), size.height.roundToInt())
                    if (i < SheetLook.entries.size) small.getOrNull(i)?.let { drawImage(it, dstSize = all, filterQuality = FilterQuality.High) }
                    // All five, a strip of each.
                    else small.forEachIndexed { k, b -> clipRect(size.width * k / 5, 0f, size.width * (k + 1) / 5, size.height) { drawImage(b, dstSize = all, filterQuality = FilterQuality.High) } }
                }
                Text(n, style = MaterialTheme.typography.labelSmall.let { it.copy(fontSize = 11.5.sp / LocalDensity.current.fontScale.coerceAtLeast(1f) * LocalDensity.current.fontScale.coerceIn(1f, 1.12f), letterSpacing = (-0.2).sp) }, color = if (on) scheme.onSurface else scheme.onSurfaceVariant, fontWeight = if (on) FontWeight.Bold else null, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** How far the printing is. */
@Composable
private fun Bar(far: Float, modifier: Modifier) = Box(modifier.height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).semantics { progressBarRangeInfo = ProgressBarRangeInfo(far.coerceIn(0f, 1f), 0f..1f) }) {
    Box(Modifier.fillMaxHeight().fillMaxWidth(far.coerceIn(0f, 1f)).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
}

/** The two papers, drawn to one scale. */
@Composable
private fun Papers(at: Int, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Paper.entries.forEachIndexed { i, p ->
            val on = i == at
            Row(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(scheme.surfaceVariant).then(if (on) Modifier.border(2.dp, scheme.primary, RoundedCornerShape(16.dp)) else Modifier).clickable(role = Role.RadioButton) { onPick(i) }.semantics { selected = on }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val k = 62f / Paper.WALL.height.toFloat(); Box(Modifier.size(42.dp, 62.dp), contentAlignment = Alignment.BottomCenter) { Box(Modifier.size((p.width * k).dp, (p.height * k).dp).background(Color(0xFFFBF8F1)).border(1.dp, scheme.outline)) }
                Column(Modifier.padding(start = 10.dp)) { Text(p.label, style = MaterialTheme.typography.titleMedium); Text(p.note, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant) }
            }
        }
    }
}

/** A name between two arrows. */
@Composable
private fun Turner(text: String, before: String, after: String, back: Boolean = true, on: Boolean = true, turn: (Int) -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = { turn(-1) }, enabled = back) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, before) }
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
    IconButton(onClick = { turn(1) }, enabled = on) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, after) }
}
