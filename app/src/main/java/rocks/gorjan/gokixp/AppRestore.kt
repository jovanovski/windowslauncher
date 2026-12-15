package rocks.gorjan.gokixp

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.UUID

/**
 * Keeps a restored arrangement whole while its apps are still on their way back.
 *
 * A restore - from a backup file, from Drive, or Android's own cloud restore onto a fresh
 * install - lands the launcher's settings on a phone where most of the apps they mention are
 * not installed yet. Everything that tidies up after an uninstall would read that as a mass
 * uninstall and throw the desktop, the pins and the widgets away. So the packages that were
 * missing at the moment of the restore are written down as *pending*: they keep their icons
 * (the picture saved with the backup, dimmed), a tap on one opens the Play Store on that
 * package, and once the app arrives it simply turns back into itself.
 *
 * An app the user uninstalls by hand afterwards is never pending, so the usual tidying still
 * applies to it.
 */
object AppRestore {

    private const val TAG = "AppRestore"

    /** Packages that were missing when a backup was restored, comma separated. */
    const val KEY_PENDING = "restore_pending_packages"

    /** Package -> the name it was shown under, for the ones that are not installed. */
    const val KEY_LABEL_CACHE = "app_label_cache"

    /** Under filesDir: one PNG per package the arrangement refers to. Part of every backup. */
    const val ICON_CACHE_DIR = "app_icon_cache"

    /** Under filesDir: custom wallpapers, copied off the picker's content URIs. */
    const val WALLPAPER_DIR = "custom_wallpapers"

    /** Stamped into both the settings and no_backup, which Android never backs up. */
    private const val KEY_INSTALL_ID = "launcher_install_id"
    private const val INSTALL_ID_FILE = "launcher_install_id"

    private const val KEY_DESKTOP_ICONS = "desktop_icons"
    private const val KEY_PINNED_APPS = "pinned_apps"
    private const val KEY_DESKTOP_WIDGETS = "desktop_widgets"

