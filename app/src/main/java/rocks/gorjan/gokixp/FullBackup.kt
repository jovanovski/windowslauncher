package rocks.gorjan.gokixp

import android.content.Context
import android.util.Base64
import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.security.MessageDigest

/**
 * The whole launcher in one JSON file: every preference file it keeps, and the files those
 * preferences point at - imported icons, custom and solid-colour wallpapers, Winamp skins,
 * and the saved pictures of every app on the desktop, so a restore onto a phone without them
 * can still draw them.
 *
 * ```
 * { "format": 2, "createdAt": ..., "prefs": { "<file>": { PrefsBackup snapshot } },
 *   "files": { "<path under filesDir>": "<base64>" } }
 * ```
 *
 * A file holding only a [PrefsBackup] snapshot of the main preferences - what every backup
 * before this one was - still restores.
 *
 * What stays out: My Briefcase (see backup_rules.xml), anything that only describes this
 * install, and other libraries' bookkeeping.
 */
object FullBackup {

    private const val TAG = "FullBackup"
    private const val FORMAT = 2

    /** Preference files that are not ours to carry, or not safe to. */
    private val EXCLUDED_PREFS = setOf("briefcase", BACKUP_STATE_PREFS)
    private val EXCLUDED_PREF_PREFIXES = listOf("com.google", "WebView", "androidx", "com.android")

    /** Top-level names under filesDir that are not part of the user's setup. */
    private val EXCLUDED_FILES = setOf("briefcase", "pdfbox", "generatefid.lock", "PersistedInstallation")

    /** Bigger than this and a file is left out rather than held in memory as base64. */
    private const val MAX_FILE_BYTES = 20L * 1024 * 1024

    /** Main-preference keys that change on their own, and so must not make a sync look new. */
    private val VOLATILE_KEYS = setOf("last_google_drive_sync")

    const val BACKUP_STATE_PREFS = "backup_state"
    private const val KEY_LAST_UPLOADED_HASH = "last_uploaded_hash"

    class Snapshot(val json: String, val contentHash: String)

    /** Builds the backup. Reads every preference and file: call off the main thread. */
    fun create(context: Context): Snapshot {
        // First, the things that would otherwise not survive: wallpapers held as content
        // URIs, and the icons of the apps the desktop refers to.
        try {
            AppRestore.localizeWallpapers(context)
        } catch (e: Exception) {
            Log.w(TAG, "Could not copy custom wallpapers", e)
        }
        try {
            AppRestore.refreshIconCache(context)
        } catch (e: Exception) {
            Log.w(TAG, "Could not save app icons", e)
        }

        val prefs = linkedMapOf<String, Any?>()
        for (name in prefFileNames(context)) {
            val snapshot = PrefsBackup.snapshot(context.getSharedPreferences(name, Context.MODE_PRIVATE))
            if (name == MainActivity.PREFS_NAME) AppRestore.INSTALL_ONLY_KEYS.forEach { snapshot.remove(it) }
            prefs[name] = snapshot
        }

        val files = linkedMapOf<String, String>()
        val root = context.filesDir
        root.listFiles()?.sortedBy { it.name }?.forEach { top ->
            if (top.name in EXCLUDED_FILES || top.name.startsWith(".")) return@forEach
            top.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach { file ->
                if (file.length() > MAX_FILE_BYTES) {
                    Log.w(TAG, "Leaving ${file.name} out of the backup: ${file.length()} bytes")
                } else {
                    files[file.relativeTo(root).invariantSeparatorsPath] =
                        Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                }
            }
        }

        // The hash is over what matters, so an hourly sync with nothing new uploads nothing
        val hashed = linkedMapOf<String, Any?>(
            "prefs" to prefs.mapValues { (name, snap) ->
                if (name == MainActivity.PREFS_NAME) (snap as Map<*, *>).filterKeys { it !in VOLATILE_KEYS } else snap
            },
            "files" to files
        )
        val hash = sha256(Gson().toJson(hashed))

        val backup = linkedMapOf<String, Any?>(
            "format" to FORMAT,
            "createdAt" to System.currentTimeMillis(),
            "prefs" to prefs,
            "files" to files
        )
        val json = GsonBuilder().disableHtmlEscaping().create().toJson(backup)
        Log.d(TAG, "Backup: ${prefs.size} preference files, ${files.size} files, ${json.length} bytes")
        return Snapshot(json, hash)
    }

