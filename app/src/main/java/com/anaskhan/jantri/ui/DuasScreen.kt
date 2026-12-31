package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Duas

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuasScreen(first: Int = 0) {
    var part by rememberSaveable { mutableIntStateOf(first) }
    var about by rememberSaveable { mutableStateOf(false) }
    val speaker = rememberSpeaker()
    val skin = LocalSkin.current; val ids = GROUPS[part].second
    var at by rememberSaveable(part) { mutableIntStateOf(0) }
    fun go(by: Int) { val to = at + by; if (to in ids.indices) { at = to; speaker.stop() } }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            if (skin.design == Design.BAGH) Bloom(Flower.LOTUS, Modifier.align(Alignment.TopEnd).offset(x = 44.dp, y = (-26).dp).size(214.dp))
            if (skin.design == Design.TASBIH) Strand(listOf(Mark.FAJR, Mark.SEHRI), Modifier.align(Alignment.TopEnd).offset(x = (-44).dp, y = (-24).dp).size(width = 80.dp, height = 128.dp), tasselled = false)
            Column {
                PageTitle("Duas")
                Note("Only from the Quran and hadith graded sahih, each with its source.", Modifier.padding(start = 6.dp, end = if (skin.design == Design.BAGH) 150.dp else if (skin.design == Design.TASBIH) 118.dp else 6.dp))
                FlowRow(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    GROUPS.forEachIndexed { i, g -> GlassChip(g.first, i == part) { part = i; speaker.stop() } }
                }
            }
        }
        // One at a time; a swipe brings the next.
        Panel {
            Column(Modifier.turns(at > 0, at < ids.lastIndex) { go(it) }) { DuaBody(Duas.of(ids[at.coerceIn(ids.indices)]), speaker) }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { go(-1) }, enabled = at > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Dua before") }
                Text("${at + 1} of ${ids.size}", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                FilledTonalIconButton(onClick = { go(1) }, enabled = at < ids.lastIndex) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next dua") }
            }
        }
        SectionCard {
            SettingRow("The colours and the reciter", if (about) "Hide" else "Show", "What each colour in the Arabic means, and who is reciting", { about = !about })
            if (about) {
                Spacer(Modifier.height(10.dp))
                TajweedKey()
                Spacer(Modifier.height(12.dp))
                Text(
                    "A reading aid worked out by the app. Learn the sounds from a teacher or a qari.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Recited by Muhammad Jumah for OpenDua (opendua.org), from Hisn al-Muslim. Licensed CC BY 4.0, creativecommons.org/licenses/by/4.0. A dua without a Play button has no recording yet.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Every dua belongs to one of these. */
internal val GROUPS = listOf(
    "Fasting" to listOf("niyyah", "iftar", "quarrel", "host"),
    "Forgiveness" to listOf("qadr", "mercy", "istighfar"),
    "Every day" to listOf("good", "worry", "praise"),
)
