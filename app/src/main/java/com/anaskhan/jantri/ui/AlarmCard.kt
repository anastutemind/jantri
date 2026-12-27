package com.anaskhan.jantri.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.AlarmActivity
import com.anaskhan.jantri.notify.Notifications
import com.anaskhan.jantri.notify.Scheduler

private data class Allowed(val notifications: Boolean, val exact: Boolean, val fullScreen: Boolean)

private fun check(context: Context) = Allowed(Notifications.allowed(context), Scheduler.canScheduleExact(context), Notifications.canFillScreen(context))

/** Everything a real alarm needs, with what this phone still has to allow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlarmCard(settings: Settings, onChange: (Settings) -> Unit, onRequestNotifications: () -> Unit) {
    val context = LocalContext.current
    var ok by remember { mutableStateOf(check(context)) }
    // The permissions are granted on Android's own pages, so look again on the way back.
    LifecycleResumeEffect(Unit) { ok = check(context); onPauseOrDispose { } }
    val app = Uri.parse("package:" + context.packageName)
    fun open(action: String, data: Uri? = app, more: Intent.() -> Unit = {}) {
        runCatching { context.startActivity(Intent(action).setData(data).apply(more)) }
            .onFailure { runCatching { context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, app)) } }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
        if (r.resultCode == Activity.RESULT_OK && uri != null) {
            val name = runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull() ?: "Your sound"
            onChange(settings.copy(alarmSound = uri.toString(), alarmSoundName = name))
        }
    }

    SectionCard(title = "Full-screen alarm") {
        ToggleRow("Ring like an alarm", "Fills the screen and rings for up to 5 minutes, even when the phone is locked", settings.ringAsAlarm) {
            onChange(settings.copy(ringAsAlarm = it))
            if (it && !ok.notifications) onRequestNotifications()
        }
        SettingRow(
            title = "Notifications", description = if (ok.notifications) "Allowed" else "Needed for any alert to appear", value = if (ok.notifications) "On" else "Allow",
            onClick = { open(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS, null) { putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName) } },
        )
        SettingRow(
            title = "Exact time", description = if (ok.exact) "Allowed, so alerts ring on the minute" else "Without this Android may be up to 10 minutes late", value = if (ok.exact) "On" else "Allow",
            onClick = if (ok.exact || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) null else ({ open(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) }),
        )
        if (settings.ringAsAlarm) {
            SettingRow(
                title = "Show over the lock screen", description = if (ok.fullScreen) "Allowed" else "Without this you get a ringing banner instead", value = if (ok.fullScreen) "On" else "Allow",
                onClick = if (ok.fullScreen || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) null else ({ open(AndroidSettings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT) }),
            )
            Spacer(Modifier.height(10.dp))
            Text("Sound", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            val chosen = when (settings.alarmSound) { "" -> 0; "chime" -> 1; "phone" -> 2; else -> 3 }
            Choice(listOf("Azaan", "Chime", "Phone's", "My own"), chosen, Modifier.fillMaxWidth()) {
                if (it < 3) onChange(settings.copy(alarmSound = listOf("", "chime", "phone")[it], alarmSoundName = ""))
                else pick.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Notifications.soundUri(context, Scheduler.KIND_IFTAR, settings)),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                when (chosen) {
                    0 -> "The azaan plays once at iftar and at each prayer. Sehri, warnings and tahajjud ring with the chime."
                    3 -> "Playing ${settings.alarmSoundName}. Tap My own to change it."
                    else -> "To use an azaan you already have, tap My own and add the file from your phone."
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "On Xiaomi, Oppo, Vivo and Realme phones, also turn on Autostart and Show on lock screen for Jantri in the phone's app settings.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { Scheduler.ringIn(context, Scheduler.KIND_TEST, 10_000) }) { Text("Ring in 10 seconds") }
            TextButton(onClick = {
                AlarmActivity.ringing.value = Scheduler.KIND_TEST
                context.startActivity(AlarmActivity.intent(context, Scheduler.KIND_TEST))
            }) { Text("See the screen") }
            TextButton(contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp), onClick = { open(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS) }) { Text("App settings") }
        }
        Text("Lock the phone after tapping Ring to see the full alarm.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