    private const val ICON_PX = 192
    private const val PLACEHOLDER_ALPHA = 120

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)

    // ---- Installed or not ----------------------------------------------------------------

    fun isInstalled(context: Context, packageName: String): Boolean = try {
        context.packageManager.getApplicationInfo(packageName, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    } catch (e: Exception) {
        // The package manager being unhelpful is not an answer; don't treat it as "gone"
        true
    }

    fun pendingPackages(context: Context): Set<String> =
        (prefs(context).getString(KEY_PENDING, null) ?: "").split(",").filter { it.isNotEmpty() }.toSet()

    fun isPending(context: Context, packageName: String): Boolean =
        packageName in pendingPackages(context)

    private fun savePending(context: Context, pending: Set<String>) {
        prefs(context).edit {
            if (pending.isEmpty()) remove(KEY_PENDING) else putString(KEY_PENDING, pending.joinToString(","))
        }
    }

    /**
     * Takes every pending package that has since been installed off the list. Returns the
     * ones that came back, so the caller can redraw what showed them as placeholders.
     */
    fun reconcilePending(context: Context): Set<String> {
        val pending = pendingPackages(context)
        if (pending.isEmpty()) return emptySet()
        val arrived = pending.filter { isInstalled(context, it) }.toSet()
        if (arrived.isNotEmpty()) {
            savePending(context, pending - arrived)
            Log.d(TAG, "Restored apps now installed: $arrived")
        }
        return arrived
    }

    // ---- Launching -----------------------------------------------------------------------

    /**
     * Opens [packageName], or, when it is not installed, its Play Store page. Returns false
     * only when it is installed but has nothing to open.
     */
    fun launchOrInstall(context: Context, packageName: String): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        }
        if (isInstalled(context, packageName)) return false
        openPlayStore(context, packageName)
        return true
    }

    fun openPlayStore(context: Context, packageName: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e2: Exception) {
                Log.e(TAG, "No way to open the store page for $packageName", e2)
            }
        }
    }

    // ---- Placeholders --------------------------------------------------------------------

    /** The saved picture of a missing app, dimmed so it reads as "not here yet". */
    fun placeholderIcon(context: Context, packageName: String): Drawable {
        val file = File(File(context.filesDir, ICON_CACHE_DIR), "$packageName.png")
        val bitmap = if (file.isFile) BitmapFactory.decodeFile(file.absolutePath) else null
        val drawable = if (bitmap != null) {
            BitmapDrawable(context.resources, bitmap)
        } else {
            (context.getDrawable(android.R.drawable.sym_def_app_icon) ?: BitmapDrawable(context.resources, createBitmap(1, 1))).mutate()
        }
        drawable.alpha = PLACEHOLDER_ALPHA
        return drawable
    }

    fun cachedLabel(context: Context, packageName: String): String? = labelCache(context)[packageName]

    private fun labelCache(context: Context): Map<String, String> = try {
        val json = prefs(context).getString(KEY_LABEL_CACHE, null)
        if (json == null) emptyMap()
        else Gson().fromJson<Map<String, String>>(json, object : TypeToken<Map<String, String>>() {}.type).orEmpty()
    } catch (e: Exception) {
        emptyMap()
    }

    // ---- What the arrangement refers to --------------------------------------------------

    /**
     * Every real package the user put somewhere: desktop and folder shortcuts, Start menu
     * pins, taskbar pins and widget providers. The launcher's own programs are left out.
     */
    fun referencedPackages(context: Context): Set<String> {
        val prefs = prefs(context)
        val packages = mutableSetOf<String>()

        try {
            prefs.getString(KEY_DESKTOP_ICONS, null)?.let { json ->
                val rows: List<Map<String, Any?>> =
                    Gson().fromJson(json, object : TypeToken<List<Map<String, Any?>>>() {}.type) ?: emptyList()
                rows.forEach { row ->
                    val type = row["type"] as? String
                    val pkg = row["packageName"] as? String ?: return@forEach
                    if (type == null || type == IconType.APP.name) packages.add(pkg)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not read desktop icons", e)
        }

        for (key in listOf(KEY_PINNED_APPS, Win7TaskbarPins.KEY)) {
            try {
                (prefs.getString(key, null) ?: "").split(",").filter { it.isNotEmpty() }.forEach { packages.add(it) }
            } catch (e: ClassCastException) {
                // An old format; nothing to keep
            }
        }

        try {
            prefs.getString(KEY_DESKTOP_WIDGETS, null)?.let { json ->
                val rows: List<Map<String, Any?>> =
                    Gson().fromJson(json, object : TypeToken<List<Map<String, Any?>>>() {}.type) ?: emptyList()
                rows.forEach { row ->
                    (row["provider"] as? String)?.substringBefore("/")?.takeIf { it.isNotEmpty() }?.let { packages.add(it) }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not read desktop widgets", e)
        }

        // The desktop's own items, from rows old enough to carry no type
        val shellItems = setOf("recycle.bin", "my.computer", "my.briefcase")
        return packages.filterNot { MainActivity.isSystemApp(it) || it.isBlank() || it in shellItems }.toSet()
    }

    /**
     * Saves the icon and name of every referenced app that is installed, so a restore onto a
     * phone without it can still draw it. Icons of apps no longer referenced are dropped.
     */
    fun refreshIconCache(context: Context) {
        val referenced = referencedPackages(context)
        val dir = File(context.filesDir, ICON_CACHE_DIR).apply { mkdirs() }
        val pm = context.packageManager
        val labels = labelCache(context).toMutableMap()

        for (pkg in referenced) {
            val info = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (e: Exception) {
                continue // Not installed: keep whatever was saved for it before
            }
            try {
                labels[pkg] = pm.getApplicationLabel(info).toString()
                val drawable = pm.getApplicationIcon(info)
                val bitmap = createBitmap(ICON_PX, ICON_PX)
                drawable.setBounds(0, 0, ICON_PX, ICON_PX)
                drawable.draw(Canvas(bitmap))
                File(dir, "$pkg.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            } catch (e: Exception) {
                Log.w(TAG, "Could not save the icon of $pkg", e)
            }
        }

        dir.listFiles()?.forEach { file ->
            if (file.name.removeSuffix(".png") !in referenced) file.delete()
        }
        labels.keys.retainAll(referenced)
        prefs(context).edit { putString(KEY_LABEL_CACHE, Gson().toJson(labels)) }
    }

    // ---- Custom wallpapers ---------------------------------------------------------------

    /**
     * Copies every custom wallpaper still held as a picker content URI into filesDir and
     * points the setting at the copy. A content URI is a permission granted to this install
     * on this phone: it means nothing after a reinstall, and the image never made it into a
     * backup. The copy is downscaled to what a desktop can show.
     */
    fun localizeWallpapers(context: Context) {
        val prefs = prefs(context)
        val dir = File(context.filesDir, WALLPAPER_DIR).apply { mkdirs() }
        val metrics = context.resources.displayMetrics
        val maxSide = maxOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1920) * 2

        prefs.all.forEach { (key, value) ->
            if (!key.startsWith("wallpaper_") || !key.endsWith("_uri")) return@forEach
            val uriString = value as? String ?: return@forEach
            if (!uriString.startsWith("content://")) return@forEach
            val uri = Uri.parse(uriString)
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@forEach
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
                val bitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                } ?: return@forEach

                // A new name each time, so a wallpaper decoded from the old file is never
                // mistaken for the new one by anything caching by URI
                val target = File(dir, "${key}_${System.currentTimeMillis()}.jpg")
                target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                bitmap.recycle()

                dir.listFiles()?.filter { it.name.startsWith("${key}_") && it != target }?.forEach { it.delete() }
                // The grant on the original is left alone: the desktop may be reading it
                // right now, and a failed read there forgets the wallpaper altogether.
                prefs.edit { putString(key, Uri.fromFile(target).toString()) }
                Log.d(TAG, "Copied wallpaper $key into $target")
            } catch (e: Exception) {
                Log.w(TAG, "Could not copy wallpaper $key ($uriString)", e)
            }
        }
    }

    // ---- Restores ------------------------------------------------------------------------

    /**
     * Run after settings have been restored from a backup: everything they refer to that is
     * not on this phone is pending, and this install is stamped as the one that owns them.
     */
    fun afterRestore(context: Context) {
        // Permissions belong to the phone they were granted on: the new one has to be asked
        // again, which these flags would otherwise rule out
        prefs(context).edit(commit = true) {
            remove(MainActivity.KEY_NOTIFICATION_PERMISSION_REQUESTED)
            remove(MainActivity.KEY_LOCATION_PERMISSION_REQUESTED)
        }
        val missing = referencedPackages(context).filterNot { isInstalled(context, it) }.toSet()
        savePending(context, missing)
        stampInstall(context)
        Log.d(TAG, "Restore left ${missing.size} apps to install: $missing")
    }

    /**
     * Notices Android's own restore (Auto Backup, or a phone-to-phone transfer), which puts
     * the settings back before the launcher first runs and tells it nothing. The settings
     * then carry an install id that this install's no_backup folder does not.
     *
     * Call before anything reads the arrangement. Returns whether a restore was found.
     */
    fun detectSystemRestore(context: Context): Boolean {
        val stored = try {
            prefs(context).getString(KEY_INSTALL_ID, null)
        } catch (e: ClassCastException) {
            null
        }
        val local = File(context.noBackupFilesDir, INSTALL_ID_FILE).takeIf { it.isFile }?.readText()?.trim()
        if (stored != null && stored != local) {
            Log.d(TAG, "Settings came from another install - treating as a restore")
            afterRestore(context)
            return true
        }
        // A backup made before install ids existed carries none. An update on the same phone
        // looks the same, except that the launcher was installed long ago: settings with a
        // desktop on an install that is hours old came from somewhere else.
        if (stored == null && local == null && prefs(context).contains(KEY_DESKTOP_ICONS)) {
            val installedAt = try {
                context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            } catch (e: Exception) {
                0L
            }
            if (System.currentTimeMillis() - installedAt < 24 * 60 * 60 * 1000L) {
                Log.d(TAG, "Fresh install already holding a desktop - treating as a restore")
                afterRestore(context)
                return true
            }
        }
        if (stored == null || local == null) stampInstall(context)
        return false
    }

    private fun stampInstall(context: Context) {
        val id = UUID.randomUUID().toString()
        File(context.noBackupFilesDir, INSTALL_ID_FILE).writeText(id)
        prefs(context).edit(commit = true) { putString(KEY_INSTALL_ID, id) }
    }

    /** Keys that only describe this install, and so never travel in a backup. */
    val INSTALL_ONLY_KEYS = setOf(KEY_INSTALL_ID)
}
