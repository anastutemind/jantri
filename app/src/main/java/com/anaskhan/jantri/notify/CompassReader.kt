package com.anaskhan.jantri.notify

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.anaskhan.jantri.core.Compass
import com.anaskhan.jantri.core.Qibla
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/** The phone's compass, from true north at this place. It is read only while the page that asks for it is on the screen. */
@Composable
fun rememberCompass(lat: Double, lng: Double): State<Compass> {
    val context = LocalContext.current; val view = LocalView.current; val out = remember { mutableStateOf(Compass(Compass.State.WAITING)) }
    LifecycleResumeEffect(lat, lng) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val magnet = manager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD); val turn = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR); val weight = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (magnet == null || (turn == null && weight == null)) { out.value = Compass(Compass.State.NONE); return@LifecycleResumeEffect onPauseOrDispose { } }
        val earth = GeomagneticField(lat.toFloat(), lng.toFloat(), 0f, System.currentTimeMillis()); val east = earth.declination; val strength = earth.fieldStrength / 1000f
        val reader = object : SensorEventListener {
            val matrix = FloatArray(9); val seen = FloatArray(9); val pull = FloatArray(3); val field = FloatArray(3); var hasPull = false; var hasField = false
            var needle = Float.NaN; var last = 0L; var loose = false; var odd = false; var wide = false; var doubt = 0L; var calm = 0L; var trusted = false

            override fun onSensorChanged(e: SensorEvent) {
                when (e.sensor.type) {
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        for (i in 0..2) field[i] = e.values[i]; hasField = true; val got = sqrt(field[0] * field[0] + field[1] * field[1] + field[2] * field[2])
                        // Far stronger or weaker than the Earth's own field here: metal or a magnet is near.
                        odd = abs(got / strength - 1) > 0.45f; if (turn == null) fromBoth()
                    }
                    Sensor.TYPE_ACCELEROMETER -> { for (i in 0..2) pull[i] = if (hasPull) pull[i] * 0.85f + e.values[i] * 0.15f else e.values[i]; hasPull = true; fromBoth() }
                    Sensor.TYPE_ROTATION_VECTOR -> { wide = e.values.size > 4 && e.values[4] > 0.8f; SensorManager.getRotationMatrixFromVector(matrix, if (e.values.size > 4) e.values.copyOf(4) else e.values); point() }
                }
            }

            fun fromBoth() { if (turn == null && hasPull && hasField && SensorManager.getRotationMatrix(matrix, null, pull, field)) point() }

            fun point() {
                val (x, y) = when (view.display?.rotation ?: Surface.ROTATION_0) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(matrix, x, y, seen); val now = SystemClock.elapsedRealtime(); val to = Qibla.trueHeading(Qibla.pointing(seen), east)
                needle = if (needle.isNaN()) to else Qibla.ease(needle, to, 1 - exp(-(now - last) / 90f)); last = now
                // It turns doubtful after a moment of bad readings, and is trusted again only after a longer calm.
                val bad = loose || odd || wide || !hasField
                if (bad) { if (doubt == 0L) doubt = now; calm = 0 } else { if (calm == 0L) calm = now; doubt = 0 }
                if (trusted && bad && now - doubt > 600) trusted = false; if (!trusted && !bad && now - calm > 350) trusted = true
                if (trusted || doubt != 0L && now - doubt > 600) out.value = Compass(if (trusted) Compass.State.SURE else Compass.State.UNSURE, needle)
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) { if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) loose = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW && accuracy != SensorManager.SENSOR_STATUS_NO_CONTACT }
        }
        manager.registerListener(reader, magnet, SensorManager.SENSOR_DELAY_UI)
        if (turn != null) manager.registerListener(reader, turn, SensorManager.SENSOR_DELAY_GAME) else manager.registerListener(reader, weight, SensorManager.SENSOR_DELAY_GAME)
        onPauseOrDispose { manager.unregisterListener(reader); out.value = Compass(Compass.State.WAITING) }
    }
    return out
}
