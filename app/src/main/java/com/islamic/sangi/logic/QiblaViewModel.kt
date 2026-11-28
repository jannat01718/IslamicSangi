package com.islamic.sangi.logic

import android.app.Application
import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islamic.sangi.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/** HTML `#qiblaGuide[data-state]`. */
enum class GuideState { Idle, Live, Aligned }

/** What the Qibla page shows (HTML js/08-qibla.js). Numbers are raw so the screen can draw the dial. */
data class QiblaUiState(
    val guide: GuideState = GuideState.Idle,
    val guideText: String = "",
    /** Smoothed compass heading in degrees (0..360), null until the sensor delivers one. */
    val heading: Float? = null,
    /** Qibla bearing from true north, null until a location is known. */
    val bearing: Float? = null,
    val headingDeg: String = "—°",
    val headingDir: String = "",
    val qiblaValue: String = "—°",
    val lat: String = "—",
    val lon: String = "—",
    val status: String = "",
    val note: String? = null,
    val accuracyMetric: String = "—",
    val accuracy: String = "",
    val sensor: String = "",
    val button: String = "",
    val busy: Boolean = false,
    val aligned: Boolean = false,
)

/** Qibla bearing maths (HTML `kaabaLat/kaabaLon` + the great-circle formula in the enable click handler). */
object QiblaMath {
    private const val KAABA_LAT = 21.4225
    private const val KAABA_LON = 39.8262

