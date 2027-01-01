package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
    fun go(by: Int) { val to = at + by; if (by != 0 && to in ids.indices) { at = to; speaker.stop() } }
    Column(Modifier.fillMaxWidth()) {
        // One dua to a page, written on the design's own ground; a swipe or its own bead brings the next.
        Column(Modifier.heightIn(min = page().let { it.height - it.bar - 54.dp })) {
            PageTitle("Duas")
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { GROUPS.forEachIndexed { i, g -> GlassChip(g.first, i == part, Modifier.weight(if (g.first.length > 8) 1.2f else 1f), tight = true) { part = i; speaker.stop() } } }
            Spacer(Modifier.weight(0.4f).heightIn(min = 14.dp))
            Column(Modifier.turns(at > 0, at < ids.lastIndex) { go(it) }.padding(horizontal = 6.dp)) { OpenDua(Duas.of(ids[at.coerceIn(ids.indices)]), speaker) }
            Spacer(Modifier.weight(0.6f).heightIn(min = 10.dp))
            Places(ids.size, at, ids.map { Duas.of(it).title }, Modifier.bleed()) { go(it - at) }
            Link(if (about) "Hide the colours and the reciter" else "The colours and the reciter", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 4.dp), ink = skin.accent) { about = !about }
        }
        if (about) Panel {
            run {
                Text("Only from the Quran and hadith graded sahih, each with its source.", Modifier.padding(top = 10.dp).even(), style = MaterialTheme.typography.bodyMedium)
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
