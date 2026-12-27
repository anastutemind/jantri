package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Duas

@Composable
fun DuasScreen(first: Int = 0) {
    var part by rememberSaveable { mutableIntStateOf(first) }
    var about by rememberSaveable { mutableStateOf(false) }
    val speaker = rememberSpeaker()
    Column(Modifier.fillMaxWidth()) {
        PageTitle("Duas")
        Text(
            "Only from the Quran and hadith graded sahih, each with its source.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Choice(GROUPS.map { it.first }, part, Modifier.fillMaxWidth()) { part = it; speaker.stop() }
        Spacer(Modifier.height(6.dp))
        GROUPS[part].second.forEach { SectionCard { DuaBody(Duas.of(it), speaker) } }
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