    fun bearing(latDeg: Double, lonDeg: Double): Double {
        val la = Math.toRadians(latDeg)
        val lo = Math.toRadians(lonDeg)
        val dLon = Math.toRadians(KAABA_LON) - lo
        val y = sin(dLon)
        val x = cos(la) * tan(Math.toRadians(KAABA_LAT)) - sin(la) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    /** HTML `dms()`: 23°48'37" N. */
    fun dms(v: Double, pos: String, neg: String): String {
        val a = abs(v)
        var d = floor(a).toInt()
        var m = floor((a - d) * 60).toInt()
        var sec = (((a - d) * 60 - m) * 60).roundToInt()
        if (sec == 60) { sec = 0; m++ }
        if (m == 60) { m = 0; d++ }
        return "$d°$m'$sec\" ${if (v < 0) neg else pos}"
    }
}

/**
 * Logic of #qibla: great-circle bearing to the Kaaba plus the live compass. The sensor only runs while the page is on
 * screen ([attach] / [detach] are called from the screen's lifecycle, like the HTML `hooks.qibla` / `hooks["~qibla"]`).
 */
class QiblaViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)
    private val sm = app.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magSensor = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val hasSensor get() = rotationSensor != null || (accelSensor != null && magSensor != null)

    private var bearing: Double? = null
    private var declination = 0f
    private var heading: Float? = null
    private var wantSensor = false
    private var attached = false
    private var absoluteSeen = false
    private var noReading = false
    private var noSensor = false
    private var errorText: String? = null
    private var note: String? = null
    private var latText = "—"
    private var lonText = "—"
    private var busy = false
    private var buttonKey = 0 // 0 enable, 1 refresh, 2 try again
    private var aligned = false
    private var lastEmit = 0L
    private var timeoutJob: Job? = null
    private var savedJob: Job? = null
    private var lowAccuracy = false
    private val displayManager by lazy { app.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager }

    private val rot = FloatArray(9)
    private val rotVec = FloatArray(4)
    private val grav = FloatArray(3)
    private val geo = FloatArray(3)
    private var haveGrav = false
    private var haveGeo = false

    private val _state = MutableStateFlow(build())
    val state: StateFlow<QiblaUiState> = _state.asStateFlow()

    private fun str(id: Int, vararg args: Any): String = app.getString(id, *args)

    private fun build(): QiblaUiState {
        val b = bearing
        val h = heading
        val relative = if (b != null && h != null) (((b - h + 540.0) % 360.0) - 180.0) else null
        // 3 degrees to become aligned, 6 to lose it again: no flicker / repeated vibration at the edge
        val now = relative != null && abs(relative) <= (if (aligned) 6.0 else 3.0)
        val guide: GuideState
        val guideText: String
        val status: String
        when {
            b == null -> {
                guide = GuideState.Idle
                guideText = str(R.string.qb_guide_idle)
                status = errorText ?: str(R.string.qb_status_idle)
            }
            h == null -> {
                guide = GuideState.Idle
                guideText = str(R.string.qb_guide_bearing, Bn.digits(b.roundToInt() % 360))
                status = errorText ?: if (noReading || noSensor) str(R.string.qb_status_noreading) else str(R.string.qb_status_nohead)
            }
            else -> {
                guide = if (now) GuideState.Aligned else GuideState.Live
                guideText = if (now) str(R.string.qb_guide_aligned) else {
                    val n = Bn.digits(abs(relative!!).roundToInt())
                    if (relative > 0) str(R.string.qb_guide_right, n) else str(R.string.qb_guide_left, n)
                }
                status = if (now) str(R.string.qb_status_aligned) else str(R.string.qb_status_live)
            }
        }
        val sensor = when {
            noSensor -> str(R.string.qb_sensor_unavailable)
            noReading -> str(R.string.qb_sensor_noreading)
            h != null -> str(R.string.qb_sensor_active)
            wantSensor -> str(R.string.qb_sensor_waiting)
            else -> str(R.string.qb_sensor_off)
        }
        val accuracy = when {
            noSensor -> str(R.string.qb_acc_nosensor)
            noReading -> str(R.string.qb_acc_check)
            absoluteSeen && lowAccuracy -> str(R.string.qb_acc_low)
            absoluteSeen -> str(R.string.qb_acc_absolute)
            wantSensor -> str(R.string.qb_acc_waiting)
            else -> str(R.string.qb_acc_none)
        }
        val metric = if (wantSensor && h == null && !noSensor && !noReading) "…" else "—"
        return QiblaUiState(
            guide = guide,
            guideText = guideText,
            heading = h,
            bearing = b?.toFloat(),
            headingDeg = if (h != null) Bn.digits((h.roundToInt() % 360)) + "°" else "—°",
            headingDir = if (h != null) pointName((h / 45f).roundToInt() % 8) else str(R.string.qb_dir_current),
            qiblaValue = if (b != null) Bn.digits(b.roundToInt() % 360) + "°" else "—°",
            lat = latText,
            lon = lonText,
            status = status,
            note = note,
            accuracyMetric = metric,
            accuracy = accuracy,
            sensor = sensor,
            button = str(
                when {
                    busy -> R.string.qb_btn_requesting
                    buttonKey == 1 -> R.string.qb_btn_refresh
                    buttonKey == 2 -> R.string.qb_btn_retry
                    else -> R.string.qb_btn_enable
                },
            ),
            busy = busy,
            aligned = now,
        )
    }

    private fun pointName(i: Int): String = app.resources.getStringArray(R.array.qb_points)[i]

    private fun publish() {
        val s = build()
        aligned = s.aligned
        _state.value = s
    }

    // ---- actions ----

    /** Bearing, declination and the two coordinate lines for one position (HTML `showPosition`). */
    private fun applyPosition(lat: Double, lon: Double, alt: Float) {
        bearing = QiblaMath.bearing(lat, lon)
        declination = runCatching {
            GeomagneticField(lat.toFloat(), lon.toFloat(), alt, System.currentTimeMillis()).declination
        }.getOrDefault(0f)
        latText = Bn.digits(QiblaMath.dms(lat, "N", "S"))
        lonText = Bn.digits(QiblaMath.dms(lon, "E", "W"))
    }

    /** The Enable / Refresh / Try Again button; call after the location permission question has been answered. */
    fun enable() {
        if (busy) return
        busy = true
        note = null
        errorText = null
        startSensor()
        publish()
        viewModelScope.launch {
            try {
                // HTML: live fix (timeout 18 s, max age 60 s), otherwise the saved prayer location.
                val fix = LocationFinder.find(app, 18_000, 60_000)
                if (fix != null && fix.latitude.isFinite() && fix.longitude.isFinite()) {
                    applyPosition(fix.latitude, fix.longitude, if (fix.hasAltitude()) fix.altitude.toFloat() else 0f)
                } else {
                    val saved = repo.prayer.first().location
                    if (!saved.lat.isFinite() || !saved.lon.isFinite()) throw IllegalStateException("no location")
                    applyPosition(saved.lat, saved.lon, 0f)
                    note = str(R.string.qb_note_saved)
                }
                buttonKey = 1
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorText = str(R.string.qb_err_location)
                buttonKey = 2
            } finally {
                busy = false
                publish()
            }
        }
    }

    /** HTML `hooks.qibla`: entering the page with no position yet shows the Qibla for the saved prayer location. */
    private fun showSavedIfEmpty() {
        if (bearing != null || busy || savedJob?.isActive == true) return
        savedJob = viewModelScope.launch {
            val saved = repo.prayer.first().location
            if (bearing != null || busy) return@launch
            if (!saved.lat.isFinite() || !saved.lon.isFinite()) return@launch
            applyPosition(saved.lat, saved.lon, 0f)
            note = str(R.string.qb_note_saved_entry)
            publish()
        }
    }

    /** HTML `#calibrateQibla` click. */
    fun showCalibrateTip() {
        note = str(R.string.qb_note_calibrate)
        publish()
    }

    // ---- sensor (only while the page is on screen) ----

    fun attach() {
        showSavedIfEmpty()
        if (!wantSensor || attached) return
        registerSensors()
        armTimeout()
    }

    fun detach() {
        if (attached) sm?.unregisterListener(listener)
        attached = false
        haveGrav = false
        haveGeo = false
        timeoutJob?.cancel()
    }

    private fun startSensor() {
        if (wantSensor) { attach(); return }
        if (!hasSensor) {
            noSensor = true
            return
        }
        wantSensor = true
        registerSensors()
        armTimeout()
    }

    /** HTML: 5 s without a heading means "no reading". Re-armed every time the page comes back on screen. */
    private fun armTimeout() {
        timeoutJob?.cancel()
        if (heading != null || !attached) return
        timeoutJob = viewModelScope.launch {
            delay(5000)
            if (heading == null && attached) {
                noReading = true
                publish()
            }
        }
    }

    private fun registerSensors() {
        val m = sm ?: return
        val ok = if (rotationSensor != null) {
            m.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            val a = m.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
            val g = m.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_GAME)
            a && g
        }
        attached = ok
        if (ok) {
            noSensor = false // a retry after an earlier failure must clear the old "unavailable" flag
        } else {
            m.unregisterListener(listener)
            noSensor = true
            publish()
        }
    }

    private val listener = object : SensorEventListener {
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            val t = sensor?.type
            if (t != Sensor.TYPE_ROTATION_VECTOR && t != Sensor.TYPE_MAGNETIC_FIELD) return
            val low = accuracy in SensorManager.SENSOR_STATUS_UNRELIABLE..SensorManager.SENSOR_STATUS_ACCURACY_LOW
            if (low != lowAccuracy) {
                lowAccuracy = low
                publish()
            }
        }

        override fun onSensorChanged(e: SensorEvent) {
            when (e.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> {
                    // Some devices (seen on Samsung) deliver 5 values and getRotationMatrixFromVector throws on length > 4.
                    val vals = if (e.values.size > 4) { System.arraycopy(e.values, 0, rotVec, 0, 4); rotVec } else e.values
                    SensorManager.getRotationMatrixFromVector(rot, vals)
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    lowPass(e.values, grav, haveGrav); haveGrav = true
                    return
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    lowPass(e.values, geo, haveGeo); haveGeo = true
                    if (!haveGrav || !SensorManager.getRotationMatrix(rot, null, grav, geo)) return
                }
                else -> return
            }
            onRotation()
        }
    }

    /** Raw accelerometer / magnetometer values jitter badly; smooth them before building the rotation matrix. */
    private fun lowPass(src: FloatArray, dst: FloatArray, seeded: Boolean) {
        if (!seeded) { System.arraycopy(src, 0, dst, 0, 3); return }
        for (i in 0..2) dst[i] += 0.15f * (src[i] - dst[i])
    }

    /**
     * HTML androidHeading(): phone flat (tilt under ~50 degrees) = where the top edge points; phone upright = where the back
     * faces. `rot` maps device axes to world (x east, y north, z up): top edge = column Y, back = minus column Z.
     */
    private fun onRotation() {
        val flat = abs(rot[7]) < 0.766f // sin(50 degrees)
        val east = if (flat) rot[1] else -rot[2]
        val north = if (flat) rot[4] else -rot[5]
        var h = Math.toDegrees(atan2(east.toDouble(), north.toDouble())).toFloat()
        h += declination // magnetic -> true north, the Qibla bearing is from true north
        if (flat) h += screenAngle() // the back-facing vector (upright) does not depend on the display rotation
        if (!h.isFinite()) return // a NaN sample would crash roundToInt() in build()
        val next = ((h % 360f) + 360f) % 360f
        val cur = heading
        heading = if (cur == null) next else ((cur + (((next - cur + 540f) % 360f) - 180f) * 0.35f) + 360f) % 360f
        absoluteSeen = true
        noReading = false
        val t = System.currentTimeMillis()
        if (t - lastEmit < 30) return // like the HTML requestAnimationFrame: at most one repaint per frame
        lastEmit = t
        val was = aligned
        val s = build()
        if (s.aligned && !was) vibrate()
        aligned = s.aligned
        _state.value = s
    }

    private fun screenAngle(): Int {
        val d = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        return when (d?.rotation) {
            android.view.Surface.ROTATION_90 -> 90
            android.view.Surface.ROTATION_180 -> 180
            android.view.Surface.ROTATION_270 -> 270
            else -> 0
        }
    }

    /** HTML `navigator.vibrate(40)`. */
    private fun vibrate() {
        runCatching {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            v?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    override fun onCleared() {
        detach()
        super.onCleared()
    }
}
