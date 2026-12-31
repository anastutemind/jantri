package com.anaskhan.jantri

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.ui.Backdrop
import com.anaskhan.jantri.ui.JantriTheme
import com.anaskhan.jantri.ui.LocalSkin

/** A screen on the picture and in the colours it has inside the app. */
@Composable
internal fun Stage(dark: Boolean, design: Design = Design.ZAMEEN, tab: Int = 0, content: @Composable () -> Unit) = JantriTheme(dark = dark, design = design) {
    CompositionLocalProvider(LocalContentColor provides LocalSkin.current.ink) {
        Box(Modifier.fillMaxSize()) { Backdrop(tab); Box(Modifier.padding(horizontal = 16.dp)) { content() } }
    }
}