    /**
     * Puts [json] back: every preference file in it replaced wholesale, every file in it
     * written, then everything the restored setup mentions that is not installed marked as
     * pending (see [AppRestore]). Throws on something that is not a backup, before touching
     * anything. Call off the main thread, and rebuild the UI afterwards.
     */
    fun restore(context: Context, json: String) {
        val parsed = Gson().fromJson(json, Map::class.java) as? Map<*, *>
            ?: throw IllegalArgumentException("Backup is not a JSON object")

        val format = (parsed["format"] as? Number)?.toInt()?.takeIf { parsed["prefs"] is Map<*, *> }
        if (format == null) {
            // A backup from before this format: the main preferences and nothing else
            PrefsBackup.restore(context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE), json)
            AppRestore.afterRestore(context)
            return
        }
        if (format > FORMAT) throw IllegalArgumentException("This backup was made by a newer version of the launcher")

        val prefs = parsed["prefs"] as? Map<*, *> ?: throw IllegalArgumentException("Backup has no settings")
        if (prefs[MainActivity.PREFS_NAME] !is Map<*, *>) throw IllegalArgumentException("Backup has no launcher settings")
        val files = parsed["files"] as? Map<*, *> ?: emptyMap<String, String>()

        // Files first: the preferences point at them
        val root = context.filesDir.canonicalFile
        files.forEach { (rawPath, rawData) ->
            val path = rawPath as? String ?: return@forEach
            val data = rawData as? String ?: return@forEach
            val target = File(root, path).canonicalFile
            // Never outside filesDir, whatever the file says
            if (!target.path.startsWith(root.path + File.separator)) {
                Log.w(TAG, "Skipping $path: outside the app's files")
                return@forEach
            }
            if (path.substringBefore("/") in EXCLUDED_FILES) return@forEach
            try {
                target.parentFile?.mkdirs()
                target.writeBytes(Base64.decode(data, Base64.NO_WRAP))
            } catch (e: Exception) {
                Log.w(TAG, "Could not restore $path", e)
            }
        }

        prefs.forEach { (rawName, snapshot) ->
            val name = rawName as? String ?: return@forEach
            if (!isBackedUpPrefs(name)) return@forEach
            val map = snapshot as? Map<*, *> ?: return@forEach
            PrefsBackup.restore(context.getSharedPreferences(name, Context.MODE_PRIVATE), map, commit = true)
        }

        AppRestore.afterRestore(context)
        Log.d(TAG, "Restored ${prefs.size} preference files and ${files.size} files")
    }

    /** Whether [snapshot] differs from what was last uploaded to Drive. */
    fun isNewSinceUpload(context: Context, snapshot: Snapshot): Boolean =
        state(context).getString(KEY_LAST_UPLOADED_HASH, null) != snapshot.contentHash

    fun markUploaded(context: Context, snapshot: Snapshot) {
        state(context).edit().putString(KEY_LAST_UPLOADED_HASH, snapshot.contentHash).apply()
    }

    /** After a restore the next sync must go up whatever it holds. */
    fun forgetUpload(context: Context) {
        state(context).edit().remove(KEY_LAST_UPLOADED_HASH).apply()
    }

    private fun state(context: Context) = context.getSharedPreferences(BACKUP_STATE_PREFS, Context.MODE_PRIVATE)

    private fun prefFileNames(context: Context): List<String> {
        val dir = File(context.applicationInfo.dataDir, "shared_prefs")
        val onDisk = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".xml") }
            ?.map { it.name.removeSuffix(".xml") }
            .orEmpty()
        // The main file always, even if it has not been flushed to disk yet
        return (listOf(MainActivity.PREFS_NAME) + onDisk).distinct().filter { isBackedUpPrefs(it) }.sorted()
    }

    private fun isBackedUpPrefs(name: String): Boolean =
        name !in EXCLUDED_PREFS && EXCLUDED_PREF_PREFIXES.none { name.startsWith(it) }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}
