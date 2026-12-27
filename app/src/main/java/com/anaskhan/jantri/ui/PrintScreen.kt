package com.anaskhan.jantri.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.print.FastLayout
import com.anaskhan.jantri.print.Ink
import com.anaskhan.jantri.print.Join
import com.anaskhan.jantri.print.PageArt
import com.anaskhan.jantri.print.Paper
import com.anaskhan.jantri.print.PrintData
import com.anaskhan.jantri.print.PrintJob
import com.anaskhan.jantri.print.PrintPage
import com.anaskhan.jantri.print.RamadanArt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Opens the print page; set once at the top of the app. */
val LocalPrint = staticCompositionLocalOf { {} }

/** The file being made. It outlives the page, so turning the phone does not stop it. */
private object Saving {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    var done by mutableFloatStateOf(-1f)
    var saved by mutableStateOf<Uri?>(null)
    var problem by mutableStateOf<String?>(null)

    fun start(context: Context, name: String, paper: Paper, bleed: Double, pages: List<PrintPage>, urdu: Boolean, times: Boolean) {
        done = 0f; saved = null; problem = null
        job = scope.launch {
            try { saved = PrintJob.save(context.applicationContext, name, paper, bleed, pages, PageArt(context.applicationContext, urdu, times)) { done = it } }
            catch (e: CancellationException) { throw e }
            catch (e: Throwable) { problem = "The PDF could not be saved. Check that the phone has space, then try again." }
            finally { done = -1f }
        }
    }
    fun stop() { job?.cancel() }
}

private val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

