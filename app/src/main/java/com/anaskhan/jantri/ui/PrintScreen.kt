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
import com.anaskhan.jantri.print.Ink
import com.anaskhan.jantri.print.PageArt
import com.anaskhan.jantri.print.Paper
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.print.PrintData
import com.anaskhan.jantri.print.SheetArt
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
}

/** What to print, and in what style. The three looks are the same for every month; the fourth gives each month its own. */
@Composable
fun PrintScreen(settings: Settings, onClose: () -> Unit, top: Dp = 0.dp, today: LocalDate = LocalDate.now(settings.zone), first: Int = 0) {
    val context = LocalContext.current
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
    var look by rememberSaveable { mutableIntStateOf(0) }
    var picture by rememberSaveable { mutableIntStateOf(0) }
    var bleed by rememberSaveable { mutableStateOf(false) }

    val edge = if (bleed) 3.0 else 0.0
    val paper = Paper.entries[paperAt]; val fast = what == 0; val whole = what == 2
    val y = if (fast) fastYear else if (english) year else hijriYear; val m = if (fast) 9 else if (english) month else hijriMonth; val inEnglish = english && !fast
    fun page(m: Int): PrintPage {
        // Worked out once, then drawn as many times as the paper needs.
        val sheet by lazy { if (inEnglish) PrintData.english(YearMonth.of(y, m), settings) else PrintData.islamic(y, m, settings) }
        val style = SheetLook.entries[if (look == 3) (m - 1) % 3 else look]
        return PrintPage((if (fast) 0 else m - 1) + picture + 1) { art, c, scene, tall -> SheetArt(art).draw(c, sheet, scene, tall, style) }
    }
    fun turn(by: Int) {
        if (fast) { fastYear += by; return }
        val at = m - 1 + by; val over = if (whole) 0 else Math.floorDiv(at, 12)
        if (english) { month = at.mod(12) + 1; year += over } else { hijriMonth = at.mod(12) + 1; hijriYear += over }
    }
    val name = if (inEnglish) YearMonth.of(y, m).month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) else HijriCalendar.names[m - 1]

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = top).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        PageTitle("Print", onClose)
        Spacer(Modifier.height(8.dp))
        Choice(listOf("Ramadan", "One month", "Whole year"), what, Modifier.fillMaxWidth()) { what = it }
        if (!fast) { Spacer(Modifier.height(8.dp)); Choice(listOf("Islamic months", "English months"), if (english) 1 else 0, Modifier.fillMaxWidth()) { english = it == 1 } }
        Spacer(Modifier.height(12.dp))
        Turner("$name $y", if (fast) "Ramadan before" else "Previous month", if (fast) "Next Ramadan" else "Next month", if (inEnglish) y > 1940 else y > 1360, if (inEnglish) y < 2075 else y < 1500) { turn(it) }
        Preview(context, page(m), paper, edge, listOf(inEnglish, y, m, settings, paper, look, picture, edge))
        Text(if (bleed) "Colours are shown as they print. The print shop cuts along the dashed line." else "Colours are shown as they print.", textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp))

        SectionCard(title = "Style") {
            Choice(SheetLook.entries.map { it.label } + if (fast) emptyList() else listOf("Mixed"), if (fast && look == 3) 0 else look, Modifier.fillMaxWidth()) { look = it }
            if (!fast && look == 3) Text("The three styles take turns, month by month.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(6.dp))
            Turner("Mosque ${((if (fast) 0 else m - 1) + picture).mod(12) + 1} of 12", "Picture before", "Next picture", small = true) { picture = (picture + it).mod(12) }
        }
        SectionCard(title = "Paper") {
            Choice(Paper.entries.map { "${it.label}, ${it.note}" }, paperAt, Modifier.fillMaxWidth()) { paperAt = it }
            if (whole) SettingRow("Year", trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (english) year-- else hijriYear-- }, enabled = if (english) y > 1940 else y > 1360) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Year before") }
                    Text("$y", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { if (english) year++ else hijriYear++ }, enabled = if (english) y < 2075 else y < 1500) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Year after") }
                }
            })
            ToggleRow("Extra edge for a print shop", if (bleed) "The PDF is ${paper.size(edge)}. They cut it to ${paper.size(0.0)} along the dashed line in the preview." else "Adds 3 mm on every side, to be cut away", bleed) { bleed = it }
        }

        val making = Saving.done >= 0
        if (making) {
            LinearProgressIndicator(progress = { Saving.done }, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Making the PDF, ${(Saving.done * 100).toInt()}%", Modifier.weight(1f)); TextButton(onClick = Saving::stop) { Text("Stop") }
            }
        } else Button(onClick = {
            val pages = if (whole) (1..12).map { page(it) } else listOf(page(m)); val file = if (whole) "Jantri $y" else "Jantri $name $y"
            Saving.start(context, "$file ${paper.label}.pdf", paper, edge, pages)
        }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(if (whole) "Save all twelve months as a PDF" else "Save as a PDF") }
        Saving.problem?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        Saving.saved?.let { uri ->
            Text(if (uri.scheme == "content") "Saved in Downloads" else "Saved in this app's own files", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            if (uri.scheme == "content") Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) } }) { Text("Open") }
                OutlinedButton(onClick = { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share PDF")) }) { Text("Share") }
            }
        }
        Text("A full-size CMYK PDF. Ask your printer for one proof first.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
        Spacer(Modifier.height(16.dp))
    }
}

/** A name between two arrows. */
@Composable
private fun Turner(text: String, before: String, after: String, back: Boolean = true, on: Boolean = true, small: Boolean = false, turn: (Int) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = { turn(-1) }, enabled = back) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, before) }
    Text(text, style = if (small) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    IconButton(onClick = { turn(1) }, enabled = on) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, after) }
}

@Composable
private fun Preview(context: Context, page: PrintPage, paper: Paper, edge: Double, key: List<Any>) {
    val ink = remember { Ink(context) }
    val picture by produceState<Bitmap?>(null, key) {
        value = withContext(Dispatchers.Default) { PrintJob.preview(context, page, paper, PageArt(context), ink, 900, edge) }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.width(300.dp).aspectRatio(((paper.width + edge * 2) / (paper.height + edge * 2)).toFloat()).shadow(6.dp).background(androidx.compose.ui.graphics.Color.White), contentAlignment = Alignment.Center) {
            picture?.let { Image(it.asImageBitmap(), "The printed page", Modifier.fillMaxSize()) } ?: CircularProgressIndicator()
        }
    }
}
