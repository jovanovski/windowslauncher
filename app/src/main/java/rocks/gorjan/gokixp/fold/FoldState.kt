package rocks.gorjan.gokixp.fold

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.edit
import rocks.gorjan.gokixp.MainActivity

/**
 * Which layout slot the window is in, worked out from the configuration it was handed. The
 * fold state arrives from WindowInfoTracker a moment after the screen has already changed
 * size, so it can't be what decides where icons go.
 */
object FoldState {
    private const val KEY_FOLD_SEEN = "fold_seen"

    // Hardware doesn't change while the app runs, so ask once
    @Volatile
    private var hasHingeHardware: Boolean? = null

    // Read from prefs once: isFoldable is asked for per icon on devices that never fold
    @Volatile
    private var foldSeen: Boolean? = null

    /**
     * True on a device with a second, larger screen: a hinge sensor, or a fold seen earlier
     * (some devices report no hinge sensor but do report a folding feature). Screen sizes say
     * nothing about it: a tablet in split screen and a phone on an external display show the
     * launcher a small and a large screen as well.
     */
    fun isFoldable(context: Context): Boolean {
        val hardware = hasHingeHardware ?: detectHinge(context).also { hasHingeHardware = it }
        if (hardware) return true
        return foldSeen ?: context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_FOLD_SEEN, false).also { foldSeen = it }
    }

    /** True only when this call is what made the device a known foldable. */
    fun markFoldSeen(context: Context): Boolean {
        val prefs = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_FOLD_SEEN, false)) {
            foldSeen = true
            return false
        }
        prefs.edit { putBoolean(KEY_FOLD_SEEN, true) }
        foldSeen = true
        return true
    }

    fun slot(context: Context): LayoutSlot = slot(context, context.resources.configuration)

    fun slot(context: Context, config: Configuration): LayoutSlot = LayoutSlot.of(
        isFoldable(context),
        config.smallestScreenWidthDp,
        config.orientation == Configuration.ORIENTATION_LANDSCAPE
    )

    private fun detectHinge(context: Context): Boolean {
        if (context.packageManager.hasSystemFeature("android.hardware.sensor.hinge_angle")) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            return sensors?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE) != null
        }
        return false
    }
}
