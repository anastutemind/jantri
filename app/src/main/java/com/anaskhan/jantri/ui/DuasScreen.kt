package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Duas

@Composable
fun DuasScreen() {
    val speaker = rememberSpeaker()
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(8.dp))
        Text("Duas", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Only from the Quran and hadith graded sahih, each with its source.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Duas.all.forEach { SectionCard { DuaBody(it, speaker) } }
        SectionCard(title = "Colours in the Arabic") {
            TajweedKey()
            Spacer(Modifier.height(12.dp))
            Text(
                "A reading aid worked out by the app. Learn the sounds from a teacher or a qari.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionCard(title = "Recitation") {
            Text(
                "Recited by Muhammad Jumah for OpenDua (opendua.org), from Hisn al-Muslim. Licensed CC BY 4.0, creativecommons.org/licenses/by/4.0. A dua without a Play button has no recording yet.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
