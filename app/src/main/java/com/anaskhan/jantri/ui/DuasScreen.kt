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
    val (sound, printed) = Duas.all.partition { it.grade.sound }
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(8.dp))
        Text("Duas", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "From the Quran and from hadith graded sahih or hasan, each with its source.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        sound.forEach { SectionCard { DuaBody(it, speaker) } }
        SectionCard(title = "Colours in the Arabic") {
            TajweedKey()
            Spacer(Modifier.height(12.dp))
            Text(
                "A reading aid worked out by the app. Play uses your phone's computer voice, which can mispronounce words. Learn the sounds from a teacher or a qari.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text("Printed on many timetables", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "You will know these, but they are not from a sound hadith. The meanings are good. The wording is not established from the Prophet ﷺ for these moments.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        printed.forEach { SectionCard { DuaBody(it, speaker) } }
        Spacer(Modifier.height(24.dp))
    }
}