@Composable
fun PrintScreen(settings: Settings, onClose: () -> Unit, top: Dp = 0.dp, today: LocalDate = LocalDate.now(settings.zone)) {
    val context = LocalContext.current
    var what by rememberSaveable { mutableIntStateOf(0) }
    var paperAt by rememberSaveable { mutableIntStateOf(1) }
    var year by rememberSaveable { mutableIntStateOf(if (today.monthValue > 10) today.year + 1 else today.year) }
    var month by rememberSaveable { mutableIntStateOf(if (today.monthValue > 10) 1 else today.monthValue) }
    var random by rememberSaveable { mutableStateOf(true) }
    var seed by rememberSaveable { mutableIntStateOf(3) }
    var same by rememberSaveable { mutableIntStateOf(0) }
    var urdu by rememberSaveable { mutableStateOf(true) }
    var times by rememberSaveable { mutableStateOf(true) }
    var layout by rememberSaveable { mutableIntStateOf(0) }
    var picture by rememberSaveable { mutableIntStateOf(1) }
    var bleed by rememberSaveable { mutableStateOf(false) }

    val paper = Paper.entries[paperAt]
    val joins = remember(seed) { PrintJob.shuffled(seed) }
    fun joinOf(m: Int) = if (random) joins[m - 1] else Join.entries[same]
    fun monthPage(m: Int, y: Int = year) = PrintPage(m, joinOf(m)) { art, c, scene, join, tall -> art.month(c, PrintData.month(YearMonth.of(y, m), settings), scene, join, tall) }
    fun fastPage() = PrintPage(picture, Join.MIST) { art, c, scene, _, tall -> RamadanArt(art).draw(c, PrintData.ramadan(today, settings), scene, tall, FastLayout.entries[layout]) }
    val seen = if (what == 2) fastPage() else monthPage(month)
    fun turn(by: Int) { if (what == 2) { picture = (picture - 1 + by).mod(12) + 1; return }; val at = YearMonth.of(year, month).plusMonths(by.toLong()); if (what == 1) month = (month - 1 + by).mod(12) + 1 else { year = at.year; month = at.monthValue } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = top).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Print", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            ThemeButton()
        }
        Spacer(Modifier.height(8.dp))
        Choice(listOf("One month", "Whole year", "Ramadan"), what, Modifier.fillMaxWidth()) { what = it }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { turn(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, if (what == 2) "Picture before" else "Previous month") }
            Text(if (what == 2) "Picture $picture of 12" else YearMonth.of(year, month).format(monthName), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { turn(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, if (what == 2) "Next picture" else "Next month") }
        }
        Preview(context, seen, paper, urdu, times, listOf(what, year, month, settings, seen.join, paper, urdu, times, layout, picture))
        Text("Colours are shown as they print.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp))

        SectionCard(title = "Paper") {
            Choice(Paper.entries.map { "${it.label}, ${it.note}" }, paperAt, Modifier.fillMaxWidth()) { paperAt = it }
            if (what == 1) SettingRow("Year", trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year-- }, enabled = year > 1940) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Year before") }
                    Text("$year", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { year++ }, enabled = year < 2075) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Year after") }
                }
            })
            ToggleRow("Extra edge for a print shop", "Adds 3 mm on every side, to be cut away", bleed) { bleed = it }
        }
        if (what == 2) SectionCard(title = "Layout") { Choice(FastLayout.entries.map { it.label }, layout, Modifier.fillMaxWidth()) { layout = it } }
        else SectionCard(title = "Picture edge") {
            Choice(listOf("Same every month", "Random"), if (random) 1 else 0, Modifier.fillMaxWidth()) { random = it == 1 }
            Spacer(Modifier.height(8.dp))
            if (random) TextButton(onClick = { seed++ }) { Text("Shuffle again") }
            else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Join.entries.forEachIndexed { i, j -> EdgeChoice(j.label, i == same) { same = i } }
            }
        }
        if (what != 2) SectionCard(title = "On the page") {
            ToggleRow("Sehri and iftar times", "Under every day, for ${settings.placeName}", times) { times = it }
            ToggleRow("Islamic dates in Urdu", null, urdu) { urdu = it }
        }

        val making = Saving.done >= 0
        if (making) {
            LinearProgressIndicator(progress = { Saving.done }, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Making the PDF, ${(Saving.done * 100).toInt()}%", Modifier.weight(1f)); TextButton(onClick = Saving::stop) { Text("Stop") }
            }
        } else Button(onClick = {
            val pages = when (what) { 0 -> listOf(monthPage(month)); 1 -> (1..12).map { monthPage(it) }; else -> listOf(fastPage()) }
            val name = when (what) { 0 -> "Jantri $year-%02d".format(Locale.ENGLISH, month); 1 -> "Jantri $year"; else -> "Ramadan timetable" }
            Saving.start(context, "$name ${paper.label}.pdf", paper, if (bleed) 3.0 else 0.0, pages, urdu, times)
        }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(if (what == 1) "Save all twelve months as a PDF" else "Save as a PDF") }
        Saving.problem?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        Saving.saved?.let { uri ->
            Text(if (uri.scheme == "content") "Saved in Downloads" else "Saved in this app's own files", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            if (uri.scheme == "content") Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) } }) { Text("Open") }
                OutlinedButton(onClick = { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share PDF")) }) { Text("Share") }
            }
        }
        Text("A full-size CMYK PDF at 300 dots an inch. Ask your printer for one proof first.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun EdgeChoice(text: String, on: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimary else scheme.onSurface,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) scheme.primary else scheme.surfaceVariant).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp))
}

@Composable
private fun Preview(context: Context, page: PrintPage, paper: Paper, urdu: Boolean, times: Boolean, key: List<Any>) {
    val ink = remember { Ink(context) }
    val picture by produceState<Bitmap?>(null, key) {
        value = withContext(Dispatchers.Default) { PrintJob.preview(context, page, paper, PageArt(context, urdu, times), ink, 900) }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.width(300.dp).aspectRatio((paper.width / paper.height).toFloat()).shadow(6.dp).background(androidx.compose.ui.graphics.Color.White), contentAlignment = Alignment.Center) {
            picture?.let { Image(it.asImageBitmap(), "The printed page", Modifier.fillMaxSize()) } ?: CircularProgressIndicator()
        }
    }
}
