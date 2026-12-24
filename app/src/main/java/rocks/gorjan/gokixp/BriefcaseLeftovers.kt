package rocks.gorjan.gokixp

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.edit
import java.io.File
import java.io.IOException
import java.security.KeyStore

/**
 * Clears up after My Briefcase, which the launcher no longer has.
 *
 * Its token and settings go. Its files do not: a "My Briefcase" folder on the phone's own
 * storage is left where it is, and copies kept in the app's private storage, which nothing
 * else can reach, are moved to Download/My Briefcase.
 */
object BriefcaseLeftovers {

    private const val TAG = "BriefcaseLeftovers"
    private const val NAME = "briefcase"

    /** Does file work, so call it off the main thread. Does nothing once it has succeeded. */
    fun clear(context: Context) {
        try {
            if (File(context.dataDir, "shared_prefs/$NAME.xml").exists()) {
                context.deleteSharedPreferences(NAME)
                KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry("briefcase_token")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not remove the old connection", e)
        }

        val prefs = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.contains("briefcase_visible")) prefs.edit { remove("briefcase_visible") }

        val folder = File(context.filesDir, NAME)
        folder.listFiles()?.filter { it.isFile }?.forEach { file ->
            try {
                moveToDownloads(context, file)
            } catch (e: Exception) {
                Log.w(TAG, "Could not move ${file.name}; it stays for the next start", e)
            }
        }
        folder.delete() // Only succeeds once it is empty
    }

    private fun moveToDownloads(context: Context, file: File) {
        val resolver = context.contentResolver
        val uri = resolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/My Briefcase")
            }
        ) ?: throw IOException("No place in Downloads")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Could not write to Downloads")
            output.use { out -> file.inputStream().use { it.copyTo(out) } }
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        file.delete()
    }
}
