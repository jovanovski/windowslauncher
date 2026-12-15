package rocks.gorjan.gokixp

import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.net.Uri
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.provider.Settings
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.SoundPool
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.EditText
import android.widget.VideoView
import android.text.TextWatcher
import android.text.Editable
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.BackEventCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.GestureDetectorCompat
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import rocks.gorjan.gokixp.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import androidx.core.net.toUri
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.scale
import androidx.core.view.isNotEmpty
import kotlin.math.abs
import rocks.gorjan.gokixp.winui.dressTrackBar
import kotlin.math.roundToInt
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.text.SpannableString
import android.util.LruCache
import android.content.ComponentCallbacks2
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.SpannableStringBuilder
import android.text.style.ClickableSpan
import android.text.style.RelativeSizeSpan
import android.text.style.SuperscriptSpan
import android.text.util.Linkify
import java.io.File
import java.io.InputStream
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.appcompat.content.res.AppCompatResources
import rocks.gorjan.gokixp.agent.Agent
import rocks.gorjan.gokixp.agent.AgentAiMemory
import rocks.gorjan.gokixp.agent.AgentAiService
import rocks.gorjan.gokixp.agent.AgentAiSettings
import rocks.gorjan.gokixp.agent.AgentView
import rocks.gorjan.gokixp.agent.AiProvider
import rocks.gorjan.gokixp.agent.TTSService
import rocks.gorjan.gokixp.apps.destroyer.DesktopDestroyerApp
import rocks.gorjan.gokixp.apps.iexplore.InternetExplorerApp
import rocks.gorjan.gokixp.apps.lights.ChristmasLightsManager
import rocks.gorjan.gokixp.apps.lights.SnowfallManager
import rocks.gorjan.gokixp.apps.mm2cars.TaskbarCarsManager
import rocks.gorjan.gokixp.apps.minesweeper.MinesweeperGame
import rocks.gorjan.gokixp.apps.commandprompt.CommandPromptApp
import rocks.gorjan.gokixp.apps.commandprompt.DosEra
import rocks.gorjan.gokixp.apps.notepad.NotepadApp
import rocks.gorjan.gokixp.apps.solitare.SolitareGame
import rocks.gorjan.gokixp.quickglance.QuickGlanceWidget
import rocks.gorjan.gokixp.widgets.DesktopWidgetManager
import rocks.gorjan.gokixp.widgets.DesktopWidgetView
import rocks.gorjan.gokixp.widgets.WidgetPlaceholderView
import rocks.gorjan.gokixp.widgets.WidgetPickerView
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rocks.gorjan.gokixp.theme.*
import rocks.gorjan.gokixp.winui.WinMenuPopup
import rocks.gorjan.gokixp.winui.WinMenuTracker
import rocks.gorjan.gokixp.winui.WinUi
import rocks.gorjan.gokixp.winui.dialog.WinLayout
import rocks.gorjan.gokixp.winui.dialog.WinSkin
import rocks.gorjan.gokixp.winui.dialog.WinSpinButtons
import rocks.gorjan.gokixp.winui.dialog.WinTabView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import androidx.core.view.isEmpty
import androidx.core.view.updateLayoutParams
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.FoldingFeature
import kotlinx.coroutines.flow.collectLatest

class MainActivity : AppCompatActivity(), AppChangeListener {

    val themeManager by lazy { ThemeManager(this) }
    private val fontManager by lazy { FontManager(this) }
    val drawableManager by lazy { DrawableManager(this) }
    private val themeAwareComponents = mutableListOf<ThemeAware>()

    private lateinit var binding: ActivityMainBinding
    private lateinit var dateDay: TextView
    private lateinit var dateOrdinal: TextView
    private lateinit var clockTime: TextView
    private lateinit var handler: Handler
    private lateinit var clockRunnable: Runnable
    private lateinit var startMenu: RelativeLayout
    private lateinit var appsRecyclerView: RecyclerView
    private lateinit var searchBox: EditText
    private var isKeyboardOpen = false
    private var originalStartMenuLayoutParams: RelativeLayout.LayoutParams? = null
    // The menu an app-list folder (Accessories) opened, put away with the start menu
    private var startMenuFolderMenu: WinMenuPopup? = null
    /** The Windows 3.1 Program Manager's menu bar, while that is the start menu. */
    private var win31MenuTracker: WinMenuTracker? = null
    // Adapters auto-(un)register for theme notifications as they're replaced, so a stale adapter
    // is never left in themeAwareComponents. (The `= null` initializer skips the setter.)
    private var appsAdapter: AppsAdapter? = null
        set(value) {
            field?.let { unregisterThemeAware(it) }
            field = value
            value?.let { registerThemeAware(it) }
        }
    private var commandsAdapter: CommandsAdapter? = null
        set(value) {
            field?.let { unregisterThemeAware(it) }
            field = value
            value?.let { registerThemeAware(it) }
        }
    private var cachedAppList: List<AppInfo>? = null
    private var isAppListLoading = false
    private var isCommandsListLoading = false
    private lateinit var contextMenu: ContextMenuView
    private lateinit var gestureDetector: GestureDetectorCompat
    private lateinit var desktopContainer: RelativeLayout

    // Desktops (home screens) side by side; see setupDesktopPages
    private var currentDesktopPage = 0
    /** The page the desktop is scrolled to; fractional while pages slide. */
    private var desktopPagePosition = 0f
    private var desktopPageAnimator: android.animation.ValueAnimator? = null
    private var desktopPageIndicator: LinearLayout? = null
    /** The icon being carried to another desktop by holding it at a screen edge. */
    private var iconCarriedAcrossPages: DesktopIconView? = null
    private var edgeFlipRunnable: Runnable? = null
    private var edgeFlipDirection = 0
    private var desktopPageCompactionPosted = false
    private lateinit var recycleBin: RecycleBinView
    private var myComputer: rocks.gorjan.gokixp.apps.explorer.MyComputerView? = null
    private var briefcaseIcon: rocks.gorjan.gokixp.apps.briefcase.BriefcaseView? = null

    /** The folder shared with a winos computer. One for the whole app; see Briefcase. */
    val briefcase: rocks.gorjan.gokixp.apps.briefcase.Briefcase by lazy {
        rocks.gorjan.gokixp.apps.briefcase.Briefcase.get(this)
    }
    private lateinit var agentView: AgentView
    private lateinit var speechBubbleView: SpeechBubbleView
    private lateinit var quickGlanceWidget: QuickGlanceWidget
    private lateinit var desktopWidgetManager: DesktopWidgetManager
    private lateinit var cursorEffect: ImageView
    private val cursorHandler = Handler(Looper.getMainLooper())
    private var christmasLightsManager: ChristmasLightsManager? = null
    private var snowfallManager: SnowfallManager? = null
    private var taskbarCarsManager: TaskbarCarsManager? = null
    private var desktopDestroyer: DesktopDestroyerApp? = null
    private var jingleBellsMediaPlayer: MediaPlayer? = null
    private var cursorRunnable: Runnable? = null
    private lateinit var notificationBubble: RelativeLayout
    private lateinit var notificationTitle: TextView
    private lateinit var notificationText: TextView
    private val notificationHandler = Handler(Looper.getMainLooper())
    private var notificationHideRunnable: Runnable? = null
    private var notificationTapCallback: (() -> Unit)? = null
    var isStartMenuVisible = false

    // Back gesture tracking
    private var isBackGestureInProgress = false
    private var potentialBackGestureStartTime = 0L
    private val BACK_GESTURE_EDGE_THRESHOLD_DP = 5 // Touch within 20dp from edge is potential back gesture
    private val BACK_GESTURE_TIMEOUT_MS = 300L // If no back gesture confirmed within 300ms, allow touch

    // Update checker
    private val updateCheckHandler = Handler(Looper.getMainLooper())
    private var updateCheckRunnable: Runnable? = null
    private val UPDATE_CHECK_INTERVAL = 3600000L // 1 hour in milliseconds
    private lateinit var updateIcon: LinearLayout
    private var updateDownloadLink: String? = null
    
    // App detection
    private var lastKnownAppCount = 0
    private var appCheckRunnable: Runnable? = null
    private val APP_CHECK_INTERVAL = 30000L // 30 seconds
    private var isContextMenuVisible = false
    private var isProgramsMenuExpanded = false
    private var isStartMenuShowingApps = false // Track Vista start menu state
    // Set by "Open Start with hidden apps"; hidden apps are listed (dimmed) for as long as
    // that session of the start menu stays open, and reset when it closes.
    private var isShowingHiddenApps = false
    private var lastAppliedTheme: String? = null

    /**
     * Whether this phone was running the Windows Phone theme before it moved to its own
     * app. Decides whether the "it moved" notice is shown; see [WP8Migration].
     */
    private var wasWindowsPhoneUser = false
    private var selectedIcon: DesktopIconView? = null
    private val desktopIcons = mutableListOf<DesktopIcon>()
    private val desktopIconViews = mutableListOf<DesktopIconView>()
    private var areDesktopIconsHidden = false // When true, icons are invisible but still tappable
    private var wallpaperSlideRunnable: Runnable? = null
    private var wallpaperSlidePositionMs = 0L // elapsed within the slide cycle, so it resumes where it stopped
    lateinit var floatingWindowManager: FloatingWindowManager
        private set

    /** The Windows 7 superbar's pins; null under every other theme. */
    var win7TaskbarPins: Win7TaskbarPins? = null
        private set
    private var iconInMoveMode: DesktopIconView? = null
    private val customIconMappings = mutableMapOf<String, String>() // packageName -> customIconPath
    private val customNameMappings = mutableMapOf<String, String>() // packageName -> customName

    // Foldable device state
    private var isFoldableUnfolded = false


    // System apps configuration
    private val systemAppActions = mutableMapOf<String, (AppInfo?) -> Unit>() // packageName -> action function with optional AppInfo

    // Permission request codes
    private val CALENDAR_PERMISSION_REQUEST_CODE = 1003
    private val AUDIO_PERMISSION_REQUEST_CODE = 200
    private val VIDEO_PERMISSION_REQUEST_CODE = 201
    private val STORAGE_PERMISSION_REQUEST_CODE = 202


    // When the wallpaper selection dialog is open, its Browse button sets this so the
    // picked image updates the dialog's live preview instead of jumping to the target dialog.
    private var onWallpaperImagePicked: ((Uri) -> Unit)? = null

    // Image picker launcher for wallpaper selection
    private val imagePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { selectedUri ->
            val previewHandler = onWallpaperImagePicked
            if (previewHandler != null) {
                onWallpaperImagePicked = null
                previewHandler(selectedUri)
            } else {
                handleSelectedImage(selectedUri)
            }
        }
    }

    // When the Change Icon dialog's Browse button is used, this receives the path of the
    // image the user picked, after it has been imported into the app's own icon storage.
    private var onCustomIconImagePicked: ((String) -> Unit)? = null

    // Image picker launcher for importing an icon from the device (keeps PNG transparency)
    private val customIconPickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val pickedHandler = onCustomIconImagePicked
        onCustomIconImagePicked = null
        if (uri != null && pickedHandler != null) {
            val importedPath = importCustomIconFromUri(uri)
            if (importedPath != null) {
                pickedHandler(importedPath)
            } else {
                showNotification("Change Icon", "That image could not be used as an icon")
            }
        }
    }

    // The Screen Saver list's Custom... entry sets this before opening the picker, so the
    // chosen video can go into the dialog's own preview.
    private var onScreensaverVideoPicked: ((Uri?) -> Unit)? = null

    // OpenDocument rather than GetContent: the screensaver has to be able to play this video
    // again after a reboot, and only OpenDocument hands out a grant that survives one.
    private val screensaverVideoPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val pickedHandler = onScreensaverVideoPicked
            onScreensaverVideoPicked = null
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (e: SecurityException) {
                    Log.w("MainActivity", "Could not keep read access to the chosen video", e)
                }
            }
            pickedHandler?.invoke(uri)
        }

    // My Briefcase's "Add a File..." - OpenDocument rather than GetContent so the bytes can
    // be read straight through, whatever app is holding them.
    private val briefcaseFilePickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) putUriInBriefcase(uri)
        }

    // Winamp's "Load skin...". A .wsz has no MIME type of its own, so the picker shows everything.
    private val winampSkinPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) winampAppInstance?.importSkin(uri)
        }

    // Notepad image pickers
    private var currentNotepadApp: NotepadApp? = null




    private val notepadGalleryPickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        currentNotepadApp?.onImageSelected(uri)
    }

    // Paint's File > Open. Whichever Paint window asked is the one the picture comes back to.
    private var currentPaintApp: rocks.gorjan.gokixp.apps.paint.PaintApp? = null

    private val paintGalleryPickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        currentPaintApp?.onPictureChosen(uri)
    }

    /**
     * Whether this app is the phone's dialler.
     *
     * Asked of the system every time rather than remembered: the user can hand the role to
     * something else from Android's own screens at any moment, and a flag of ours that says
     * otherwise is a flag that lies about which app the next call is going to.
     */
    private fun holdsDialerRole(): Boolean = try {
        getSystemService(android.app.role.RoleManager::class.java)
            ?.isRoleHeld(android.app.role.RoleManager.ROLE_DIALER) == true
    } catch (e: Exception) {
        Log.w("MainActivity", "Could not ask about the phone role", e)
        false
    }

    /** The wall, while it is up. Null the rest of the time. See [enforceDefaultAppRoles]. */
    private var defaultAppsGate: DefaultAppsGate? = null

    /** Whether this app is the phone's messaging app. Read on the same terms as above. */
    private fun holdsSmsRole(): Boolean = try {
        getSystemService(android.app.role.RoleManager::class.java)
            ?.isRoleHeld(android.app.role.RoleManager.ROLE_SMS) == true
    } catch (e: Exception) {
        Log.w("MainActivity", "Could not ask about the messaging role", e)
        false
    }

    /**
     * The system's default-apps screen, come back from.
     *
     * Only a prompt to look again: whether the role was actually given away is read from
     * the system, not from the result, which on this screen says nothing either way.
     * A user who leaves it by swiping home rather than by backing out of it produces no
     * result at all - [onResume] covers that, and covers this one a second time, harmlessly.
     */
    private val defaultAppsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        enforceDefaultAppRoles()
    }

    /**
     * Puts the wall up, or takes it down.
     *
     * The launcher can still be the phone's phone app and its messaging app, because the
     * shell that had a People app, a call screen and a conversation view - Windows Phone
     * 8.1 - moved out to its own launcher and left the roles behind. Holding either one
     * here means every call and every text message on the device is being routed to a
     * shell with nowhere to put it, and a message delivered to this app is a message no
     * other app is given, so one arriving now is one nobody ever sees.
     *
     * So it is not a warning to be dismissed. The launcher is covered until the roles are
     * somewhere they can be answered.
     *
     * A Phone Dialer and a mail program were built for this desktop and the wall came down
     * for them; both were then taken back out, so it is up again and covers both roles as
     * it originally did. Anything that puts either program back has to take it down again.
     *
     * Called on every resume, which is what makes it self-clearing: the way out of here is
     * Android's own screens, and coming back from one is a resume.
     */
    private fun enforceDefaultAppRoles() {
        val dialerHeld = holdsDialerRole()
        val smsHeld = holdsSmsRole()

        if (!dialerHeld && !smsHeld) {
            hideDefaultAppsGate()
            return
        }

        val root = findViewById<RelativeLayout>(R.id.root_container) ?: return
        val gate = defaultAppsGate ?: DefaultAppsGate(
            context = this,
            theme = themeManager.getSelectedTheme(),
            onChoosePhoneApp = {
                openDefaultAppChooser(android.app.role.RoleManager.ROLE_DIALER)
            },
            onChooseMessagingApp = {
                openDefaultAppChooser(android.app.role.RoleManager.ROLE_SMS)
            },
            // The other way out, and on some phones the only one: a device with no second
            // messaging app installed has no other app to give the role to from the two
            // buttons above, and Android will not simply take it back.
            onOpenDefaultApps = { openDefaultAppChooser(null) }
        ).also { created ->
            defaultAppsGate = created
            // Above everything, including the floating windows (50dp) and the shutdown
            // splash (1000dp), so nothing the launcher can be left showing draws over it.
            created.elevation = 2000f * resources.displayMetrics.density
            root.addView(
                created,
                RelativeLayout.LayoutParams(
                    RelativeLayout.LayoutParams.MATCH_PARENT,
                    RelativeLayout.LayoutParams.MATCH_PARENT
                )
            )
            playSound(R.raw.warning_xp)
        }
        gate.update(dialerHeld, smsHeld)
    }

    private fun hideDefaultAppsGate() {
        defaultAppsGate?.let { gate ->
            (gate.parent as? ViewGroup)?.removeView(gate)
        }
        defaultAppsGate = null
    }

    /**
     * Opens Android's own list of the apps that can hold [roleName], or the whole list.
     *
     * A role cannot be handed back: the only thing an app may do is ask for one, and this
     * app is trying to be rid of it. So this is the settings screen and nothing else, tried
     * most specific first - the page for that single role, then the whole default-apps
     * list, which is where every phone that has the one also has the other.
     */
    private fun openDefaultAppChooser(roleName: String?) {
        val screens = listOfNotNull(
            // Not in the SDK, but what Android's own settings use to link to one role's
            // page, and what lands the user on the right list rather than on a list of
            // lists. Resolved before it is launched, so a phone without it costs nothing.
            roleName?.let {
                Intent("android.intent.action.MANAGE_DEFAULT_APP")
                    .putExtra("android.intent.extra.ROLE_NAME", it)
            },
            Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        )
        for (screen in screens) {
            if (packageManager.resolveActivity(screen, 0) == null) continue
            try {
                defaultAppsLauncher.launch(screen)
                return
            } catch (e: Exception) {
                Log.w("MainActivity", "Could not open the default-apps screen", e)
            }
        }
        val message = "This phone has no default apps screen. Its own settings are the " +
            "only way to change this."
        defaultAppsGate?.showProblem(message) ?: showNotification("Default apps", message)
    }

    private val notepadCameraPickerLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success: Boolean ->
        if (success) {
            // Camera captured successfully, URI is already set
            currentNotepadApp?.onImageSelected(pendingCameraUri)
        }
        pendingCameraUri = null
    }

    private var pendingCameraUri: Uri? = null

    // Preferences export/import launchers
    private var pendingExportJson: String? = null
    private var pendingImportCallback: (() -> Unit)? = null
    private lateinit var googleDriveHelper: GoogleDriveHelper

    private val exportPrefsLauncher = registerForActivityResult(CreateDocument("todo/todo")) { uri: Uri? ->
        uri?.let { selectedUri ->
            try {
                val jsonString = pendingExportJson
                if (jsonString != null) {
                    contentResolver.openOutputStream(selectedUri)?.use { outputStream ->
                        outputStream.write(jsonString.toByteArray())
                    }
                    showNotification("Backup", "Settings exported successfully")
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error writing export file", e)
                showNotification("Backup", "Export failed: ${e.message}")
            } finally {
                pendingExportJson = null
            }
        }
    }

    private val importPrefsLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { selectedUri ->
            try {
                val jsonString = contentResolver.openInputStream(selectedUri)?.use { inputStream ->
                    inputStream.bufferedReader().use { it.readText() }
                }

                if (jsonString != null) restoreFullBackup(jsonString, "Settings restored from file")
            } catch (e: Exception) {
                Log.e("MainActivity", "Error importing preferences", e)
                showNotification("Import Failed", "Import failed: ${e.message}")
            }
        }
    }

    // Google Sign-In launcher for Google Drive
    private val googleSignInLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        Log.d("MainActivity", "Google Sign-In result received: resultCode=${result.resultCode}")
        if (result.resultCode == RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                Log.d("MainActivity", "Google Sign-In successful: ${account.email}")
                googleDriveHelper.handleSignInResult(account)
                showNotification("Google Drive", "Signed in successfully")

                // Execute pending action
                Log.d("MainActivity", "Executing pending callback")
                pendingImportCallback?.invoke()
                pendingImportCallback = null
            } catch (e: ApiException) {
                Log.e("MainActivity", "Google Sign-In failed: code=${e.statusCode}", e)
                showNotification("Google Drive", "Sign-in failed: ${e.message}")
                pendingImportCallback = null
            } catch (e: Exception) {
                Log.e("MainActivity", "Unexpected error during sign-in", e)
                showNotification("Google Drive", "Sign-in error: ${e.message}")
                pendingImportCallback = null
            }
        } else {
            Log.w("MainActivity", "Google Sign-In cancelled or failed: resultCode=${result.resultCode}")

            // If resultCode is RESULT_CANCELED (0), it means the sign-in was cancelled
            // This often happens when OAuth credentials are not properly configured
            if (result.resultCode == RESULT_CANCELED) {
                showNotification("Google Drive", "Sign-in cancelled. Note: Google Drive API requires OAuth configuration.")
            } else {
                showNotification("Google Drive", "Sign-in failed (code: ${result.resultCode})")
            }
            pendingImportCallback = null
        }
    }

    // Sound system
    private lateinit var soundPool: SoundPool
    private val soundIds = mutableMapOf<Int, Int>() // Maps resource ID to sound ID
    private var chargingReceiver: BroadcastReceiver? = null
    private var privateSpaceReceiver: BroadcastReceiver? = null

    // Easter egg sounds (sorted by filename)
    private val eggSounds = listOf(
        R.raw.developers1,
        R.raw.developers2,
        R.raw.ilovethiscompany
    )
    private var currentEggSoundIndex = 0
    private var profilePictureView: ImageView? = null
    private var profileNameView: TextView? = null
    private lateinit var screensaverManager: ScreensaverManager

    // Auto-sync for Google Drive
    private val autoSyncHandler = Handler(Looper.getMainLooper())
    private var autoSyncRunnable: Runnable? = null
    private val AUTO_SYNC_INTERVAL = 3600000L // 1 hour in milliseconds

    /**
     * Retells the last sync in Display Properties' Backup & Restore section.
     *
     * The Drive sync runs on its own hourly timer whether or not that window is open, so
     * the line it writes into is only sometimes on screen; [createAndShowWallpaperDialog]
     * points this at the current one, as the permission-error updaters below do.
     */
    private var updateLastDriveSyncText: (() -> Unit)? = null

    // Permission error update functions for wallpaper dialog
    private var updateEmailPermissionError: (() -> Unit)? = null
    private var updateNotificationDotsPermissionError: (() -> Unit)? = null

    /**
     * Attribution tags are an API 30 diagnostics feature. On Android 10 there is no
     * equivalent, so fall back to the plain context.
     */
    private fun Context.attributionContext(tag: String): Context =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) createAttributionContext(tag) else this

    private fun getMediaDuration(resourceId: Int): Long {
        return try {
            val audioContext = attributionContext("system")
            val mediaPlayer = MediaPlayer.create(audioContext, resourceId)
            val duration = mediaPlayer?.duration?.toLong() ?: 3000L
            mediaPlayer?.release()
            // Add 500ms buffer to ensure we don't cut off early
            val bufferedDuration = duration
            Log.d("MainActivity", "Media duration: ${duration}ms, buffered: ${bufferedDuration}ms")
            bufferedDuration
        } catch (e: Exception) {
            Log.w("MainActivity", "Could not get media duration for resource $resourceId", e)
            3000L // Default fallback
        }
    }
    
    companion object {
        const val PREFS_NAME = "taskbar_widget_prefs"  // Public constant for shared preferences name

        /** Where the Color... button's solid wallpapers are written, under filesDir. */
        private const val SOLID_WALLPAPER_DIR = "solid_wallpapers"

        /** The Color dialog's basic colours, row by row, as Windows lays them out. */
        private val BASIC_COLORS = intArrayOf(
            0xFF8080, 0xFFFF80, 0x80FF80, 0x00FF80, 0x80FFFF, 0x0080FF, 0xFF80C0, 0xFF80FF,
            0xFF0000, 0xFFFF00, 0x80FF00, 0x00FF40, 0x00FFFF, 0x0080C0, 0x8080C0, 0xFF00FF,
            0x804040, 0xFF8040, 0x00FF00, 0x008080, 0x004080, 0x8080FF, 0x800040, 0xFF0080,
            0x800000, 0xFF8000, 0x008000, 0x008040, 0x0000FF, 0x0000A0, 0x800080, 0x8000FF,
            0x400000, 0x804000, 0x004000, 0x004040, 0x000080, 0x000040, 0x400040, 0x400080,
            0x000000, 0x808000, 0x808040, 0x808080, 0x408080, 0xC0C0C0, 0x3A6EA5, 0xFFFFFF,
        )
        private const val KEY_DESKTOP_ICONS = "desktop_icons"
        private const val KEY_DESKTOP_CURRENT_PAGE = "desktop_current_page"
        private const val KEY_PINNED_APPS = "pinned_apps"
        private const val KEY_HIDDEN_APPS = "hidden_apps"

        /**
         * Programs that were part of the shell once and are not any more.
         *
         * Retiring one is a matter of adding its package here; see
         * [purgeRetiredSystemApps], which takes it back out of whatever the user had
         * done with it.
         */
        private val RETIRED_SYSTEM_APPS =
            setOf("system.msn", "system.registry_editor", "system.dialer")

        /** What Start's app list files under Accessories, and in which of its folders. */
        private val ACCESSORIES_ENTERTAINMENT = listOf("system.winamp", "system.wmp")
        private val ACCESSORIES_GAMES = listOf(
            "system.freecell", "system.hearts", "system.minesweeper",
            "system.pinball", "system.solitare", "system.destroyer"
        )
        private val ACCESSORIES_OWN =
            listOf(
                "system.clock", "system.command_prompt", "system.internet_explorer",
                "system.notepad", "system.paint", "system.explorer"
            )
        /** Windows' own names for programs whose exe name here is a different one. */
        private val PROGRAM_ALIASES = mapOf(
            "sol" to "system.solitare",
            "solitaire" to "system.solitare",
            "winmine" to "system.minesweeper",
            "command" to "system.command_prompt",
            "iexplorer" to "system.internet_explorer"
        )
        private val ACCESSORIES_PROGRAMS =
            (ACCESSORIES_ENTERTAINMENT + ACCESSORIES_GAMES + ACCESSORIES_OWN).toSet()

        /** Which of [RETIRED_SYSTEM_APPS] have already been swept out of the user's arrangement. */
        private const val KEY_RETIRED_APPS_PURGED = "retired_system_apps_purged"

        /**
         * Custom-icon maps belonging to themes this launcher no longer renders.
         *
         * [AppTheme.all] does not list Windows Phone 8.1 - it ships as its own launcher
         * now - and two sweeps read their list of live icon maps from it:
         * [purgeRetiredSystemApps], which would stop cleaning the WP8 map, and - far worse -
         * [pruneUnusedImportedIcons], which *deletes* every imported icon file no live map
         * still points at. Left out, that sweep would wipe the imported icons of everyone
         * who had been running the phone theme, on their first launch after updating,
         * before they had any chance to carry them over.
         *
         * So the key stays named here. The theme is gone; its icons are still the user's.
         */
        private val RETIRED_CUSTOM_ICON_KEYS = listOf(WP8_CUSTOM_ICONS_KEY)

        /** Window key for My Computer opened from the Windows 7 start menu with no desktop icon. */
        private const val WIN7_START_MENU_COMPUTER_ID = "start_menu"
        /** Icons across a row of the Windows 3.1 Program Manager's group window. */
        private const val WIN31_GROUP_COLUMNS = 4

        /**
         * Where Windows Phone 8.1 went. Shown once to the people who were running it.
         *
         * Its own repository, and so its own release feed - this launcher's updater still
         * points at this launcher's releases and must not be pointed here.
         */
        private const val WINDOWS_PHONE_LAUNCHER_URL =
            "https://github.com/jovanovski/windowsphonelauncher/releases/latest"
        private const val KEY_SOUND_MUTED = "sound_muted"
        private const val KEY_PLAY_EMAIL_SOUND = "play_email_sound"
        private const val KEY_SHOW_NOTIFICATION_DOTS = "show_notification_dots"
        private const val KEY_CLOCK_24_HOUR = "clock_24_hour"
        private const val KEY_KNOWN_APPS = "known_apps"
        private const val KEY_ROVER_VISIBLE = "rover_visible"
        private const val KEY_AGENT_ABOVE_WIDGETS = "agent_above_widgets"
        private const val KEY_RECYCLE_BIN_VISIBLE = "recycle_bin_visible"
        private const val KEY_MY_COMPUTER_VISIBLE = "my_computer_visible"
        private const val KEY_BRIEFCASE_VISIBLE = "briefcase_visible"
        private const val KEY_SHORTCUT_ARROW_VISIBLE = "shortcut_arrow_visible"
        private const val KEY_WALLPAPER_XP_PATH = "wallpaper_xp_path"
        private const val KEY_WALLPAPER_XP_URI = "wallpaper_xp_uri"
        private const val KEY_WALLPAPER_CLASSIC_PATH = "wallpaper_classic_path"
        private const val KEY_WALLPAPER_CLASSIC_URI = "wallpaper_classic_uri"
        private const val KEY_WALLPAPER_VISTA_PATH = "wallpaper_vista_path"
        private const val KEY_WALLPAPER_VISTA_URI = "wallpaper_vista_uri"
        private const val KEY_WALLPAPER_WIN7_PATH = "wallpaper_win7_path"
        private const val KEY_WALLPAPER_WIN7_URI = "wallpaper_win7_uri"
        private const val KEY_WALLPAPER_WIN31_PATH = "wallpaper_win31_path"
        private const val KEY_WALLPAPER_WIN31_URI = "wallpaper_win31_uri"
        private const val KEY_WALLPAPER_XP_FOCUS_X = "wallpaper_xp_focus_x"
        private const val KEY_WALLPAPER_CLASSIC_FOCUS_X = "wallpaper_classic_focus_x"
        private const val KEY_WALLPAPER_VISTA_FOCUS_X = "wallpaper_vista_focus_x"
        private const val KEY_WALLPAPER_WIN7_FOCUS_X = "wallpaper_win7_focus_x"
        private const val KEY_WALLPAPER_WIN31_FOCUS_X = "wallpaper_win31_focus_x"
        private const val KEY_SLIDE_WALLPAPER_ENABLED = "slide_wallpaper_enabled"
        private const val KEY_SLIDE_WALLPAPER_DURATION = "slide_wallpaper_duration" // whole 0->max->0 cycle, in seconds
        private const val DEFAULT_SLIDE_WALLPAPER_DURATION = 10
        private const val KEY_CURSOR_VISIBLE = "cursor_visible"
        private const val KEY_ICON_TEXT_BACKGROUND_VISIBLE = "icon_text_background_visible"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_CUSTOM_NAMES = "custom_names"
        private const val KEY_WEATHER_DATA = "weather_data"
        private const val KEY_WEATHER_TIMESTAMP = "weather_timestamp"
        private const val KEY_WEATHER_UNIT = "weather_unit"
        private const val KEY_AQI_DATA = "aqi_data"
        private const val KEY_AQI_TIMESTAMP = "aqi_timestamp"
        private const val KEY_QUICK_GLANCE_VISIBLE = "quick_glance_visible"
        private const val KEY_AGENT_X = "agent_x"
        private const val KEY_AGENT_Y = "agent_y"
        private const val KEY_CURRENT_AGENT = "current_agent_id"
        private const val KEY_WIDGET_X = "widget_x"
        private const val KEY_WIDGET_Y = "widget_y"
        private const val KEY_SHOW_CALENDAR_EVENTS = "show_calendar_events"
        private const val KEY_IE_HOMEPAGE = "ie_homepage"
        const val KEY_NOTIFICATION_PERMISSION_REQUESTED = "notification_permission_requested"
        /** That location (for the taskbar's weather and air quality) was asked for once. */
        const val KEY_LOCATION_PERMISSION_REQUESTED = "location_permission_requested"
        private const val KEY_START_BANNER_98 = "start_banner_98"
        private const val KEY_GESTURE_BAR_VISIBLE = "gesture_bar_visible"
        private const val KEY_CHRISTMAS_LIGHTS_VISIBLE = "christmas_lights_visible"
        private const val KEY_CHRISTMAS_LIGHTS_MARGIN = "christmas_lights_margin"
        private const val KEY_MM2_CARS_VISIBLE = "mm2_cars_visible"
        private const val KEY_TASKBAR_HEIGHT_OFFSET = "taskbar_height_offset"
        private const val KEY_UI_SCALE_PERCENT = "ui_scale_percent"
        /** Followed by the percentage, see [DesktopArrangement]. */
        private const val KEY_DESKTOP_ICONS_AT_SIZE = "desktop_icons_at_"
        /** The largest Start menu with its margins, see start_menu in activity_main.xml. */
        private const val START_MENU_WIDTH_DP = 417
        private const val START_MENU_HEIGHT_DP = 670
        private const val KEY_SHOWN_WELCOME_FOR_VERSION = "shown_welcome_for_version"
        private const val KEY_SYSTEM_TRAY_VISIBLE = "system_tray_visible"
        // The int this used to be: the spinner's position back when the list was
        // (None), 3D Pipes, Underwater. Read once and rewritten as KEY_SELECTED_SCREENSAVER_ID.
        private const val KEY_SELECTED_SCREENSAVER = "selected_screensaver"
        private const val KEY_SELECTED_SCREENSAVER_ID = "selected_screensaver_id"
        private const val KEY_SCREENSAVER_CUSTOM_VIDEO = "screensaver_custom_video"
        private const val KEY_SCREENSAVER_TIMEOUT = "screensaver_timeout"
        private const val KEY_LAST_GOOGLE_DRIVE_SYNC = "last_google_drive_sync"
        private const val KEY_AUTO_SYNC_GOOGLE_DRIVE = "auto_sync_google_drive"
        private const val KEY_WINDOW_STATES = "window_states"
        private const val KEY_TAP_TO_HIDE_ICONS = "tap_to_hide_icons"
        private const val KEY_TAP_TASKBAR_TO_SEARCH = "tap_taskbar_to_search"
        private const val KEY_OPEN_URLS_IN_IE = "open_urls_in_ie"
        private const val KEY_SHOW_AQI = "show_aqi"
        private const val AIRCARE_URL = "https://getaircare.com"

        // The screensavers themselves are listed in SaverCatalog.kt
        private const val DEFAULT_SCREENSAVER_TIMEOUT = 30 // Default 30 seconds
        // Up to what the three-digit Wait field holds. It used to stop at a minute, which left
        // no way to make the saver wait long enough for reading.
        private val SCREENSAVER_TIMEOUT_RANGE = 10..999
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1001
        private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 1002
        private const val STARTUP_PERMISSIONS_REQUEST_CODE = 1004

        // System app package name prefix
        private const val SYSTEM_APP_PREFIX = "system."

        // Icons the user imported from their device live here, under filesDir.
        // Icon mappings store them as "imported_icons/<file>.png" so they're told apart from asset icons.
        private const val IMPORTED_ICONS_DIR = "imported_icons"

        // Standard size icons are rendered at
        private const val ICON_SIZE_PX = 288

        /**
         * Longest edge a bundled wallpaper is decoded to when it is only being previewed.
         *
         * The largest thing that shows one is the picker's 138x102dp monitor.
         * See [loadWallpaperPreview].
         */
        private const val WALLPAPER_PREVIEW_PX = 512

        private var instance: MainActivity? = null

        /**
         * Every app icon the launcher has squared off, for the life of the process.
         *
         * A process-wide cache rather than a field on the activity, because a theme switch
         * is a recreate: one per activity meant the new one started with nothing and
         * decoded, scaled and squared every installed app again - a second or so of work
         * on the way into a theme, and a second full set of icons in memory for as long as
         * the outgoing activity was still being collected. The contents do not depend on
         * the theme: system programs take their artwork straight from the theme without
         * coming through here, and a hand-picked icon is keyed by the file it came from.
         *
         * An eighth of the heap, and the memory-pressure callbacks still trim it.
         */
        private val iconBitmapCache: LruCache<String, Bitmap> by lazy {
            val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt() // KB
            val cacheSize = maxMemory / 8 // Use 1/8th of available memory
            Log.d("MainActivity", "Initializing icon cache with size: ${cacheSize}KB (max memory: ${maxMemory}KB)")

            object : LruCache<String, Bitmap>(cacheSize) {
                override fun sizeOf(key: String, bitmap: Bitmap): Int {
                    return bitmap.byteCount / 1024 // Size in KB
                }
            }
        }

        fun getInstance(): MainActivity? = instance

        // Check if a package name is a system app
        fun isSystemApp(packageName: String): Boolean {
            return packageName.startsWith(SYSTEM_APP_PREFIX)
        }
        
        // Get user name from SharedPreferences (accessible to other parts of the app)
        fun getUserName(context: Context): String {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getString(KEY_USER_NAME, "User") ?: "User"
        }

        // Safe getter for integer preferences that handles type mismatches from corrupted imports
        private fun android.content.SharedPreferences.safeGetInt(key: String, defaultValue: Int): Int {
            return try {
                getInt(key, defaultValue)
            } catch (e: ClassCastException) {
                // Handle corrupted data from incorrect import
                Log.w("MainActivity", "Corrupted int preference for key: $key, resetting to default", e)
                edit().remove(key).apply()
                defaultValue
            }
        }

        // Grid constants (deprecated - will be calculated dynamically)
        @Deprecated("Use calculateGridRows() instead")
        private const val GRID_ROWS = 8
        @Deprecated("Use calculateGridColumns() instead")
        private const val GRID_COLUMNS = 5

        // Orientation enum
        enum class ScreenOrientation {
            PORTRAIT,
            LANDSCAPE
        }

        // Start banner cycling order: 98 -> me -> 2000 -> 95 -> back to 98
        private val START_BANNER_CYCLE = arrayOf(
            "start_banner_98",
            "start_banner_me",
            "start_banner_2000",
            "start_banner_95"
        )

        // Map banner names to resource IDs
        private val BANNER_RESOURCE_MAP = mapOf(
            "start_banner_98" to R.drawable.start_banner_98,
            "start_banner_me" to R.drawable.start_banner_me,
            "start_banner_2000" to R.drawable.start_banner_2000,
            "start_banner_95" to R.drawable.start_banner_95
        )
    }

    /**
     * Gets the drawable resource ID for a banner name.
     * @return Resource ID or 0 if not found
     */
    private fun getBannerResourceId(bannerName: String): Int {
        return BANNER_RESOURCE_MAP[bannerName] ?: 0
    }


    /**
     * Notifies all registered components that the theme has changed.
     */
    private fun notifyThemeChanged(theme: AppTheme) {
        // Iterate a copy: a component's onThemeChanged() may add/remove views (and thus mutate
        // the list via attach/detach) while we're notifying.
        themeAwareComponents.toList().forEach { it.onThemeChanged(theme) }
    }

    /**
     * Registers a component to receive theme-change notifications via [notifyThemeChanged].
     * Idempotent. Desktop icon views and the context menu call this from onAttachedToWindow();
     * adapters register through their field setters. Pair every register with [unregisterThemeAware].
     */
    fun registerThemeAware(component: ThemeAware) {
        if (component !in themeAwareComponents) themeAwareComponents.add(component)
    }

    /** Removes a component previously registered with [registerThemeAware]. */
    fun unregisterThemeAware(component: ThemeAware) {
        themeAwareComponents.remove(component)
    }

    /**
     * Applies a Plus! 95 theme override on top of Windows Classic. Passing "default" clears the override.
     * Refreshes cursor, recycle bin / my computer icons, wallpaper, and the Classic gray menu tint.
     */
    fun applyPlus95Theme(slug: String) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit { putString(ThemeManager.KEY_PLUS95_THEME, slug) }

        // Release any cached click player since the active sound may have changed
        plus95ClickPlayer?.release()
        plus95ClickPlayer = null
        plus95ClickPlayerKey = null

        val plus95 = themeManager.getActivePlus95()

        // Refresh cursor
        if (::cursorEffect.isInitialized) {
            applyCursorNormalDrawable()
        }

        // Refresh all registered theme-aware components (desktop icons, context menu, start-menu
        // adapters) so their icons/colours reload from the newly selected Plus! slug.
        notifyThemeChanged(themeManager.getSelectedTheme())

        // Wallpaper — write the Plus! theme's own wallpaper (or the default) under the Classic
        // keys. Resolve from the slug + asset existence, NOT getActivePlus95(): this method also
        // runs while switching XP→Classic *before* the base theme flips, so getActivePlus95()
        // would still be null and we'd wrongly stage the default wallpaper. Themes that don't
        // ship a wall.jpg (e.g. the Plus! 98 set) fall back to the default Classic wallpaper.
        val classicPath = plus95WallpaperPath(slug) ?: "wallpapers/Windows ME (m).jpg"
        prefs.edit {
            putString(KEY_WALLPAPER_CLASSIC_PATH, classicPath)
            remove(KEY_WALLPAPER_CLASSIC_URI)
        }
        if (themeManager.getSelectedTheme() is AppTheme.WindowsClassic) {
            applyCustomWallpaperFromAssets(classicPath)
        }

        // Menu colour walker — tint or untint the Windows Classic gray
        val targetColor = plus95?.menuColor ?: ThemeManager.CLASSIC_GRAY
        val root = findViewById<View>(R.id.main_background)
        if (root != null) applyPlus95MenuColor(root, targetColor)

        // Announce the newly applied theme with its startup sound (start.ogg), if it ships one.
        if (plus95 != null && plus95.startupAsset != null) {
            playPlus95StartupSound(plus95.slug, plus95.startupAsset)
        }
    }

    /**
     * Walks a view tree and swaps any ColorDrawable / GradientDrawable whose color is the
     * stock Classic gray (#d3cec7) with `newColor`. Intended to tint taskbar, start menu,
     * dialog, and system tray gray surfaces without editing each XML.
     */
    fun applyPlus95MenuColor(root: View, newColor: Int) {
        val stack = ArrayDeque<View>()
        stack.addLast(root)
        while (stack.isNotEmpty()) {
            val v = stack.removeLast()
            tintClassicGrayBackground(v, newColor)
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) stack.addLast(v.getChildAt(i))
            }
        }
    }

    /**
     * Colours that count as a repaintable "Classic gray" surface: the stock gray plus every
     * Plus! menu colour. Matching all of them — not just the stock gray — lets us re-tint
     * surfaces that a previous Plus! theme already painted. Otherwise switching between Plus!
     * themes, or reverting to Default, left stale colours behind until an app restart
     * re-inflated the layouts fresh (the reported "needs a restart to take effect" bug).
     */
    private val plus95RepaintableColors: Set<Int> by lazy {
        ThemeManager.PLUS95_THEMES.mapTo(mutableSetOf(ThemeManager.CLASSIC_GRAY)) { it.menuColor }
    }

    private fun tintClassicGrayBackground(view: View, newColor: Int) {
        val bg = view.background ?: return
        when (bg) {
            is android.graphics.drawable.ColorDrawable -> {
                if (bg.color in plus95RepaintableColors) {
                    view.setBackgroundColor(newColor)
                }
            }
            is android.graphics.drawable.GradientDrawable -> {
                if (gradientColorIsRepaintable(bg)) {
                    bg.mutate()
                    (bg as android.graphics.drawable.GradientDrawable).setColor(newColor)
                }
            }
            is android.graphics.drawable.LayerDrawable -> {
                for (i in 0 until bg.numberOfLayers) {
                    val layer = bg.getDrawable(i)
                    if (layer is android.graphics.drawable.GradientDrawable && gradientColorIsRepaintable(layer)) {
                        layer.mutate()
                        (layer as android.graphics.drawable.GradientDrawable).setColor(newColor)
                    }
                }
            }
        }
    }

    private fun gradientColorIsRepaintable(drawable: android.graphics.drawable.GradientDrawable): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.N) return false
        val stateList = drawable.color ?: return false
        return stateList.defaultColor in plus95RepaintableColors
    }

    // ========== Theme-Specific Resource Helper Methods ==========

    /**
     * Gets the wallpaper storage keys for the current theme.
     * Returns Pair(path_key, uri_key)
     */
    private fun getCurrentThemeWallpaperKeysTypeSafe(): Pair<String, String> {
        return when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsClassic -> Pair(KEY_WALLPAPER_CLASSIC_PATH, KEY_WALLPAPER_CLASSIC_URI)
            AppTheme.WindowsXP -> Pair(KEY_WALLPAPER_XP_PATH, KEY_WALLPAPER_XP_URI)
            AppTheme.WindowsVista -> Pair(KEY_WALLPAPER_VISTA_PATH, KEY_WALLPAPER_VISTA_URI)
            AppTheme.Windows7 -> Pair(KEY_WALLPAPER_WIN7_PATH, KEY_WALLPAPER_WIN7_URI)
            AppTheme.Windows31 -> Pair(KEY_WALLPAPER_WIN31_PATH, KEY_WALLPAPER_WIN31_URI)
        }
    }

    /**
     * Gets the wallpaper X focus storage key for the current theme.
     */
    private fun getCurrentThemeWallpaperFocusXKey(): String {
        return when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsClassic -> KEY_WALLPAPER_CLASSIC_FOCUS_X
            AppTheme.WindowsXP -> KEY_WALLPAPER_XP_FOCUS_X
            AppTheme.WindowsVista -> KEY_WALLPAPER_VISTA_FOCUS_X
            AppTheme.Windows7 -> KEY_WALLPAPER_WIN7_FOCUS_X
            AppTheme.Windows31 -> KEY_WALLPAPER_WIN31_FOCUS_X
        }
    }

    /**
     * Gets the default wallpaper path for the current theme.
     */
    private fun getDefaultWallpaperForCurrentTheme(): String {
        return when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsClassic -> "wallpapers/Windows ME (m).jpg"
            AppTheme.WindowsXP -> "wallpapers/Bliss (m).jpg"
            AppTheme.WindowsVista -> "wallpapers/Windows Vista (m).jpg" // Can be changed to Vista default later
            AppTheme.Windows7 -> "wallpapers/Windows 7 (m).jpg"
            // Windows 3.1 came up on a plain grey desktop, with no wallpaper set
            AppTheme.Windows31 -> "wallpapers/Windows 3.1.png"
        }
    }

    /**
     * Gets the custom icon storage key for the current theme.
     */
    private fun getCustomIconKeyForCurrentTheme(): String {
        return when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsClassic -> "custom_icons_98"
            AppTheme.WindowsXP -> "custom_icons"
            AppTheme.WindowsVista -> "custom_icons_vista"
            AppTheme.Windows7 -> "custom_icons_7"
            AppTheme.Windows31 -> "custom_icons_31"
        }
    }

    /**
     * Gets the button background drawable resource for the current theme.
     */
    private fun getButtonBackgroundForCurrentTheme(): Int {
        return when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsClassic -> R.drawable.win98_start_menu_border
            AppTheme.Windows31 -> R.drawable.win31_button
            AppTheme.WindowsXP -> R.drawable.button_xp_background
            AppTheme.WindowsVista -> R.drawable.button_xp_background // Can be changed to Vista button later
            AppTheme.Windows7 -> R.drawable.button_win7
        }
    }

    /**
     * Gets the display properties icon for the current theme.
     */
    private fun getDisplayPropertiesIconForCurrentTheme(): Int {
        return when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsClassic -> R.drawable.display_98
            // Control Panel's Desktop
            AppTheme.Windows31 -> R.drawable.win31_desktop
            AppTheme.WindowsXP -> R.drawable.display_xp
            AppTheme.WindowsVista, AppTheme.Windows7 -> R.drawable.display_xp // Can be changed to Vista icon later
        }
    }

    /**
     * Gets the volume icon based on theme and mute state.
     */
    private fun getVolumeIconForCurrentTheme(isMuted: Boolean): Int {
        return when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsClassic, AppTheme.Windows31 -> if (isMuted) R.drawable.mute_98 else R.drawable.sound_98
            AppTheme.WindowsXP -> if (isMuted) R.drawable.mute else R.drawable.sound
            AppTheme.WindowsVista -> if (isMuted) R.drawable.mute_vista else R.drawable.sound_vista
            AppTheme.Windows7 -> if (isMuted) R.drawable.mute_win7 else R.drawable.sound_win7
        }
    }

    /**
     * Returns true if Programs menu should be shown (Classic theme only).
     */
    private fun shouldShowProgramsMenu(): Boolean {
        return themeManager.getSelectedTheme() is AppTheme.WindowsClassic
    }

    /**
     * Returns true if flavour spinner should be visible (Classic theme only).
     */
    private fun shouldShowFlavourSpinner(theme: AppTheme? = null): Boolean {
        var checkTheme = theme
        if(checkTheme == null){
            checkTheme = themeManager.getSelectedTheme()
        }
        return checkTheme is AppTheme.WindowsClassic
    }

    // =========================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        // Set theme before calling super.onCreate()
        // Phase 2: Use ThemeManager for theme initialization
        val theme = themeManager.getSelectedTheme()
        setTheme(themeManager.getThemeStyleRes(theme))

        super.onCreate(savedInstanceState)
        instance = this

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        keepStartMenuOnScreen()

        // Get SharedPreferences for onCreate initialization
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        // Settings that Android restored onto this install by itself (cloud restore, or a
        // transfer from the old phone) arrive before the apps they mention. Note which apps
        // are still missing before anything reads the arrangement and tidies them away.
        AppRestore.detectSystemRestore(this)

        // Keep what a restore would need on disk, where Android's own backup also sees it:
        // custom wallpapers off the picker's URIs, and the icons of the apps in use
        Thread {
            try {
                AppRestore.localizeWallpapers(applicationContext)
                AppRestore.refreshIconCache(applicationContext)
            } catch (e: Exception) {
                Log.w("MainActivity", "Could not prepare restore data", e)
            }
        }.start()

        // Initialize screensaver manager
        screensaverManager = ScreensaverManager(this, binding.root) {
            savedScreensaverId() to prefs.safeGetInt(KEY_SCREENSAVER_TIMEOUT, DEFAULT_SCREENSAVER_TIMEOUT)
                .coerceIn(SCREENSAVER_TIMEOUT_RANGE)
        }

        // Load screensaver selection from SharedPreferences (default to 3D Pipes for backward compatibility)
        screensaverManager.setCustomVideoUri(savedScreensaverVideoUri())
        screensaverManager.setSelectedScreensaver(savedScreensaverId())

        // Load screensaver timeout from SharedPreferences (default to 30 seconds)
        val screensaverTimeout = prefs.safeGetInt(KEY_SCREENSAVER_TIMEOUT, DEFAULT_SCREENSAVER_TIMEOUT)
            .coerceIn(SCREENSAVER_TIMEOUT_RANGE)
        screensaverManager.setInactivityTimeout(screensaverTimeout)

        // Initialize Google Drive helper
        googleDriveHelper = GoogleDriveHelper(this)

        // Check if already signed in to Google Drive
        val lastAccount = GoogleSignIn.getLastSignedInAccount(this)
        if (lastAccount != null) {
            googleDriveHelper.handleSignInResult(lastAccount)
        }

        // Start auto-sync if enabled (should run regardless of any window being open)
        val autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC_GOOGLE_DRIVE, false)
        if (autoSyncEnabled) {
            startAutoSync()
        }

        // Initialize floating window manager with container
        val floatingWindowsContainer = findViewById<android.widget.FrameLayout>(R.id.floating_windows_container)
        floatingWindowManager = FloatingWindowManager(this, floatingWindowsContainer)

        // Setup foldable device detection
        setupFoldableDeviceDetection()

        // Enable edge-to-edge display after content view is set
        enableEdgeToEdge()

        // Initialize sound system
        initializeSoundPool()

        // Setup charging detection
        setupChargingDetection()

        // Rebuild the app list when the private space is locked or unlocked
        setupPrivateSpaceReceiver()

        // Initialize system apps
        initializeSystemApps()

        // Set up desktop container (separate container for icons with margin)
        desktopContainer = findViewById(R.id.desktop_icons_container)
        setupDesktopPages()

        // Set up cursor effect
        setupCursorEffect()

        // Set up start menu first
        setupStartMenu()

        // Set up keyboard detection for start menu adjustment
        setupKeyboardDetection()
        setupTypingDetection()

        // Set up taskbar interactions
        setupTaskbar()

        // Set up Clippy (after handler is initialized)
        setupDesktopAgent()
        
        // Set up Quick Glance widget
        setupQuickGlanceWidget()

        // Put back the Android app widgets the user placed on the desktop
        setupDesktopWidgets()
        
        // Start notification monitoring (after handler is initialized)
        startNotificationMonitoring()
        
        // Set up desktop interactions
        setupDesktopInteractions()
        
        // Set up modern back press handling
        setupBackPressHandling()

        // Before any of the sweeps below touch the user's arrangement: if this phone was
        // running the Windows Phone theme, put a copy of that setup aside for the launcher
        // it moved to. purgeRetiredSystemApps and pruneUnusedImportedIcons both edit or
        // delete exactly the things it is made of.
        wasWindowsPhoneUser = WP8Migration.captureIfNeeded(this)

        // Migrate custom mappings from old preferences file if needed
        migrateCustomMappingsIfNeeded()

        // Take programs that have since left the shell out of the user's arrangement,
        // before anything reads that arrangement back in
        purgeRetiredSystemApps()

        // Load custom icon mappings first so they're available when loading desktop icons
        loadCustomIconMappings()

        // Load saved desktop icons (now with custom mappings available)
        loadDesktopIcons()

        // Load custom name mappings
        loadCustomNameMappings()
        
        // Load saved wallpaper
        loadSavedWallpaper()

        // Initialize theme after wallpaper and UI setup
        initializeTheme()

        // Check if this is a theme change from SharedPreferences (survives process death)
        val isThemeChangingFromPrefs = prefs.getBoolean("theme_changing", false)

        // Only play startup sound if this is a fresh app launch or a theme change
        if (isThemeChangingFromPrefs) {
            Handler(Looper.getMainLooper()).postDelayed({
                playStartupSound()
                // Clear the theme changing flag from SharedPreferences
                prefs.edit { putBoolean("theme_changing", false) }
            }, 1000)
        }

        // Set up gesture bar toggle after theme initialization
        setupGestureBarToggle()

        // Inset the whole launcher up to the system navigation bar (e.g. 3-button navigation),
        // so the desktop fills up to the nav bar instead of drawing under it.
        setupNavigationBarInsets()

        // Request notification permission on first launch (Android 13+)
        requestStartupPermissionsIfNeeded()
        
        // Set up app install/uninstall listener
        AppInstallReceiver.setListener(this)
        
        // Handle pending app installation/removal from broadcast receiver
        handlePendingPackageAction()

        // Handle a URL shared into the launcher on cold start
        // A shared file goes into the Briefcase; shared text is a web shortcut.
        if (!handleSharedFileIntent(intent)) handleSharedUrlIntent(intent)
        // A Winamp skin opened from a file manager or a browser's downloads
        handleWinampSkinIntent(intent)


        // Tell the person when something turns up from the computer while they are looking
        // at something else. The folder itself says so when it is open.
        briefcase.onFilesArrived = { names -> announceBriefcaseArrivals(names) }

        // Initialize app detection
        initializeAppDetection()

        // Start update checker (checks immediately and then every hour)
        startUpdateChecker()

        refreshDesktopIcons()

        // Show welcome screen if this is the first launch for this version
        Handler(Looper.getMainLooper()).postDelayed({
            showWelcomeScreenIfNeeded()
            refreshDesktopIcons()

            // Set up Christmas lights if enabled (after taskbar is set up so tray icon can be added)
            val christmasLightsEnabled = prefs.getBoolean(KEY_CHRISTMAS_LIGHTS_VISIBLE, false)
            if (christmasLightsEnabled) {
                initializeChristmasLights()
            }

            if (prefs.getBoolean(KEY_MM2_CARS_VISIBLE, false)) {
                initializeTaskbarCars()
            }

        }, 1000) // Delay to ensure UI is fully loaded
    }
    
    private fun setupTaskbar() {
        dateDay = findViewById(R.id.date_day)
        dateOrdinal = findViewById(R.id.date_ordinal)
        clockTime = findViewById(R.id.clock_time)
        updateIcon = findViewById(R.id.update_icon)
        Log.d("MainActivity", "setupTaskbar: updateIcon initialized, current visibility: ${updateIcon.visibility}")
        handler = Handler(Looper.getMainLooper())

        // Set up clock updates
        setupClockUpdates()

        // Set up update icon click listener
        updateIcon.setOnClickListener {
            updateDownloadLink?.let { link ->
                try {
//                    val intent = Intent(Intent.ACTION_VIEW)
//                    intent.data = link.toUri()
//                    startActivity(intent)
                    showInternetExplorerDialog(link)
//                    playClickSound()
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error opening update link", e)
                }
            }
        }

        // Set up start button click
        val startButton = findViewById<ImageView>(R.id.start_button)
        startButton.setOnClickListener {
            Log.d("MainActivity", "Start button clicked!")
            playClickSound()
            toggleStartMenu()
        }
        
        // Add long press listener to start button
        startButton.setOnLongClickListener { view ->
            // Calculate position for context menu
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            val x = (location[0] + view.width / 2).toFloat()
            val y = (location[1] + view.height / 2).toFloat()
            
            showStartMenuContextMenu(x, y)
            true
        }
        
        // Set up taskbar empty space click (between start button and system tray)
        // Note: Using post to ensure the view is laid out before accessing it
        handler.post {
            try {
                val taskbarContainer = findViewById<View>(R.id.taskbar_container)
                val taskbarEmptySpace = taskbarContainer.findViewById<View>(R.id.taskbar_empty_space)
                taskbarEmptySpace?.setOnClickListener {
                    Log.d("MainActivity", "Taskbar empty space clicked!")
                    if (isTapTaskbarToSearchEnabled()) launchWebSearch()
                }
            } catch (e: Exception) {
                Log.w("MainActivity", "Failed to set up taskbar empty space click handler: ${e.message}")
            }
        }
        
        // Set up click listeners
        // Date container opens calendar (covers both day number and ordinal)
        val dateContainer = findViewById<LinearLayout>(R.id.date_container)
        dateContainer.setOnClickListener { openCalendarApp() }
        
        // Time display opens the default clock app (the Date/Time window is still in the Start menu)
        clockTime.setOnClickListener { openDefaultClockApp() }
        // On 3.1 the clock is a minimized icon, so tapping its picture should open the clock too
        findViewById<View>(R.id.win31_clock_icon)?.setOnClickListener { openDefaultClockApp() }
        
        // Shutdown button will be set up after theme layout is loaded in setupStartMenu()

        // Set up volume icon click
        val volumeIconWrapper = findViewById<LinearLayout>(R.id.volume_icon_wrapper)
        volumeIconWrapper?.setOnClickListener {
            toggleSoundMute()
        }
        
        // Initialize volume icon state
        updateVolumeIcon()

        // Set up weather temperature display
        setupWeatherUpdates()

        // Initialize AQI display from cached data
        initializeAqiDisplay()

        // Note: setupSystemTrayToggle() is called after theme layouts are loaded
    }

    private fun setupSystemTrayToggle() {
        val systemTrayToggle = findViewById<ImageView>(R.id.system_tray_toggle)
        val systemTrayToggleArea = findViewById<LinearLayout>(R.id.system_tray_toggle_area)

        if (systemTrayToggle == null) {
            Log.e("MainActivity", "System tray toggle button not found!")
            return
        }

        // Bring to front to ensure it's not behind other views
        systemTrayToggle.bringToFront()

        // Check parent hierarchy
        Log.d("MainActivity", "System tray toggle parent: ${systemTrayToggle.parent}")
        Log.d("MainActivity", "System tray toggle parent class: ${systemTrayToggle.parent?.javaClass?.simpleName}")

        // Load saved state and apply it
        val isSystemTrayVisible = isSystemTrayVisible()
        systemTrayToggleArea?.visibility = if (isSystemTrayVisible) View.VISIBLE else View.GONE
        updateSystemTrayToggleIcon(systemTrayToggle, isSystemTrayVisible)

        // Use simple click listener only
        systemTrayToggle.setOnClickListener {
            Log.d("MainActivity", "✅ System tray toggle CLICKED!")
            performSystemTrayToggle(systemTrayToggle, systemTrayToggleArea)
        }

        // Add backup approach using different listener
        systemTrayToggle.setOnLongClickListener {
            Log.d("MainActivity", "System tray toggle LONG CLICKED - treating as click")
            performSystemTrayToggle(systemTrayToggle, systemTrayToggleArea)
            true
        }

        // Post a runnable to ensure layout is ready
        systemTrayToggle.post {
            Log.d("MainActivity", "System tray toggle layout - X: ${systemTrayToggle.x}, Y: ${systemTrayToggle.y}, Width: ${systemTrayToggle.width}, Height: ${systemTrayToggle.height}")
            Log.d("MainActivity", "System tray toggle visibility: ${systemTrayToggle.visibility}")
        }

        Log.d("MainActivity", "System tray toggle initialized. Visibility: ${if (isSystemTrayVisible) "VISIBLE" else "GONE"}")
    }

    private fun performSystemTrayToggle(systemTrayToggle: ImageView, systemTrayToggleArea: LinearLayout?) {
        Log.d("MainActivity", "Performing system tray toggle")

        val currentlyVisible = systemTrayToggleArea?.visibility == View.VISIBLE
        val newVisibility = !currentlyVisible

        // Toggle visibility
        systemTrayToggleArea?.visibility = if (newVisibility) View.VISIBLE else View.GONE

        // Update icon
        updateSystemTrayToggleIcon(systemTrayToggle, newVisibility)

        // Save state
        saveSystemTrayVisibility(newVisibility)

        Log.d("MainActivity", "System tray visibility toggled to: ${if (newVisibility) "VISIBLE" else "GONE"}")
    }

    private fun updateSystemTrayToggleIcon(toggleButton: ImageView?, isVisible: Boolean) {
        // Update icon based on visibility state and theme
        val currentTheme = themeManager.getSelectedTheme()
        val iconRes = when {
            // Windows 7's chevron opens a flyout rather than collapsing inline, so it doesn't flip
            currentTheme is AppTheme.Windows7 -> R.drawable.tray_chevron_win7
            currentTheme is AppTheme.WindowsVista && isVisible -> R.drawable.system_tray_collapse_vista
            currentTheme is AppTheme.WindowsVista && !isVisible -> R.drawable.system_tray_expand_vista
            currentTheme is AppTheme.WindowsClassic && isVisible -> R.drawable.system_tray_collapse_98
            currentTheme is AppTheme.WindowsClassic && !isVisible -> R.drawable.system_tray_expand_98
            isVisible -> R.drawable.system_tray_collapse_xp
            else -> R.drawable.system_tray_expand_xp
        }
        toggleButton?.setImageResource(iconRes)

        // 98's tray leads with 4dp for its icons; with only the clock left, match the clock's own right padding
        if (currentTheme is AppTheme.WindowsClassic) {
            val tray = findViewById<LinearLayout>(R.id.system_tray)
            val clock = findViewById<TextView>(R.id.clock_time)
            if (tray != null && clock != null) {
                val start = if (isVisible) (4 * resources.displayMetrics.density).toInt() else clock.paddingRight
                tray.setPaddingRelative(start, tray.paddingTop, tray.paddingEnd, tray.paddingBottom)
            }
        }
    }

    private fun isSystemTrayVisible(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_SYSTEM_TRAY_VISIBLE, true) // Default to visible
    }

    private fun saveSystemTrayVisibility(isVisible: Boolean) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit {
            putBoolean(KEY_SYSTEM_TRAY_VISIBLE, isVisible)
        }
        Log.d("MainActivity", "System tray visibility saved: $isVisible")
    }

    private fun setupClockUpdates() {
        clockRunnable = object : Runnable {
            override fun run() {
                val currentDate = Date()
                val calendar = Calendar.getInstance()
                calendar.time = currentDate

                val day = calendar.get(Calendar.DAY_OF_MONTH)

                // Get clock format preference (default to 24-hour)
                val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                val is24Hour = prefs.getBoolean(KEY_CLOCK_24_HOUR, true)
                val timeFormatPattern = if (is24Hour) "HH:mm" else "hh:mm a"
                val timeFormat = SimpleDateFormat(timeFormatPattern, Locale.getDefault())
                val time = timeFormat.format(currentDate)

                val monthName = SimpleDateFormat("MMM", Locale.getDefault()).format(currentDate)
                val ordinalSuffix = getOrdinalSuffix(day)

                // Build "Feb 1st" with superscript ordinal
                val dayStr = day.toString()
                val fullText = "$monthName $dayStr$ordinalSuffix"
                val dateSpan = SpannableStringBuilder(fullText)
                val ordinalStart = monthName.length + 1 + dayStr.length
                val ordinalEnd = ordinalStart + ordinalSuffix.length
                dateSpan.setSpan(SuperscriptSpan(), ordinalStart, ordinalEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                dateSpan.setSpan(RelativeSizeSpan(0.7f), ordinalStart, ordinalEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

                // Update separate date and time displays. Windows 7's two-line tray clock
                // shows a plain short date under the time instead of "Feb 1st".
                dateDay.text = if (themeManager.isWin7Theme()) {
                    java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT, Locale.getDefault()).format(currentDate)
                } else {
                    dateSpan
                }
                dateOrdinal.text = ""
                clockTime.text = time

                // Also refresh QuickGlanceWidget default panel to keep date and weather current
                if (::quickGlanceWidget.isInitialized) {
                    quickGlanceWidget.refreshDefaultPanel()
                }

                handler.postDelayed(this, 1000) // Update every second
            }
        }
        handler.post(clockRunnable)
    }

    private fun getOrdinalSuffix(day: Int): String {
        return when {
            day in 11..13 -> "th" // Special case for 11th, 12th, 13th
            day % 10 == 1 -> "st"
            day % 10 == 2 -> "nd"
            day % 10 == 3 -> "rd"
            else -> "th"
        }
    }

    private fun initializeSoundPool() {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
            
        soundPool = SoundPool.Builder()
            .setMaxStreams(5) // Maximum concurrent sounds
            .setAudioAttributes(audioAttributes)
            .build()
        
        // Add load completion listener to prevent blocking UI
        soundPool.setOnLoadCompleteListener { _, _, status ->
            if (status != 0) {
                Log.w("MainActivity", "Sound failed to load with status: $status")
            }
        }
        
        // Create attributed context for audio loading
        val audioContext =
            attributionContext("system")

        // Preload all sounds
        soundIds[R.raw.startup] = soundPool.load(audioContext, R.raw.startup, 1)
        soundIds[R.raw.startup_98] = soundPool.load(audioContext, R.raw.startup_98, 1)
        soundIds[R.raw.startup_95] = soundPool.load(audioContext, R.raw.startup_95, 1)
        soundIds[R.raw.startup_2000] = soundPool.load(audioContext, R.raw.startup_2000, 1)
        soundIds[R.raw.startup_vista] = soundPool.load(audioContext, R.raw.startup_vista, 1)
        soundIds[R.raw.startup_win7] = soundPool.load(audioContext, R.raw.startup_win7, 1)
        soundIds[R.raw.shutdown] = soundPool.load(audioContext, R.raw.shutdown, 1)
        soundIds[R.raw.shutdown_98] = soundPool.load(audioContext, R.raw.shutdown_98, 1)
        soundIds[R.raw.shutdown_2000] = soundPool.load(audioContext, R.raw.shutdown_2000, 1)
        soundIds[R.raw.shutdown_vista] = soundPool.load(audioContext, R.raw.shutdown_vista, 1)
        soundIds[R.raw.shutdown_win7] = soundPool.load(audioContext, R.raw.shutdown_win7, 1)
        soundIds[R.raw.click] = soundPool.load(audioContext, R.raw.click, 1)
        soundIds[R.raw.click_vista] = soundPool.load(audioContext, R.raw.click_vista, 1)
        soundIds[R.raw.recycle] = soundPool.load(audioContext, R.raw.recycle, 1)
        soundIds[R.raw.ding] = soundPool.load(audioContext, R.raw.ding, 1)
        soundIds[R.raw.ding_vista] = soundPool.load(audioContext, R.raw.ding_vista, 1)
        soundIds[R.raw.ding_win7] = soundPool.load(audioContext, R.raw.ding_win7, 1)
        soundIds[R.raw.chimes_31] = soundPool.load(audioContext, R.raw.chimes_31, 1)
        soundIds[R.raw.ding_31] = soundPool.load(audioContext, R.raw.ding_31, 1)
        soundIds[R.raw.bubble] = soundPool.load(audioContext, R.raw.bubble, 1)
        soundIds[R.raw.bubble_win7] = soundPool.load(audioContext, R.raw.bubble_win7, 1)
        soundIds[R.raw.recycle_win7] = soundPool.load(audioContext, R.raw.recycle_win7, 1)
        soundIds[R.raw.charge_on] = soundPool.load(audioContext, R.raw.charge_on, 1)
        soundIds[R.raw.charge_on_vista] = soundPool.load(audioContext, R.raw.charge_on_vista, 1)
        soundIds[R.raw.charge_on_win7] = soundPool.load(audioContext, R.raw.charge_on_win7, 1)
        soundIds[R.raw.charge_off] = soundPool.load(audioContext, R.raw.charge_off, 1)
        soundIds[R.raw.charge_off_vista] = soundPool.load(audioContext, R.raw.charge_off_vista, 1)
        soundIds[R.raw.charge_off_win7] = soundPool.load(audioContext, R.raw.charge_off_win7, 1)
        soundIds[R.raw.num_1] = soundPool.load(audioContext, R.raw.num_1, 1)
        soundIds[R.raw.num_2] = soundPool.load(audioContext, R.raw.num_2, 1)
        soundIds[R.raw.num_3] = soundPool.load(audioContext, R.raw.num_3, 1)
        soundIds[R.raw.num_4] = soundPool.load(audioContext, R.raw.num_4, 1)
        soundIds[R.raw.num_5] = soundPool.load(audioContext, R.raw.num_5, 1)
        soundIds[R.raw.num_6] = soundPool.load(audioContext, R.raw.num_6, 1)
        soundIds[R.raw.num_7] = soundPool.load(audioContext, R.raw.num_7, 1)
        soundIds[R.raw.num_8] = soundPool.load(audioContext, R.raw.num_8, 1)
        soundIds[R.raw.num_9] = soundPool.load(audioContext, R.raw.num_9, 1)
        soundIds[R.raw.num_other] = soundPool.load(audioContext, R.raw.num_other, 1)
        soundIds[R.raw.youve_got_mail] = soundPool.load(audioContext, R.raw.youve_got_mail, 1)
        soundIds[R.raw.error_xp] = soundPool.load(audioContext, R.raw.error_xp, 1)
        soundIds[R.raw.warning_xp] = soundPool.load(audioContext, R.raw.warning_xp, 1)
        soundIds[R.raw.information_xp] = soundPool.load(audioContext, R.raw.information_xp, 1)
        soundIds[R.raw.error_win7] = soundPool.load(audioContext, R.raw.error_win7, 1)
        soundIds[R.raw.warning_win7] = soundPool.load(audioContext, R.raw.warning_win7, 1)
        soundIds[R.raw.information_win7] = soundPool.load(audioContext, R.raw.information_win7, 1)
        soundIds[R.raw.hearts_glass] = soundPool.load(audioContext, R.raw.hearts_glass, 1)
        soundIds[R.raw.hearts_timpani] = soundPool.load(audioContext, R.raw.hearts_timpani, 1)

        // Preload egg sounds
        for (resourceId in eggSounds) {
            soundIds[resourceId] = soundPool.load(audioContext, resourceId, 1)
        }
        
        Log.d("MainActivity", "SoundPool initialized with ${soundIds.size} sounds")
    }
    
    private fun playSound(soundResourceId: Int, bypassMute: Boolean = false) {
        // Check mute state unless bypassing (for unmute confirmation)
        if (!bypassMute && isSoundMuted()) {
            Log.d("MainActivity", "Sound resource $soundResourceId not played - sound is muted")
            return
        }

        try {
            val soundId = soundIds[soundResourceId]
            if (soundId != null) {
                // Play sound asynchronously to avoid blocking UI
                Thread {
                    try {
                        val streamId = soundPool.play(soundId, 1f, 1f, 1, 0, 1.0f)
                        if (streamId == 0) {
                            Log.e("MainActivity", "Failed to play sound resource $soundResourceId (may not be loaded yet)")
                        }
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Error in sound playback thread for resource $soundResourceId", e)
                    }
                }.start()
            } else {
                Log.w("MainActivity", "Sound resource $soundResourceId not found in preloaded sounds playing")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error playing sound resource $soundResourceId", e)
        }
    }
    
    private fun playLongSound(resourceId: Int) {
        if (isSoundMuted()) return
        
        try {
            // Create MediaPlayer with attributed context for longer sounds
            val audioContext =
                attributionContext("system")

            Thread {
                try {
                    val mediaPlayer = MediaPlayer.create(audioContext, resourceId)
                    mediaPlayer?.apply {
                        setOnCompletionListener { mp ->
                            mp.release()
                            Log.d("MainActivity", "Long sound completed and MediaPlayer released")
                        }
                        setOnErrorListener { mp, what, extra ->
                            Log.e("MainActivity", "MediaPlayer error: what=$what, extra=$extra")
                            mp.release()
                            true
                        }
                        start()
                        Log.d("MainActivity", "Started playing long sound resource $resourceId")
                    } ?: Log.w("MainActivity", "Failed to create MediaPlayer for resource $resourceId")
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error playing long sound $resourceId", e)
                }
            }.start()
        } catch (e: Exception) {
            Log.e("MainActivity", "Error setting up long sound playback for resource $resourceId", e)
        }
    }

    private fun setupChargingDetection() {
        chargingReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {

                val currentTheme = themeManager.getSelectedTheme()
                when (intent?.action) {
                    Intent.ACTION_POWER_CONNECTED -> playSound(when (currentTheme) {
                        AppTheme.WindowsVista -> R.raw.charge_on_vista
                        AppTheme.Windows7 -> R.raw.charge_on_win7
                        AppTheme.WindowsXP, AppTheme.WindowsClassic, AppTheme.Windows31 -> R.raw.charge_on
                    })
                    Intent.ACTION_POWER_DISCONNECTED -> playSound(when (currentTheme) {
                        AppTheme.WindowsVista -> R.raw.charge_off_vista
                        AppTheme.Windows7 -> R.raw.charge_off_win7
                        AppTheme.WindowsXP, AppTheme.WindowsClassic, AppTheme.Windows31 -> R.raw.charge_off
                    })
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(chargingReceiver, filter)
        Log.d("MainActivity", "Charging detection setup complete")
    }

    /**
     * The private space's lock state changes outside this activity - the credential prompt,
     * the system's auto-lock, the quick settings tile - so listen for it rather than assume.
     * AVAILABLE comes as soon as quiet mode is off, ACCESSIBLE once the profile has actually
     * unlocked and can list its apps; both rebuild the list.
     */
    private fun setupPrivateSpaceReceiver() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return

        privateSpaceReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                Log.d("MainActivity", "Private space changed: ${intent?.action}")
                cachedAppList = null
                isAppListLoading = false
                if (isStartMenuVisible) loadInstalledApps()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_PROFILE_ACCESSIBLE)
            addAction(Intent.ACTION_PROFILE_INACCESSIBLE)
        }
        registerReceiver(privateSpaceReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    }

    private fun initializeSystemApps() {
        // Register Internet Explorer
        systemAppActions["system.internet_explorer"] = { appInfo ->
            showInternetExplorerDialog(appInfo = appInfo)
        }

        // Register Notepad
        systemAppActions["system.notepad"] = { appInfo ->
            showNotepadDialog()
        }

        // Register the MS-DOS Prompt, which is the Command Prompt from XP on
        systemAppActions["system.command_prompt"] = { _ ->
            showCommandPromptDialog()
        }

        // Register Paint
        systemAppActions["system.paint"] = { appInfo ->
            showPaintDialog()
        }

        // Register Winamp
        systemAppActions["system.winamp"] = { appInfo ->
            showWinampDialog(appInfo = appInfo)
        }

        // Register Windows Media Player
        systemAppActions["system.wmp"] = { appInfo ->
            showWmpDialog(appInfo = appInfo)
        }

        // Register Minesweeper
        systemAppActions["system.minesweeper"] = { appInfo ->
            showMinesweeperDialog(appInfo = appInfo)
        }

        // Register Solitare
        systemAppActions["system.solitare"] = { appInfo ->
            showSolitareDialog(appInfo = appInfo)
        }

        // Register FreeCell
        systemAppActions["system.freecell"] = { _ ->
            showFreeCellDialog()
        }

        // Register Hearts
        systemAppActions["system.hearts"] = { _ ->
            showHeartsDialog()
        }

        // Register Pinball
        systemAppActions["system.pinball"] = { appInfo ->
            showPinballDialog(appInfo = appInfo)
        }

        // Register Desktop Destroyer
        systemAppActions["system.destroyer"] = { _ ->
            showDesktopDestroyer()
        }


        // Register Clock
        systemAppActions["system.clock"] = { appInfo ->
            createAndShowClockDialog()
        }

        // Register Windows Explorer - it opens on My Computer, the same window the desktop icon opens
        systemAppActions["system.explorer"] = { _ ->
            openMyComputerWindow(myComputer?.getDesktopIcon()?.id ?: WIN7_START_MENU_COMPUTER_ID)
        }


        Log.d("MainActivity", "System apps initialized: ${systemAppActions.size} apps")
    }

    private fun getSystemAppsList(): List<AppInfo> {
        val systemApps = mutableListOf<AppInfo>()

        // Internet Explorer - scale icon to match app icon size
        val ieDrawable = AppCompatResources.getDrawable(this, themeManager.getIEIcon())
        if (ieDrawable != null) {
            systemApps.add(AppInfo(
                name = "Internet Explorer",
                exeName = "iexplore.exe",
                packageName = "system.internet_explorer",
                icon = createSquareDrawable(ieDrawable),
                minWindowWidthDp = 360
            ))
        }

        // Notepad - scale icon to match app icon size
        val notepadDrawable = AppCompatResources.getDrawable(this,themeManager.getNotepadIcon())
        if (notepadDrawable != null) {
            systemApps.add(AppInfo(
                name = "Notepad",
                exeName = "notepad.exe",
                packageName = "system.notepad",
                icon = createSquareDrawable(notepadDrawable)
            ))
        }

        // MS-DOS Prompt / Command Prompt - named and drawn for the shell in force
        AppCompatResources.getDrawable(this, themeManager.getCommandPromptIcon())?.let {
            systemApps.add(AppInfo(
                name = commandPromptEra().windowTitle,
                exeName = "cmd.exe",
                packageName = "system.command_prompt",
                icon = createSquareDrawable(it)
            ))
        }

        // Paint - scale icon to match app icon size
        val paintDrawable = AppCompatResources.getDrawable(this, themeManager.getPaintIcon())
        if (paintDrawable != null) {
            systemApps.add(AppInfo(
                name = "Paint",
                exeName = "mspaint.exe",
                packageName = "system.paint",
                icon = createSquareDrawable(paintDrawable),
                minWindowWidthDp = 300
            ))
        }

        // Winamp - scale icon to match app icon size
        val winampDrawable = AppCompatResources.getDrawable(this,themeManager.getWinampIcon())
        if (winampDrawable != null) {
            systemApps.add(AppInfo(
                name = "Winamp",
                exeName = "winamp.exe",
                packageName = "system.winamp",
                icon = createSquareDrawable(winampDrawable)
            ))
        }

        // Windows Media Player - scale icon to match app icon size
        val wmpDrawable = AppCompatResources.getDrawable(this,themeManager.getWmpIcon())
        if (wmpDrawable != null) {
            systemApps.add(AppInfo(
                name = "Windows Media Player",
                exeName = "wmplayer.exe",
                packageName = "system.wmp",
                icon = createSquareDrawable(wmpDrawable)
            ))
        }

        // Minesweeper - scale icon to match app icon size
        val minesweeperDrawable = AppCompatResources.getDrawable(this,themeManager.getMinesweeperIcon())
        if (minesweeperDrawable != null) {
            systemApps.add(AppInfo(
                name = "Minesweeper",
                exeName = "minesweeper.exe",
                packageName = "system.minesweeper",
                icon = createSquareDrawable(minesweeperDrawable)
            ))
        }

        // Solitare - scale icon to match app icon size
        val solitareDrawable = AppCompatResources.getDrawable(this,themeManager.getSolitareIcon())
        if (solitareDrawable != null) {
            systemApps.add(AppInfo(
                name = "Solitaire",
                exeName = "solitare.exe",
                packageName = "system.solitare",
                icon = createSquareDrawable(solitareDrawable)
            ))
        }

        // FreeCell and Hearts - winos's icons, the 98 ones
        AppCompatResources.getDrawable(this, R.drawable.freecell_icon)?.let {
            systemApps.add(AppInfo(
                name = "FreeCell",
                exeName = "freecell.exe",
                packageName = "system.freecell",
                icon = createSquareDrawable(it)
            ))
        }
        AppCompatResources.getDrawable(this, R.drawable.hearts_icon)?.let {
            systemApps.add(AppInfo(
                name = "Hearts",
                exeName = "mshearts.exe",
                packageName = "system.hearts",
                icon = createSquareDrawable(it)
            ))
        }

        // Pinball - scale icon to match app icon size
        val pinballDrawable = AppCompatResources.getDrawable(this, R.drawable.pinball)
        if (pinballDrawable != null) {
            systemApps.add(AppInfo(
                name = "Pinball",
                exeName = "pinball.exe",
                packageName = "system.pinball",
                icon = createSquareDrawable(pinballDrawable)
            ))
        }

        // Desktop Destroyer - the original program's own icon
        val destroyerDrawable = AppCompatResources.getDrawable(this, R.drawable.desktop_destroyer)
        if (destroyerDrawable != null) {
            systemApps.add(AppInfo(
                name = "Desktop Destroyer",
                exeName = "stress.exe",
                packageName = "system.destroyer",
                icon = createSquareDrawable(destroyerDrawable)
            ))
        }


        // Clock - scale icon to match app icon size
        val clockDrawable = AppCompatResources.getDrawable(this,themeManager.getClockIcon())
        if (clockDrawable != null) {
            systemApps.add(AppInfo(
                name = "Clock",
                exeName = "clock.exe",
                packageName = "system.clock",
                icon = createSquareDrawable(clockDrawable)
            ))
        }

        // Windows Explorer - wears My Computer's icon, since that is where it opens
        AppCompatResources.getDrawable(this, themeManager.getMyComputerIcon())?.let {
            systemApps.add(AppInfo(
                name = "Windows Explorer",
                exeName = "explorer.exe",
                packageName = "system.explorer",
                icon = createSquareDrawable(it)
            ))
        }

        return systemApps
    }

    fun launchSystemApp(packageName: String) {
        // Find the AppInfo for this system app
        val systemApps = getSystemAppsList()
        val appInfo = systemApps.find { it.packageName == packageName }

        // Check if this app is already open and bring it to front if so
        if (floatingWindowManager.findAndFocusWindow(packageName)) {
            Log.d("MainActivity", "Brought existing window to front: $packageName")
            return
        }

        val action = systemAppActions[packageName]
        if (action != null) {
            action.invoke(appInfo)
            Log.d("MainActivity", "Launched system app: $packageName")
        } else {
            Log.w("MainActivity", "No action registered for system app: $packageName")
        }
    }

    /**
     * Get the icon drawable for a system app by package name
     */
    fun getSystemAppIconDrawable(packageName: String): android.graphics.drawable.Drawable? {
        val systemApps = getSystemAppsList()
        return systemApps.find { it.packageName == packageName }?.icon
    }

    private fun createAndShowClockDialog() {
        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.clock"  // Set identifier for tracking
        windowsDialog.setTitle("Date/Time Properties")
        windowsDialog.setTaskbarIcon(themeManager.getClockIcon())

        // Inflate the clock content
        val contentView = layoutInflater.inflate(R.layout.program_clock, null)

        // Create Clock app instance
        val clockApp = rocks.gorjan.gokixp.apps.clock.ClockApp(
            context = this,
            onSoundPlay = { playClickSound() },
            onCloseWindow = {
                windowsDialog.closeWindow()
            },
            onOpenClock = { openDefaultClockApp() },
            onOpenCalendar = { openCalendarApp() }
        )

        // Setup the app
        clockApp.setupApp(contentView)

        windowsDialog.setContentView(contentView)
        // Use fixed size from layout: 370dp x 335dp
        windowsDialog.setWindowSize(370, 355)

        // Cleanup on close
        windowsDialog.setOnCloseListener {
            clockApp.cleanup()
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }



    /**
     * Opens the calendar: the one chosen in Settings > Default Apps, or else whichever the
     * phone has, and if it has none, a nudge towards choosing one.
     */
    fun openCalendarApp() {
        if (launchDefaultApp(DefaultAppRole.CALENDAR)) return

        // The calendars known by name, so the phone's own is preferred over whatever else
        // happens to answer a calendar intent
        val knownCalendars = listOf(
            "com.google.android.calendar",     // Google Calendar
            "com.samsung.android.calendar",    // Samsung Calendar
            "com.android.calendar",            // AOSP Calendar
            "com.htc.calendar",                // HTC Calendar
            "com.lge.calendar",                // LG Calendar
            "com.miui.calendar",               // MIUI Calendar
            "com.huawei.calendar"              // Huawei Calendar
        )
        for (pkg in knownCalendars) {
            val intent = packageManager.getLaunchIntentForPackage(pkg) ?: continue
            if (startIfResolvable(intent)) return
        }

        val byCategory = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
        if (startIfResolvable(byCategory)) return
        val byContent = Intent(Intent.ACTION_VIEW, android.provider.CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time").appendPath(System.currentTimeMillis().toString()).build())
        if (startIfResolvable(byContent)) return

        showNoDefaultAppNotification(DefaultAppRole.CALENDAR)
    }

    /**
     * Opens the clock: the one chosen in Settings > Default Apps, or else whichever answers
     * the system's show-alarms action, and if nothing does, a nudge towards choosing one.
     */
    fun openDefaultClockApp() {
        if (launchDefaultApp(DefaultAppRole.CLOCK)) return
        if (startIfResolvable(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS))) return
        val deskClock = packageManager.getLaunchIntentForPackage("com.google.android.deskclock")
        if (deskClock != null && startIfResolvable(deskClock)) return
        showNoDefaultAppNotification(DefaultAppRole.CLOCK)
    }

    private fun setupStartMenu(theme: String? = null) {
        try {
            Log.d("MainActivity", "Setting up start menu...")
            val startMenuView = findViewById<RelativeLayout>(R.id.start_menu)

            // Clear existing content if reloading
            if (startMenuView.isNotEmpty()) {
                startMenuView.removeAllViews()
            }

            // Phase 2: Use ThemeManager for layout selection
            val selectedTheme = if (theme != null) {
                AppTheme.fromString(theme)
            } else {
                themeManager.getSelectedTheme()
            }
            Log.d("MainActivity", "setupStartMenu: selectedTheme = '$selectedTheme'")
            val layoutResource = themeManager.getStartMenuLayoutRes(selectedTheme)
            Log.d("MainActivity", "Loading start menu layout: $layoutResource")

            val themeContent = layoutInflater.inflate(layoutResource, startMenuView, false)
            startMenuView.addView(themeContent)

            val recyclerView = findViewById<RecyclerView>(R.id.apps_recycler_view)
            val commandsRecyclerView = findViewById<RecyclerView>(R.id.commands_recycler_view)
            val searchBoxView = findViewById<EditText>(R.id.search_box)

            Log.d("MainActivity", "startMenuView: $startMenuView")
            Log.d("MainActivity", "recyclerView: $recyclerView")
            Log.d("MainActivity", "commandsRecyclerView: $commandsRecyclerView")
            Log.d("MainActivity", "searchBoxView: $searchBoxView")

            if (startMenuView == null || recyclerView == null || commandsRecyclerView == null || searchBoxView == null) {
                Log.d("MainActivity", "Views are null, returning")
                return
            }
            
            startMenu = startMenuView
            appsRecyclerView = recyclerView
            searchBox = searchBoxView
            
            // stackFromEnd keeps the list pinned to the bottom of its box, so a short
            // filtered result still grows upward from the search box like the real Start menu.
            // It replaces the old wrap_content + alignParentBottom trick, which forced a full
            // RecyclerView layout pass inside every onMeasure.
            appsRecyclerView.layoutManager = if (selectedTheme is AppTheme.Windows31) {
                // The Program Manager's group lays its programs out as rows of icons
                GridLayoutManager(this, WIN31_GROUP_COLUMNS).apply {
                    spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                        override fun getSpanSize(position: Int): Int {
                            val adapter = appsRecyclerView.adapter as? AppsAdapter
                            return if (adapter?.isSeparator(position) == true) WIN31_GROUP_COLUMNS else 1
                        }
                    }
                }
            } else {
                AppListLayoutManager(this)
            }
            // The list box is a fixed size now, so adapter updates can never change our
            // bounds - this skips the requestLayout that walked all the way to root_container
            // (re-measuring the whole desktop) on every keystroke.
            appsRecyclerView.setHasFixedSize(true)

            // Setup commands RecyclerView
            commandsRecyclerView.layoutManager = LinearLayoutManager(this)
            setupCommandsList(commandsRecyclerView)

            // Load or restore apps
            if (theme != null) {
                // If reloading and adapter exists, restore it
                try {
                    appsRecyclerView.adapter = appsAdapter
                } catch (e: UninitializedPropertyAccessException) {
                    // If appsAdapter is not initialized, load apps normally
                    loadInstalledApps()
                }
            } else {
                // If initial setup, load installed apps
                loadInstalledApps()
            }
            
            // Setup search functionality
            setupSearchBox()
            
            // Setup profile picture click listener for easter egg sounds
            setupProfilePictureClickListener()

            // Setup shutdown button click (if it exists - only in XP theme)
            val shutdownButton = findViewById<ImageView>(R.id.shutdown_button)
            shutdownButton?.setOnClickListener {
                handleShutdown()
            }

            // Setup shutdown item click (if it exists - only in Windows 98 theme)
            val shutdownItem = findViewById<LinearLayout>(R.id.shutdown_item)
            shutdownItem?.setOnClickListener {
                handleShutdown()
            }
            val logoffItem = findViewById<LinearLayout>(R.id.logoff_item)
            logoffItem?.setOnClickListener {
                handleShutdown(isLogoff = true)
            }

            val settingsItem = findViewById<LinearLayout>(R.id.settings_item)
            settingsItem?.setOnClickListener {
                hideStartMenu()
                openPhoneSettings()
            }


            val welcomeItem = findViewById<LinearLayout>(R.id.welcome_item)
            welcomeItem?.setOnClickListener {
                hideStartMenu()
                showWelcomeToWindows()
            }

            val updateItem = findViewById<LinearLayout>(R.id.windows_update_item)
            updateItem?.setOnClickListener {
                hideStartMenu()
                checkForUpdates(true)
            }

            if (selectedTheme is AppTheme.Windows7) setupWin7StartMenuLinks()
            if (selectedTheme is AppTheme.Windows31) setupWin31ProgramManager()

            // Setup XP/Vista-specific All Programs toggle
            if (!selectedTheme.isClassic) {
                val allProgramsWrapper = findViewById<LinearLayout>(R.id.all_programs)
                val allProgramsText = findViewById<TextView>(R.id.all_programs_text)
                val appListWrapper = findViewById<LinearLayout>(R.id.app_list_wrapper)
                val commandListWrapper = findViewById<LinearLayout>(R.id.command_list_wrapper)
                val allProgramsArrow = findViewById<ImageView>(R.id.all_programs_arrow)

                // Helper function to switch views
                fun switchToApps() {
                    if (!isStartMenuShowingApps) {
                        isStartMenuShowingApps = true
                        appListWrapper.visibility = View.VISIBLE
                        scrollAppListToTop()
                        commandListWrapper?.visibility = View.GONE
                        allProgramsText?.text = if (selectedTheme is AppTheme.Windows7) "Back" else "Back to Pinned"
                        allProgramsArrow?.rotation = 180f
                    }
                }

                fun switchToCommands() {
                    if (isStartMenuShowingApps) {
                        isStartMenuShowingApps = false
                        appListWrapper.visibility = View.GONE
                        commandListWrapper?.visibility = View.VISIBLE
                        allProgramsText?.text = "All Programs"
                        allProgramsArrow?.rotation = 0f
                        searchBoxView.setText("")
                    }
                }

                allProgramsWrapper?.setOnClickListener {
                    if (isStartMenuShowingApps) {
                        switchToCommands()
                    } else {
                        switchToApps()
                    }
                }

                // Detect backspace on empty search box, and handle search/enter key
                searchBoxView.setOnKeyListener { _, keyCode, event ->
                    if (event.action == KeyEvent.ACTION_DOWN &&
                        keyCode == KeyEvent.KEYCODE_DEL &&
                        searchBoxView.text.isEmpty() &&
                        isStartMenuShowingApps) {
                        switchToCommands()
                        true
                    } else if ((keyCode == android.view.KeyEvent.KEYCODE_SEARCH || keyCode == android.view.KeyEvent.KEYCODE_ENTER) && event.action == KeyEvent.ACTION_DOWN) {
                        handleSearchBoxEnter()
                        true
                    } else {
                        false
                    }
                }

                // Switch to apps when user starts typing (not just on focus)
                searchBoxView.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        // Only switch if user is actually typing (text is not empty)
                        if (!s.isNullOrEmpty()) {
                            switchToApps()
                        }
                    }
                    override fun afterTextChanged(s: Editable?) {}
                })
            }

            Log.d("MainActivity", "Start menu setup complete")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error setting up start menu", e)
        }
    }
    
    private fun showStartMenuContextMenu(x: Float, y: Float) {
        if (!::contextMenu.isInitialized) {
            Log.e("MainActivity", "Context menu not initialized")
            return
        }
        
        val menuItems = ContextMenuItems.getStartMenuMenuItems(
            onOpenSettings = {
                openPhoneSettings()
            },
            onRefreshAppList = {
                refreshAppListManually()
            },
            onOpenWithHiddenApps = {
                showStartMenuWithHiddenApps()
            }
        )
        
        contextMenu.showMenu(menuItems, x, y)
        isContextMenuVisible = true
        Log.d("MainActivity", "Start menu context menu shown at ($x, $y)")
    }
    
    private fun openPhoneSettings() {
        createAndShowWallpaperDialog("settings")
    }

    /**
     * The Windows 7 start menu's right column is made of real views, so the links that have
     * somewhere to go on a phone go there. Documents and Pictures have no counterpart here and
     * stay as unwired as every link in Vista's baked column. Control Panel is settings_item,
     * wired with the other themes' items in setupStartMenu.
     */
    private fun setupWin7StartMenuLinks() {
        fun link(id: Int, action: () -> Unit) {
            findViewById<View>(id)?.setOnClickListener {
                playClickSound()
                hideStartMenu()
                action()
            }
        }
        link(R.id.win7_computer_item) {
            openMyComputerWindow(myComputer?.getDesktopIcon()?.id ?: WIN7_START_MENU_COMPUTER_ID)
        }
        link(R.id.win7_music_item) { launchSystemApp("system.wmp") }
        link(R.id.win7_default_programs_item) { openDefaultAppChooser(null) }
        link(R.id.win7_help_item) { showWelcomeToWindows() }
        link(R.id.win7_devices_item) {
            try {
                startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
            } catch (e: Exception) {
                Log.w("MainActivity", "No Bluetooth settings screen to open", e)
            }
        }

        // Games: the games that shipped in Windows 7's Games folder, as a menu.
        findViewById<View>(R.id.win7_games_item)?.setOnClickListener { view ->
            playClickSound()
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            showWin7Menu(
                listOf(
                    ContextMenuItem("Solitaire", action = { hideStartMenu(); launchSystemApp("system.solitare") }),
                    ContextMenuItem("Minesweeper", action = { hideStartMenu(); launchSystemApp("system.minesweeper") }),
                    ContextMenuItem("FreeCell", action = { hideStartMenu(); launchSystemApp("system.freecell") }),
                    ContextMenuItem("Hearts", action = { hideStartMenu(); launchSystemApp("system.hearts") }),
                    ContextMenuItem("Pinball", action = { hideStartMenu(); launchSystemApp("system.pinball") }),
                    ContextMenuItem("Desktop Destroyer", action = { hideStartMenu(); launchSystemApp("system.destroyer") })
                ),
                location[0] + view.width.toFloat(), location[1].toFloat()
            )
        }

        // The arrow beside Shut down opens its menu.
        findViewById<View>(R.id.win7_shutdown_options)?.setOnClickListener { view ->
            playClickSound()
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            showWin7Menu(
                listOf(
                    ContextMenuItem("Log off", action = { handleShutdown(isLogoff = true) }),
                    ContextMenuItem("Shut down", action = { handleShutdown() })
                ),
                location[0].toFloat(), location[1].toFloat()
            )
        }
    }
    
    
    /**
     * Under Windows 3.1 the start menu is the Program Manager (see start_menu_31.xml). This
     * wires what it has beyond the app list: the Control-menu box and minimize arrow on its
     * caption, the File / Options / Window / Help menu bar, and the minimized program groups,
     * each of which opens to the programs it held in 3.1 that the launcher has a counterpart for.
     */
    private fun setupWin31ProgramManager() {
        // Drawn by the common controls, which know 3.1's white menus and System font
        val ui = WinUi(this, AppTheme.Windows31)
        val tracker = WinMenuTracker(ui).also { win31MenuTracker = it }
        fun menuBelow(anchor: View, items: List<ContextMenuItem>, above: Boolean = false) {
            playClickSound()
            startMenuFolderMenu?.dismiss()
            startMenuFolderMenu = WinMenuPopup(ui).also { menu ->
                menu.onPicked = { menu.dismiss() }
                menu.show(anchor, items, above = above, onDismiss = {
                    if (startMenuFolderMenu === menu) startMenuFolderMenu = null
                })
            }
        }
        // The groups sit at the bottom of the Program Manager, so their menus open upward
        fun groupMenu(anchor: View, items: List<ContextMenuItem>) = menuBelow(anchor, items, above = true)
        fun barMenu(word: TextView, items: List<ContextMenuItem>) {
            playClickSound()
            tracker.toggle(word, items)
        }
        fun icon(res: Int) = AppCompatResources.getDrawable(this, res)
        fun program(title: String, iconRes: Int, action: () -> Unit) =
            ContextMenuItem(title, icon = icon(iconRes), action = { hideStartMenu(); action() })

        val groups = linkedMapOf(
            "Main" to listOf(
                program("File Manager", R.drawable.win31_file_manager) {
                    openMyComputerWindow(myComputer?.getDesktopIcon()?.id ?: WIN7_START_MENU_COMPUTER_ID)
                },
                program("Control Panel", R.drawable.win31_control_panel) { openPhoneSettings() },
                program("Windows Setup", R.drawable.win31_setup) { checkForUpdates(true) },
                program("About Windows", R.drawable.win31_write) { showWelcomeToWindows() },
                program("MS-DOS Prompt", R.drawable.win31_msdos) { launchSystemApp("system.command_prompt") },
            ),
            "Accessories" to listOf(
                program("Paintbrush", R.drawable.win31_paintbrush) { launchSystemApp("system.paint") },
                program("Notepad", R.drawable.win31_notepad) { launchSystemApp("system.notepad") },
                program("Clock", R.drawable.win31_clock) { launchSystemApp("system.clock") },
                program("Media Player", R.drawable.win31_media_player) { launchSystemApp("system.wmp") },
            ),
            "Games" to listOf(
                program("Solitaire", R.drawable.win31_solitaire) { launchSystemApp("system.solitare") },
                program("Minesweeper", R.drawable.win31_minesweeper) { launchSystemApp("system.minesweeper") },
                program("Hearts", R.drawable.win31_hearts) { launchSystemApp("system.hearts") },
            ),
            // Empty out of the box, as it was in 3.1
            "StartUp" to listOf(ContextMenuItem("(Empty)", isEnabled = false)),
        )
        val groupViews = mapOf(
            "Main" to R.id.win31_group_main,
            "Accessories" to R.id.win31_group_accessories,
            "Games" to R.id.win31_group_games,
            "StartUp" to R.id.win31_group_startup,
        )
        for ((name, id) in groupViews) {
            val view = findViewById<View>(id) ?: continue
            view.setOnClickListener { groupMenu(view, groups.getValue(name)) }
        }

        // The Control menu: Close puts the Program Manager away, as does a double tap on the box
        val sysMenu = findViewById<View>(R.id.win31_pm_sysmenu)
        if (sysMenu != null) {
            val controlMenu = listOf(
                ContextMenuItem("&Restore", isEnabled = false),
                ContextMenuItem("&Move", isEnabled = false),
                ContextMenuItem("&Size", isEnabled = false),
                ContextMenuItem("Mi&nimize", action = { hideStartMenu() }),
                ContextMenuItem("Ma&ximize", isEnabled = false),
                ContextMenuItem.separator(),
                ContextMenuItem("&Close", shortcut = "Alt+F4", action = { hideStartMenu() }),
                ContextMenuItem.separator(),
                ContextMenuItem("S&witch To...", shortcut = "Ctrl+Esc", isEnabled = false),
            )
            val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    menuBelow(sysMenu, controlMenu)
                    return true
                }
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    hideStartMenu()
                    return true
                }
            })
            sysMenu.setOnTouchListener { _, event -> detector.onTouchEvent(event) }
        }
        findViewById<View>(R.id.win31_pm_minimize)?.setOnClickListener {
            playClickSound()
            hideStartMenu()
        }

        findViewById<TextView>(R.id.win31_pm_menu_file)?.let { file ->
            file.setOnClickListener {
                barMenu(file, listOf(
                    ContextMenuItem("&New...", isEnabled = false),
                    ContextMenuItem("&Open", shortcut = "Enter", isEnabled = false),
                    ContextMenuItem("&Move...", shortcut = "F7", isEnabled = false),
                    ContextMenuItem("&Copy...", shortcut = "F8", isEnabled = false),
                    ContextMenuItem("&Delete", shortcut = "Del", isEnabled = false),
                    ContextMenuItem("Proper&ties...", shortcut = "Alt+Enter", isEnabled = false),
                    ContextMenuItem.separator(),
                    ContextMenuItem("&Run...", action = { focusWin31CommandLine() }),
                    ContextMenuItem.separator(),
                    ContextMenuItem("E&xit Windows...", action = { handleShutdown() }),
                ))
            }
        }
        findViewById<TextView>(R.id.win31_pm_menu_options)?.let { options ->
            options.setOnClickListener {
                barMenu(options, listOf(
                    ContextMenuItem("&Auto Arrange", hasCheckbox = true, isChecked = true, isEnabled = false),
                    ContextMenuItem("&Minimize on Use", hasCheckbox = true, isChecked = true, isEnabled = false),
                    ContextMenuItem("&Save Settings on Exit", hasCheckbox = true, isChecked = true, isEnabled = false),
                    ContextMenuItem.separator(),
                    ContextMenuItem("&Refresh", shortcut = "F5", action = { refreshAppListManually() }),
                    ContextMenuItem("Show &Hidden Programs", action = { showStartMenuWithHiddenApps() }),
                ))
            }
        }
        findViewById<TextView>(R.id.win31_pm_menu_window)?.let { window ->
            window.setOnClickListener {
                val numbered = groups.keys.mapIndexed { i, name ->
                    ContextMenuItem("&${i + 1} $name", action = {
                        findViewById<View>(groupViews.getValue(name))?.let { groupMenu(it, groups.getValue(name)) }
                    })
                }
                barMenu(window, listOf(
                    ContextMenuItem("&Cascade", shortcut = "Shift+F5", isEnabled = false),
                    ContextMenuItem("&Tile", shortcut = "Shift+F4", isEnabled = false),
                    ContextMenuItem("&Arrange Icons", isEnabled = false),
                    ContextMenuItem.separator(),
                ) + numbered + ContextMenuItem(
                    "&${numbered.size + 1} Applications", hasCheckbox = true, isChecked = true, action = {},
                ))
            }
        }
        findViewById<TextView>(R.id.win31_pm_menu_help)?.let { help ->
            help.setOnClickListener {
                barMenu(help, listOf(
                    ContextMenuItem("&Contents", isEnabled = false),
                    ContextMenuItem("&Search for Help on...", isEnabled = false),
                    ContextMenuItem("&How to Use Help", isEnabled = false),
                    ContextMenuItem.separator(),
                    ContextMenuItem("&Windows Tutorial", action = { hideStartMenu(); showWelcomeToWindows() }),
                    ContextMenuItem.separator(),
                    ContextMenuItem("&About Program Manager...", action = { hideStartMenu(); showWelcomeToWindows() }),
                ))
            }
        }
    }

    /** File > Run...: the Program Manager's command line takes the keyboard. */
    private fun focusWin31CommandLine() {
        if (!::searchBox.isInitialized) return
        searchBox.requestFocus()
        val imm = attributionContext("system").getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(searchBox, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun loadAppIcon(packageName: String): Drawable? {
        // Handle special virtual items that don't have real packages
        if (packageName == "recycle.bin") {
            // Return the recycle bin icon from resources instead of looking in package manager
            return AppCompatResources.getDrawable(this, R.drawable.recycle)
        }

        if (packageName == "my.briefcase") {
            return AppCompatResources.getDrawable(this, themeManager.getBriefcaseIcon())
        }

        if(packageName.startsWith("folder_")){
            // Return appropriate folder icon based on theme
            return AppCompatResources.getDrawable(this, themeManager.getFolderIconRes(themeManager.getSelectedTheme()))
        }

        // Handle system apps
        if (isSystemApp(packageName)) {
            return when (packageName) {
                "system.internet_explorer" ->AppCompatResources.getDrawable(this, themeManager.getIEIcon())
                "system.notepad" ->AppCompatResources.getDrawable(this, themeManager.getNotepadIcon())
                "system.paint" ->AppCompatResources.getDrawable(this, themeManager.getPaintIcon())
                "system.command_prompt" -> AppCompatResources.getDrawable(this, themeManager.getCommandPromptIcon())
                "system.clock" ->AppCompatResources.getDrawable(this, themeManager.getClockIcon())
                "system.explorer" ->AppCompatResources.getDrawable(this, themeManager.getMyComputerIcon())
                "system.solitare" ->AppCompatResources.getDrawable(this, themeManager.getSolitareIcon())
                "system.minesweeper" ->AppCompatResources.getDrawable(this, themeManager.getMinesweeperIcon())
                "system.pinball" ->AppCompatResources.getDrawable(this, R.drawable.pinball)
                "system.freecell" ->AppCompatResources.getDrawable(this, R.drawable.freecell_icon)
                "system.hearts" ->AppCompatResources.getDrawable(this, R.drawable.hearts_icon)
                "system.destroyer" ->AppCompatResources.getDrawable(this, R.drawable.desktop_destroyer)
                "system.winamp" ->AppCompatResources.getDrawable(this, themeManager.getWinampIcon())
                "system.wmp" ->AppCompatResources.getDrawable(this, themeManager.getWmpIcon())
                else -> null
            }
        }
        
        return try {
            try {
                val launcherContext =
                    attributionContext("system")
                val launcherApps = launcherContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
                val user = android.os.Process.myUserHandle()
                val activities = launcherApps.getActivityList(packageName, user)
                activities.firstOrNull()?.let { activityInfo ->
                    val icon = activityInfo.getBadgedIcon(resources.displayMetrics.densityDpi)
                    return icon
                }
            } catch (e: Exception) {
                Log.w("MainActivity", "LauncherApps failed for $packageName", e)
            }

            // Final fallback to standard method
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            val icon = appInfo.loadIcon(packageManager)
            Log.d("MainActivity", "Loaded icon for $packageName using standard PackageManager")
            return icon
            
        } catch (e: Exception) {
            Log.e("MainActivity", "Error loading icon for $packageName", e)
            null
        }
    }
    
    private fun setupCommandsList(commandsRecyclerView: RecyclerView) {
        // Load commands synchronously
        Log.d("MainActivity", "Loading commands synchronously...")
        val commandsList = loadCommandsInBackground()
        setupCommandsAdapterFromList(commandsList, commandsRecyclerView)
        Log.d("MainActivity", "Commands loaded (${commandsList.size} items)")
    }

    private fun loadCommandsInBackground(): List<CommandListItem> {
        // Get pinned apps, minus any the user hid (unless hidden apps were asked for)
        val hiddenApps = getHiddenApps()
        val pinnedApps = getPinnedApps().let { pinned ->
            if (isShowingHiddenApps) pinned else pinned.filterNot { hiddenApps.contains(it) }
        }
        val packageManager = packageManager

        // Build the commands list items
        val items = mutableListOf<CommandListItem>()

        // Add Programs command for Windows Classic theme (always first)
        if (shouldShowProgramsMenu()) {
            items.add(CommandListItem.ProgramsCommand(CommandItem(
                name = "Programs",
                iconResourceId = R.drawable.programs_98,
                action = {
                    toggleProgramsMenu()
                }
            )))
        }

        // Add pinned apps if any exist
        if (pinnedApps.isNotEmpty()) {
            // Add pinned apps (already sorted alphabetically when saved)
            pinnedApps.forEach { packageName ->
                try {
                    // Check if it's a system app
                    if (packageName.startsWith("system.")) {
                        // Get system app info
                        val systemApps = getSystemAppsList()
                        val systemApp = systemApps.find { it.packageName == packageName }
                        if (systemApp != null) {
                            items.add(CommandListItem.RecentApp(systemApp))
                            Log.d("MainActivity", "Added pinned system app: ${systemApp.name}")
                        } else {
                            Log.w("MainActivity", "System app not found: $packageName")
                        }
                    } else if (!AppRestore.isInstalled(this, packageName)) {
                        // Pinned on the phone this was restored from, not installed here
                        // (yet): keep the pin, and let a tap fetch it from the Play Store
                        if (AppRestore.isPending(this, packageName)) {
                            items.add(CommandListItem.RecentApp(AppInfo(
                                name = getCustomOrOriginalName(packageName, AppRestore.cachedLabel(this, packageName) ?: packageName),
                                packageName = packageName,
                                icon = getAppIcon(packageName) ?: AppRestore.placeholderIcon(this, packageName)
                            )))
                        }
                    } else {
                        // Regular app - get from package manager
                        val appInfo = packageManager.getApplicationInfo(packageName, 0)
                        val appName = packageManager.getApplicationLabel(appInfo).toString()
                        val appIcon = getAppIcon(packageName) ?: packageManager.getApplicationIcon(appInfo)
                        items.add(CommandListItem.RecentApp(AppInfo(
                            name = appName,
                            packageName = packageName,
                            icon = appIcon
                        )))
                    }
                } catch (e: Exception) {
                    Log.w("MainActivity", "Could not load pinned app: $packageName", e)
                }
            }
        }

        return items
    }

    private fun setupCommandsAdapterFromList(commandsList: List<CommandListItem>, commandsRecyclerView: RecyclerView) {
        commandsAdapter = CommandsAdapter(this, commandsList,
            onAppLaunched = {
                // No automatic tracking - apps must be manually pinned
                // Just launch the app without changing pin status
            },
            onItemClicked = {
                // Close start menu when any command or recent app is clicked
                hideStartMenu()
            },
            onAppLongClicked = { appInfo, x, y ->
                showStartMenuAppContextMenu(appInfo, x, y)
            },
            hiddenApps = getHiddenApps()
        )
        commandsRecyclerView.adapter = commandsAdapter

        // Apply current theme to the adapter
        commandsAdapter?.onThemeChanged(themeManager.getSelectedTheme())
    }

    private fun refreshCommandsList() {
        Log.d("MainActivity", "Commands list refresh requested")
        isCommandsListLoading = false // Reset loading flag

        val commandsRecyclerView = findViewById<RecyclerView>(R.id.commands_recycler_view)
        if (commandsRecyclerView != null) {
            setupCommandsList(commandsRecyclerView)
        }
    }
    
    private fun isRoverVisible(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_ROVER_VISIBLE, true) // Default to visible
    }
    
    /** Whether the desktop agent is drawn over the desktop widgets and Quick Glance, or under them. */
    private fun isAgentAboveWidgets(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_AGENT_ABOVE_WIDGETS, false) // Default to under, as it always was
    }

    /**
     * Widgets and Quick Glance sit at 5dp, so an agent at the same height falls under them (they
     * are added to the desktop after it). Half a dp more lifts it over them while staying below
     * its own speech bubble (6dp) and every window and menu.
     */
    private fun applyAgentLayer() {
        if (!::agentView.isInitialized) return
        val dp = if (isAgentAboveWidgets()) 5.5f else 5f
        agentView.elevation = dp * resources.displayMetrics.density
    }

    private fun isRecycleBinVisible(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_RECYCLE_BIN_VISIBLE, true) // Default to visible
    }

    private fun isMyComputerVisible(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_MY_COMPUTER_VISIBLE, true) // Default to visible
    }

    private fun isBriefcaseVisible(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_BRIEFCASE_VISIBLE, true) // Default to visible
    }

    private fun isQuickGlanceVisible(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_QUICK_GLANCE_VISIBLE, true) // Default to visible
    }

    fun isShortcutArrowVisible(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_SHORTCUT_ARROW_VISIBLE, true) // Default to visible
    }

    private fun isCursorVisible(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_CURSOR_VISIBLE, true) // Default to visible
    }

    private fun isTapToHideIconsEnabled(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_TAP_TO_HIDE_ICONS, false) // Default to off
    }

    private fun isTapTaskbarToSearchEnabled(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_TAP_TASKBAR_TO_SEARCH, true) // Default to on
    }

    private fun isOpenUrlsInIeEnabled(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_OPEN_URLS_IN_IE, false) // Default to the system default browser
    }

    fun isShowAqiEnabled(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_SHOW_AQI, false) // Default to off (opt-in)
    }

    private fun toggleCursorVisibility() {
        val isCurrentlyVisible = isCursorVisible()
        val newVisibility = !isCurrentlyVisible

        // Save new state
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_CURSOR_VISIBLE, newVisibility) }

    }

    private fun initializeChristmasLights() {
        val wrapper = findViewById<RelativeLayout>(R.id.christmas_wrapper)
        val container = findViewById<LinearLayout>(R.id.christmas_lights)
        val snowContainer = findViewById<RelativeLayout>(R.id.christmas_snow_wrapper)

        // Show the wrapper (contains both lights and snow)
        wrapper.visibility = View.VISIBLE

        // Apply saved margin
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val marginTop = prefs.getSafeInt(KEY_CHRISTMAS_LIGHTS_MARGIN, 0)
        val layoutParams = container.layoutParams as RelativeLayout.LayoutParams
        layoutParams.topMargin = (marginTop * resources.displayMetrics.density).toInt()
        container.layoutParams = layoutParams

        // Initialize lights
        if (christmasLightsManager == null) {
            christmasLightsManager = ChristmasLightsManager(
                context = this,
                container = container,
                onShowSettings = { createAndShowWallpaperDialog("settings") },
                onExitLights = {
                    val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    prefs.edit { putBoolean(KEY_CHRISTMAS_LIGHTS_VISIBLE, false) }
                    cleanupChristmasLights()
                }
            )
        }
        christmasLightsManager?.initialize()

        // Initialize and start snowfall
        if (snowfallManager == null) {
            snowfallManager = SnowfallManager(this, snowContainer)
        }
        snowfallManager?.start()

        // Set up click listener to toggle jingle bells music
        container.setOnClickListener {
            toggleJingleBellsMusic()
        }

        // Set up long press listener for context menu
        container.setOnTouchListener { view, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                // Store touch coordinates for potential long press
                view.tag = Pair(event.rawX, event.rawY)
            }
            false // Let other touch events process normally
        }

        container.setOnLongClickListener { view ->
            // Get stored touch coordinates
            val coords = view.tag as? Pair<*, *>
            val x = (coords?.first as? Float) ?: 0f
            val y = (coords?.second as? Float) ?: 0f
            showChristmasLightsContextMenu(x, y)
            true
        }

        Log.d("MainActivity", "Christmas lights and snowfall initialized with margin: ${marginTop}dp")
    }

    private fun showChristmasLightsContextMenu(x: Float, y: Float) {
        if (isBackGestureInProgress) {
            return
        }
        Log.d("MainActivity", "showChristmasLightsContextMenu called")
        Helpers.performHapticFeedback(this)

        if (::contextMenu.isInitialized) {
            // Create context menu items
            val menuItems = listOf(
                ContextMenuItem(
                    title = "Hide Christmas Lights",
                    action = {
                        // Update SharedPreferences to disable Christmas lights
                        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        prefs.edit { putBoolean(KEY_CHRISTMAS_LIGHTS_VISIBLE, false) }

                        // Clean up and hide
                        cleanupChristmasLights()

                        Log.d("MainActivity", "Christmas lights hidden via context menu")
                    }
                )
            )

            // Show the menu
            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true

            // Hide start menu if visible
            if (isStartMenuVisible) {
                hideStartMenu()
            }
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }

    private fun cleanupChristmasLights() {
        val wrapper = findViewById<RelativeLayout>(R.id.christmas_wrapper)

        // Hide the wrapper
        wrapper.visibility = View.GONE

        // Cleanup lights (also removes tray icon)
        christmasLightsManager?.cleanup()
        christmasLightsManager = null

        // Stop and cleanup snowfall
        snowfallManager?.stop()
        snowfallManager = null

        // Stop music
        stopJingleBellsMusic()

        Log.d("MainActivity", "Christmas lights and snowfall cleaned up")
    }

    private fun initializeTaskbarCars() {
        if (taskbarCarsManager != null) return
        taskbarCarsManager = TaskbarCarsManager(
            activity = this,
            container = findViewById(R.id.mm2_cars_container),
            prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE),
            onShowSettings = { createAndShowWallpaperDialog("settings") },
            onExit = {
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit { putBoolean(KEY_MM2_CARS_VISIBLE, false) }
                cleanupTaskbarCars()
            }
        ).also { it.initialize() }
    }

    private fun cleanupTaskbarCars() {
        taskbarCarsManager?.cleanup()
        taskbarCarsManager = null
    }

    private fun toggleJingleBellsMusic() {
        if (jingleBellsMediaPlayer?.isPlaying == true) {
            stopJingleBellsMusic()
        } else {
            playJingleBellsMusic()
        }
    }

    private fun playJingleBellsMusic() {
        try {
            // Stop and release any existing player
            stopJingleBellsMusic()

            // Create and configure new MediaPlayer
            jingleBellsMediaPlayer = MediaPlayer.create(this, R.raw.jingle_bells)
            jingleBellsMediaPlayer?.isLooping = true
            jingleBellsMediaPlayer?.start()
            Log.d("MainActivity", "Jingle bells music started")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error playing jingle bells music", e)
        }
    }

    private fun stopJingleBellsMusic() {
        try {
            jingleBellsMediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
                jingleBellsMediaPlayer = null
                Log.d("MainActivity", "Jingle bells music stopped")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error stopping jingle bells music", e)
        }
    }

    private fun getCurrentThemeWallpaperKeys(): Pair<String, String> {
        return getCurrentThemeWallpaperKeysTypeSafe()
    }

    private fun getDefaultWallpaperForTheme(): String {
        return getDefaultWallpaperForCurrentTheme()
    }
    
    private fun getUserName(): String {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getString(KEY_USER_NAME, "User") ?: "User"
    }
    
    private fun setUserName(userName: String) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit { putString(KEY_USER_NAME, userName) }
        updateProfileName()
    }
    
    private fun updateProfileName() {
        val userName = getUserName()
        profileNameView?.text = userName
        Log.d("MainActivity", "Updated profile name to: $userName")
    }

    private fun updateProfilePicture() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val iconPath = prefs.getString("user_icon_path", "default") ?: "default"

        try {
            val drawable = if (iconPath == "default") {
                // Use default user icon
                ContextCompat.getDrawable(this, R.drawable.user)
            } else {
                // Load custom icon from assets
                val inputStream = assets.open(iconPath)
                val customDrawable = Drawable.createFromStream(inputStream, iconPath)
                inputStream.close()
                customDrawable
            }

            profilePictureView?.setImageDrawable(drawable)
            Log.d("MainActivity", "Updated profile picture to: $iconPath")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error loading profile picture: ${e.message}")
            // Fallback to default icon
            profilePictureView?.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.user))
        }
    }

    private fun toggleRover() {
        val isCurrentlyVisible = isRoverVisible()
        val newVisibility = !isCurrentlyVisible
        
        // Save new state
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_ROVER_VISIBLE, newVisibility) }
        
        // Apply visibility
        if (::agentView.isInitialized) {
            agentView.visibility = if (newVisibility) View.VISIBLE else View.GONE
            Log.d("MainActivity", "Rover visibility changed to: ${if (newVisibility) "VISIBLE" else "GONE"}")
        }
        
        // Refresh commands list to update button text
        val commandsRecyclerView = findViewById<RecyclerView>(R.id.commands_recycler_view)
        if (commandsRecyclerView != null) {
            setupCommandsList(commandsRecyclerView)
        }
    }
    
    private fun showAgentSelectionDialog() {
        // Set cursor to busy while loading
        setCursorBusy()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowAgentSelectionDialog()
        }
    }

    private fun createAndShowAgentSelectionDialog() {
        val agents = Agent.ALL_AGENTS
        val currentAgent = agentView.getCurrentAgent()
        val currentIndex = agents.indexOf(currentAgent)

        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.setTitle("Select Agent")

        // Create content view
        val contentView = LinearLayout(this)
        contentView.orientation = LinearLayout.VERTICAL
        contentView.setPadding(12.dpToPx(), 12.dpToPx(), 12.dpToPx(), 12.dpToPx())

        // Create radio group for agent selection
        val radioGroup = android.widget.RadioGroup(this)
        radioGroup.orientation = android.widget.RadioGroup.VERTICAL

        agents.forEachIndexed { index, agent ->
            val radioButton = android.widget.RadioButton(this)
            radioButton.id = View.generateViewId() // Generate unique ID for proper grouping
            radioButton.text = agent.name
            radioButton.isChecked = (index == currentIndex)
            radioButton.setTextColor(Color.BLACK)
            radioButton.textSize = 14f
            radioButton.setPadding(4.dpToPx(), 8.dpToPx(), 4.dpToPx(), 8.dpToPx())
            radioGroup.addView(radioButton)
        }

        contentView.addView(radioGroup)

        // Add spacing
        val spacer = View(this)
        spacer.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            8.dpToPx()
        )
        contentView.addView(spacer)

        // Create buttons container
        val buttonsContainer = LinearLayout(this)
        buttonsContainer.orientation = LinearLayout.HORIZONTAL
        buttonsContainer.gravity = android.view.Gravity.END

        // Get the appropriate button background based on theme
        val buttonBackground = getButtonBackgroundForCurrentTheme()

        // Create OK button
        val okButton = TextView(this).apply {
            text = "OK"
            setTextColor(Color.BLACK)
            textSize = 12f
            gravity = android.view.Gravity.CENTER
            setPadding(16.dpToPx(), 8.dpToPx(), 16.dpToPx(), 8.dpToPx())
            setBackgroundResource(buttonBackground)
            backgroundTintList = null
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 8.dpToPx()
            }
        }

        // Create Cancel button
        val cancelButton = TextView(this).apply {
            text = "Cancel"
            setTextColor(Color.BLACK)
            textSize = 12f
            gravity = android.view.Gravity.CENTER
            setPadding(16.dpToPx(), 8.dpToPx(), 16.dpToPx(), 8.dpToPx())
            setBackgroundResource(buttonBackground)
            backgroundTintList = null
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        buttonsContainer.addView(okButton)
        buttonsContainer.addView(cancelButton)
        contentView.addView(buttonsContainer)

        windowsDialog.setContentView(contentView)

        // Apply theme fonts to the entire dialog content
        applyThemeFontsToDialog(contentView)

        // Create the dialog container
        // OK button click handler
        okButton.setOnClickListener {
            playClickSound()
            val selectedButtonId = radioGroup.checkedRadioButtonId
            if (selectedButtonId != -1) {
                val selectedRadioButton = radioGroup.findViewById<android.widget.RadioButton>(selectedButtonId)
                val selectedIndex = radioGroup.indexOfChild(selectedRadioButton)
                if (selectedIndex >= 0 && selectedIndex < agents.size) {
                    val selectedAgent = agents[selectedIndex]
                    if (selectedAgent != currentAgent) {
                        agentView.setCurrentAgent(selectedAgent)

                        // Refresh commands list to update agent name and icon
                        refreshCommandsList()

                        Log.d("MainActivity", "Agent changed to: ${selectedAgent.name}")
                    }
                }
            }
            floatingWindowManager.removeWindow(windowsDialog)
        }

        // Cancel button click handler
        cancelButton.setOnClickListener {
            playClickSound()
            floatingWindowManager.removeWindow(windowsDialog)
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }

    private fun showAgentContextMenu(agent: Agent, agentX: Float, agentY: Float) {
        Log.d("MainActivity", "Showing context menu for agent: ${agent.name} at position ($agentX, $agentY)")
        
        if (::contextMenu.isInitialized) {
            // Create agent context menu items
            val menuItems = mutableListOf(
                ContextMenuItem("Change Agent", isEnabled = true, action = {
                    Log.d("MainActivity", "Opening agent selection dialog from context menu")
                    showAgentSelectionDialog()
                })
            )

            // Only worth offering while there is a chat the agent would otherwise carry on with
            if (AgentAiSettings.isAiMode(this) && AgentAiMemory.hasConversation(this, agent)) {
                menuItems.add(ContextMenuItem("Forget Conversation", isEnabled = true, action = {
                    AgentAiMemory.forget(this)
                    speechBubbleView.showSpeech(
                        "Forgotten! What were we talking about?",
                        agentView.x, agentView.y, agentView.width, agentView.height
                    )
                    Log.d("MainActivity", "Conversation with ${agent.name} forgotten")
                }))
            }

            menuItems.add(ContextMenuItem("", isEnabled = false)) // Divider
            menuItems.add(ContextMenuItem("Hide Agent", isEnabled = true, action = {
                Log.d("MainActivity", "Hiding agent: ${agent.name}")
                toggleRover() // This will hide the agent
            }))
            
            // Show the menu at agent position
            contextMenu.showMenu(menuItems, agentX, agentY)
            isContextMenuVisible = true
            
            // Hide start menu if visible
            if (isStartMenuVisible) {
                hideStartMenu()
            }
            
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }
    
    private fun showQuickGlanceContextMenu(screenX: Float, screenY: Float) {
        Log.d("MainActivity", "Showing context menu for Quick Glance widget at position ($screenX, $screenY)")
        
        if (::contextMenu.isInitialized) {
            // Create Quick Glance context menu items
            val menuItems = ContextMenuItems.getQuickGlanceMenuItems(
                onMoveQuickGlance = {
                    Log.d("MainActivity", "Quick Glance entering move mode")
                    startQuickGlanceMoveMode()
                },
                onHideQuickGlance = {
                    Log.d("MainActivity", "Hiding Quick Glance widget")
                    toggleQuickGlance()
                },
                onRefreshCalendar = {
                    Log.d("MainActivity", "Refreshing calendar data")
                    refreshWidgetData()
                },
                onToggleCalendarEvents = {
                    Log.d("MainActivity", "Toggling calendar events setting")
                    val currentState = quickGlanceWidget.isShowCalendarEventsEnabled()
                    quickGlanceWidget.setShowCalendarEvents(!currentState)
                },
                isCalendarEventsEnabled = quickGlanceWidget.isShowCalendarEventsEnabled()
            )
            
            // Show the menu at the specified position
            contextMenu.showMenu(menuItems, screenX, screenY)
            isContextMenuVisible = true
            
            // Hide start menu if visible
            if (isStartMenuVisible) {
                hideStartMenu()
            }
            
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }
    
    private fun showUserNameDialog() {
        // Set cursor to busy while loading
        setCursorBusy()
        hideStartMenu()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowUserNameDialog()
        }
    }

    private fun createAndShowUserNameDialog() {
        val currentUserName = getUserName()

        showRenameDialog(
            title = "Change User Name",
            initialText = currentUserName,
            hint = "User name"
        ) { newName ->
            if (newName != currentUserName) {
                setUserName(newName)
                Log.d("MainActivity", "User name changed to: $newName")
            }
        }

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }
    
    private fun toggleRecycleBin() {
        val isCurrentlyVisible = isRecycleBinVisible()
        val newVisibility = !isCurrentlyVisible
        
        // Save new state
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit {putBoolean(KEY_RECYCLE_BIN_VISIBLE, newVisibility) }

        if (newVisibility) {
            // Show recycle bin - add it to the first available grid space
            showRecycleBin()
        } else {
            // Hide recycle bin - remove it from desktop and free up grid space
            hideRecycleBin()
        }
        
        // Refresh commands list to update button text
        val commandsRecyclerView = findViewById<RecyclerView>(R.id.commands_recycler_view)
        if (commandsRecyclerView != null) {
            setupCommandsList(commandsRecyclerView)
        }
        
        Log.d("MainActivity", "Recycle Bin visibility changed to: ${if (newVisibility) "VISIBLE" else "GONE"}")
    }
    
    private fun toggleQuickGlance() {
        val isCurrentlyVisible = isQuickGlanceVisible()
        val newVisibility = !isCurrentlyVisible
        
        // Save new state
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit {putBoolean(KEY_QUICK_GLANCE_VISIBLE, newVisibility) }

        if (::quickGlanceWidget.isInitialized) {
            if (!newVisibility) quickGlanceWidget.setMoveMode(false)
            quickGlanceWidget.visibility = if (newVisibility) View.VISIBLE else View.GONE
        }
        
        // Refresh commands list to update button visibility
        val commandsRecyclerView = findViewById<RecyclerView>(R.id.commands_recycler_view)
        if (commandsRecyclerView != null) {
            setupCommandsList(commandsRecyclerView)
        }
        
        Log.d("MainActivity", "Quick Glance visibility changed to: ${if (newVisibility) "VISIBLE" else "GONE"}")
    }

    private fun toggleShortcutArrow() {
        val isCurrentlyVisible = isShortcutArrowVisible()
        val newVisibility = !isCurrentlyVisible

        // Save new state
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_SHORTCUT_ARROW_VISIBLE, newVisibility) }

        // Update all desktop icons to reflect the change
        refreshDesktopIconsVisibility()

        Log.d("MainActivity", "Shortcut arrow visibility changed to: ${if (newVisibility) "VISIBLE" else "GONE"}")
    }

    private fun refreshDesktopIconsVisibility() {
        // Update visibility for all desktop icons
        for (i in 0 until desktopContainer.childCount) {
            val child = desktopContainer.getChildAt(i)
            if (child is DesktopIconView) {
                child.updateShortcutArrowVisibility(isShortcutArrowVisible())
            }
        }
    }

    private fun setSwipeRightApp(appInfo: AppInfo) {
        setDefaultApp(DefaultAppRole.SWIPE_RIGHT, appInfo.packageName)

        Log.d("MainActivity", "Set swipe right app to: ${appInfo.name} (${appInfo.packageName})")
        showNotification("Swipe Right App changed", "Swipe right app set to ${appInfo.name}")
    }

    private fun setWeatherApp(appInfo: AppInfo) {
        setDefaultApp(DefaultAppRole.WEATHER, appInfo.packageName)

        showNotification("Weather app set", "Tap the weather icon to open ${appInfo.name}")
    }

    private fun getDefaultApp(role: DefaultAppRole): String? =
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString(role.prefKey, null)

    private fun setDefaultApp(role: DefaultAppRole, packageName: String?) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit {
            if (packageName == null) remove(role.prefKey) else putString(role.prefKey, packageName)
        }
    }

    /**
     * Opens the app chosen for [role] in Settings > Default Apps.
     *
     * False when none is chosen, or the one that was can no longer be opened - uninstalled,
     * or a launcher program that has since been retired - so the caller can fall back to
     * whatever the phone itself has to offer.
     */
    private fun launchDefaultApp(role: DefaultAppRole): Boolean {
        val chosen = getDefaultApp(role) ?: return false
        if (isSystemApp(chosen)) {
            if (chosen !in systemAppActions) return false
            launchSystemApp(chosen)
            return true
        }
        val intent = packageManager.getLaunchIntentForPackage(chosen) ?: return false
        return try {
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w("MainActivity", "Couldn't open default ${role.label} app $chosen", e)
            false
        }
    }

    /** Starts [intent] only if something on this phone will answer it. */
    private fun startIfResolvable(intent: Intent): Boolean {
        if (intent.resolveActivity(packageManager) == null) return false
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w("MainActivity", "Couldn't start $intent", e)
            false
        }
    }

    /**
     * Says there is nothing to open for [role], and takes a tap on the bubble straight to
     * the setting that fixes it. A phone without Google's apps - GrapheneOS, say - may have
     * no clock or weather app the launcher knows to look for, and a tap that silently does
     * nothing reads as a broken launcher.
     */
    private fun showNoDefaultAppNotification(role: DefaultAppRole) {
        val what = role.label.lowercase()
        showNotification(
            "No $what app",
            "There's no $what app set. Tap here to choose one in Settings."
        ) { createAndShowWallpaperDialog("default_apps") }
    }

    /**
     * Fills the Default Apps section of Settings: one picker per [DefaultAppRole], listing
     * every app that can be opened, with "(Not set)" first to hand the choice back to the
     * phone.
     */
    private fun setupDefaultAppSpinners(contentView: View, spinnerLayoutId: Int, dropdownLayoutId: Int) {
        val spinners = mapOf(
            DefaultAppRole.WEATHER to R.id.default_weather_app_spinner,
            DefaultAppRole.CLOCK to R.id.default_clock_app_spinner,
            DefaultAppRole.CALENDAR to R.id.default_calendar_app_spinner,
            DefaultAppRole.SWIPE_RIGHT to R.id.default_swipe_right_app_spinner
        )

        // Names only - the Start menu's own list carries an icon for every app, which this
        // has no use for and would be slow to build here
        val choices = mutableMapOf<String, String>()
        getSystemAppsList().forEach { choices[it.packageName] = it.name }
        try {
            val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(launchable, 0).forEach { info ->
                val pkg = info.activityInfo.packageName
                if (pkg != packageName && pkg !in choices) {
                    choices[pkg] = info.loadLabel(packageManager).toString()
                }
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Couldn't list apps for Default Apps", e)
        }
        val apps = choices.entries.sortedBy { it.value.lowercase() }
        val packages = listOf<String?>(null) + apps.map { it.key }
        val names = listOf("(Not set)") + apps.map { it.value }

        for ((role, spinnerId) in spinners) {
            val spinner = contentView.findViewById<android.widget.Spinner>(spinnerId) ?: continue
            val adapter = android.widget.ArrayAdapter(this, spinnerLayoutId, names)
            adapter.setDropDownViewResource(dropdownLayoutId)
            spinner.adapter = adapter
            // A choice whose app has since gone shows as not set, which is what it now is
            spinner.setSelection(packages.indexOf(getDefaultApp(role)).coerceAtLeast(0))
            spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: android.widget.AdapterView<*>, view: View?, position: Int, id: Long) {
                    val picked = packages[position]
                    // Setting the selection above calls this too; only a real change is saved,
                    // so opening Settings never clears a choice whose app is gone for now
                    if (picked == null && position == 0 && getDefaultApp(role) !in packages) return
                    if (picked != getDefaultApp(role)) setDefaultApp(role, picked)
                }

                override fun onNothingSelected(parent: android.widget.AdapterView<*>) {}
            }
        }
    }
    
    private fun showRecycleBin() {
        if (::recycleBin.isInitialized && recycleBin.parent == null) {
            // Find first available grid position
            val position = findFirstAvailableGridPosition()
            // Add to desktop at the calculated position
            val layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            )
            layoutParams.leftMargin = position.first
            layoutParams.topMargin = position.second

            desktopContainer.addView(recycleBin, layoutParams)
            recycleBin.visibility = View.VISIBLE

            // Set recycle bin to the calculated grid position
            recycleBin.x = position.first.toFloat()
            recycleBin.y = position.second.toFloat()

            // Update desktop icon position and save
            val desktopIcon = recycleBin.getDesktopIcon()
            if (desktopIcon != null) {
                desktopIcon.x = position.first.toFloat()
                desktopIcon.y = position.second.toFloat()
                saveDesktopIconPosition(desktopIcon)
            } else {
                Log.d("MainActivity", "Recycle Bin added to grid at position: ${position.first}, ${position.second}")
            }
        } else if (::recycleBin.isInitialized) {
            // Just make it visible if already in layout
            recycleBin.visibility = View.VISIBLE
        }
    }
    
    private fun hideRecycleBin() {
        if (::recycleBin.isInitialized) {
            recycleBin.visibility = View.GONE
            // Optionally remove from parent to truly free up space
            val parent = recycleBin.parent as? RelativeLayout
            parent?.removeView(recycleBin)
            Log.d("MainActivity", "Recycle Bin hidden and removed from desktop")
        }
    }

    private fun toggleMyComputer() {
        val isCurrentlyVisible = isMyComputerVisible()
        val newVisibility = !isCurrentlyVisible

        // Save new state
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_MY_COMPUTER_VISIBLE, newVisibility) }

        if (newVisibility) {
            // Show My Computer - add it to the first available grid space
            showMyComputer()
        } else {
            // Hide My Computer - remove it from desktop and free up grid space
            hideMyComputer()
        }

        Log.d("MainActivity", "My Computer visibility changed to: ${if (newVisibility) "VISIBLE" else "GONE"}")
    }

    private fun showMyComputer() {
        val myComputer = this.myComputer ?: return
        if (myComputer.parent == null) {
            // Find first available grid position
            val position = findFirstAvailableGridPosition()
            // Add to desktop at the calculated position
            val layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            )
            layoutParams.leftMargin = position.first
            layoutParams.topMargin = position.second

            desktopContainer.addView(myComputer, layoutParams)
            myComputer.visibility = View.VISIBLE

            // Set My Computer to the calculated grid position
            myComputer.x = position.first.toFloat()
            myComputer.y = position.second.toFloat()

            // Update desktop icon position and save
            val desktopIcon = myComputer.getDesktopIcon()
            if (desktopIcon != null) {
                desktopIcon.x = position.first.toFloat()
                desktopIcon.y = position.second.toFloat()
                saveDesktopIconPosition(desktopIcon)
            } else {
                Log.d("MainActivity", "My Computer added to grid at position: ${position.first}, ${position.second}")
            }
        } else {
            // Just make it visible if already in layout
            myComputer.visibility = View.VISIBLE
        }
    }

    private fun hideMyComputer() {
        val myComputer = this.myComputer ?: return
        myComputer.visibility = View.GONE
        // Optionally remove from parent to truly free up space
        val parent = myComputer.parent as? RelativeLayout
        parent?.removeView(myComputer)
        Log.d("MainActivity", "My Computer hidden and removed from desktop")
    }

    private fun toggleBriefcase() {
        val newVisibility = !isBriefcaseVisible()

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_BRIEFCASE_VISIBLE, newVisibility) }

        if (newVisibility) showBriefcaseIcon() else hideBriefcaseIcon()

        Log.d("MainActivity", "My Briefcase visibility changed to: ${if (newVisibility) "VISIBLE" else "GONE"}")
    }

    private fun showBriefcaseIcon() {
        val briefcaseIcon = this.briefcaseIcon ?: return
        if (briefcaseIcon.parent == null) {
            val position = findFirstAvailableGridPosition()
            val layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            )
            layoutParams.leftMargin = position.first
            layoutParams.topMargin = position.second

            desktopContainer.addView(briefcaseIcon, layoutParams)
            briefcaseIcon.visibility = View.VISIBLE
            briefcaseIcon.x = position.first.toFloat()
            briefcaseIcon.y = position.second.toFloat()

            val desktopIcon = briefcaseIcon.getDesktopIcon()
            if (desktopIcon != null) {
                desktopIcon.x = position.first.toFloat()
                desktopIcon.y = position.second.toFloat()
                saveDesktopIconPosition(desktopIcon)
            }
        } else {
            briefcaseIcon.visibility = View.VISIBLE
        }
    }

    private fun hideBriefcaseIcon() {
        val briefcaseIcon = this.briefcaseIcon ?: return
        briefcaseIcon.visibility = View.GONE
        val parent = briefcaseIcon.parent as? RelativeLayout
        parent?.removeView(briefcaseIcon)
        Log.d("MainActivity", "My Briefcase hidden and removed from desktop")
    }

    private fun findFirstAvailableGridPosition(): Pair<Int, Int> {
        val iconSize = (90 * resources.displayMetrics.density).toInt()
        val margin = (12 * resources.displayMetrics.density).toInt()
        val totalIconSize = iconSize + margin * 2
        
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val taskbarHeight = (70 * resources.displayMetrics.density).toInt()
        
        val cols = (screenWidth - margin) / totalIconSize
        val rows = (screenHeight - taskbarHeight - margin) / totalIconSize
        
        // Check each grid position to find the first available one
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val x = margin + col * totalIconSize
                val y = margin + row * totalIconSize
                
                // Check if this position is occupied by any desktop icon
                var occupied = false
                for (i in 0 until desktopContainer.childCount) {
                    val child = desktopContainer.getChildAt(i)
                    if (child is DesktopIconView && (child.getDesktopIcon()?.page ?: 0) == currentDesktopPage) {
                        val childX = child.x.toInt()
                        val childY = child.y.toInt()
                        
                        // Check if positions overlap (with some tolerance)
                        if (abs(childX - x) < totalIconSize / 2 && abs(childY - y) < totalIconSize / 2) {
                            occupied = true
                            break
                        }
                    }
                }
                
                if (!occupied) {
                    return Pair(x, y)
                }
            }
        }
        
        // If no position found, return a default position
        return Pair(margin, margin)
    }
    
    /**
     * Keeps the screensaver away while text is being typed. Neither of the timer's usual signals
     * sees a soft keyboard: its taps go to the IME's own window, never through dispatchTouchEvent,
     * and letters are committed through the InputConnection rather than as key events. The field
     * taking the text is the one place a keystroke does show up, so every EditText that gains
     * focus gets [typingWatcher] hung on it.
     */
    private fun setupTypingDetection() {
        watchTypingForScreensaver(currentFocus)
        window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
            watchTypingForScreensaver(newFocus)
        }
    }

    private val typingWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            if (::screensaverManager.isInitialized) {
                screensaverManager.resetInactivityTimer()
            }
        }
        override fun afterTextChanged(s: Editable?) {}
    }

    /** Removing first keeps this idempotent - a field can take focus any number of times. */
    private fun watchTypingForScreensaver(view: View?) {
        val field = view as? EditText ?: return
        field.removeTextChangedListener(typingWatcher)
        field.addTextChangedListener(typingWatcher)
    }

    private fun setupKeyboardDetection() {
        val rootView = findViewById<View>(android.R.id.content)

        // Use modern WindowInsets API for reliable keyboard detection (API 30+)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val imeVisible = insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())
            val imeHeight = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom

            val wasKeyboardOpen = isKeyboardOpen
            isKeyboardOpen = imeVisible

            // Only adjust if keyboard state changed and start menu is visible
            if (wasKeyboardOpen != isKeyboardOpen && isStartMenuVisible) {
                adjustStartMenuForKeyboard()
            }

            // Someone at the keyboard is not idle, whatever the inactivity timer thinks
            if (::screensaverManager.isInitialized) {
                screensaverManager.setKeyboardVisible(imeVisible)
            }

            // Return insets to allow other listeners to handle them
            insets
        }
    }
    
    private fun adjustStartMenuForKeyboard() {
        if (!::startMenu.isInitialized) return

        // Get the ConstraintLayout container by ID
        val startMenuContainer = findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.start_menu_container) ?: return
        val layoutParams = startMenuContainer.layoutParams as? RelativeLayout.LayoutParams ?: return

        // Save original layout params the first time (they have the 70dp bottom margin from XML)
        if (originalStartMenuLayoutParams == null) {
            originalStartMenuLayoutParams = RelativeLayout.LayoutParams(layoutParams)
        }

        if (isKeyboardOpen) {
            // Calculate available space above keyboard
            val rootView = findViewById<View>(android.R.id.content)
            val rect = android.graphics.Rect()
            rootView.getWindowVisibleDisplayFrame(rect)

            // Calculate available height above keyboard (rect.bottom is where keyboard starts)
            val availableHeight = rect.bottom

            // Adjust container to fill available space
            layoutParams.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
            layoutParams.height = (availableHeight * startMenuShrink).toInt()
            layoutParams.topMargin = availableHeight - layoutParams.height
            layoutParams.bottomMargin = 0

        } else {
            // Restore original layout params (including the 70dp bottom margin)
            originalStartMenuLayoutParams?.let { original ->
                layoutParams.height = original.height
                layoutParams.topMargin = original.topMargin
                layoutParams.bottomMargin = original.bottomMargin
                layoutParams.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
            }
        }

        startMenuContainer.layoutParams = layoutParams
        // The copy may be from before a rotation, and its shrink margins with it
        if (!isKeyboardOpen) applyStartMenuShrink()
    }
    
    private fun loadInstalledApps() {
        // If already loading, return early
        if (isAppListLoading) {
            Log.d("MainActivity", "App list already loading, skipping")
            return
        }

        // Use cached list if available
        cachedAppList?.let { cachedApps ->
            Log.d("MainActivity", "Using cached app list (${cachedApps.size} apps)")
            setupAppsAdapterFromList(cachedApps)
            return
        }

        // Load apps asynchronously
        isAppListLoading = true
        Thread {
            try {
                Log.d("MainActivity", "Loading apps asynchronously...")
                val appList = loadAppsInBackground()

                runOnUiThread {
                    cachedAppList = appList
                    isAppListLoading = false
                    setupAppsAdapterFromList(appList)
                    Log.d("MainActivity", "Apps loaded and cached (${appList.size} apps)")
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error loading apps in background", e)
                runOnUiThread {
                    isAppListLoading = false
                }
            }
        }.start()
    }

    private fun loadAppsInBackground(): List<AppInfo> {
        val packageManager = packageManager
        val appInfoMap = mutableMapOf<String, AppInfo>()

        // Add system apps first (with icons loaded since they're from resources)
        getSystemAppsList().forEach { systemApp ->
            appInfoMap[systemApp.packageName] = systemApp
        }

        // Get all apps with launcher intents
        // Load icons immediately (cached for performance) - provides smooth scrolling
        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null)
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfoList = packageManager.queryIntentActivities(mainIntent, 0)

            Log.d("MainActivity", "Loading ${resolveInfoList.size} apps with cached icons for smooth scrolling")

            resolveInfoList.forEach { resolveInfo ->
                val packageName = resolveInfo.activityInfo.packageName
                if (!appInfoMap.containsKey(packageName)) {
                    // Load icon immediately - uses cache so it's fast on subsequent loads
                    val icon = getAppIcon(packageName, skipCustom = true) ?: resolveInfo.loadIcon(packageManager)
                    appInfoMap[packageName] = AppInfo(
                        name = resolveInfo.loadLabel(packageManager).toString(),
                        packageName = packageName,
                        icon = icon
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error loading apps", e)
        }

        val mainApps = appInfoMap.values.toList().sortedBy { it.name.lowercase() }

        // Private space apps ride along at the end, already sorted. Empty while it is locked.
        val privateApps = PrivateSpace.profile(this)?.let { PrivateSpace.loadApps(this, it) }.orEmpty()

        return mainApps + privateApps
    }

    private fun setupAppsAdapterFromList(appList: List<AppInfo>) {
        // Get pinned apps for the commands panel
        val pinnedApps = getPinnedApps()
        val hiddenApps = getHiddenApps()

        // Hidden apps are only listed when the menu was opened with them explicitly requested
        val (privateApps, mainApps) = appList.partition { it.isPrivate }
        val visibleApps = if (isShowingHiddenApps) {
            mainApps
        } else {
            mainApps.filterNot { hiddenApps.contains(it.packageName) }
        }

        // Create final list with all apps. The launcher's own programs open from
        // Accessories at the top, the way All Programs keeps Windows' own.
        val finalAppsList = mutableListOf<Any>()
        val (accessoryApps, otherApps) = visibleApps.partition { it.packageName in ACCESSORIES_PROGRAMS }
        accessoriesFolder(accessoryApps)?.let { finalAppsList.add(it) }
        finalAppsList.addAll(otherApps)

        // The private space goes last, under its own "Private" row, the way Android's own
        // app drawer lays it out. Locked, the row is all there is - unless the user asked for
        // the space to disappear entirely while locked.
        PrivateSpace.profile(this)?.let { user ->
            val isLocked = PrivateSpace.isLocked(this, user)
            if (!isLocked || !PrivateSpace.isHiddenWhenLocked(this)) {
                finalAppsList.add("") // Separator
                finalAppsList.add(PrivateSpaceHeader(isLocked))
                if (!isLocked) finalAppsList.addAll(privateApps)
            }
        }

        Log.d("MainActivity", "Setting up apps adapter with ${visibleApps.size} apps (${pinnedApps.size} pinned, ${hiddenApps.size} hidden)")

        appsAdapter = AppsAdapter(this, finalAppsList,
            onAppClick = { hideStartMenu() },
            onAppLongClick = { appInfo, x, y ->
                showStartMenuAppContextMenu(appInfo, x, y)
            },
            pinnedApps = pinnedApps.toSet(),
            onAppLaunched = {
                // No automatic tracking - apps must be manually pinned
            },
            recentApps = pinnedApps.toSet(),
            hiddenApps = hiddenApps,
            onPrivateSpaceClick = { header -> setPrivateSpaceLocked(!header.isLocked) },
            onPrivateSpaceLongClick = { header, x, y -> showPrivateSpaceContextMenu(header, x, y) },
            onFolderClick = { folder, row -> showStartMenuFolder(folder, row) }
        )
        appsRecyclerView.adapter = appsAdapter
        // A new adapter has no scroll position, and stackFromEnd would lay it out from the
        // last app. The list often arrives (async) after the menu already opened.
        scrollAppListToTop()

        // Apply current theme to the adapter
        appsAdapter?.onThemeChanged(themeManager.getSelectedTheme())
    }

    /**
     * Accessories, laid out like the web desktop's: Entertainment and Games inside it, then its
     * own programs. Every program the launcher brings is in there somewhere. A folder left with nothing in it (all hidden, say) is not shown.
     */
    private fun accessoriesFolder(apps: List<AppInfo>): StartMenuFolder? {
        val byPackage = apps.associateBy { it.packageName }
        fun programs(packages: List<String>) = packages.mapNotNull { byPackage[it] }.sortedBy { it.name.lowercase() }
        val children = mutableListOf<Any>()
        programs(ACCESSORIES_ENTERTAINMENT).takeIf { it.isNotEmpty() }?.let { children.add(StartMenuFolder("Entertainment", it)) }
        programs(ACCESSORIES_GAMES).takeIf { it.isNotEmpty() }?.let { children.add(StartMenuFolder("Games", it)) }
        children.addAll(programs(ACCESSORIES_OWN))
        return if (children.isEmpty()) null else StartMenuFolder("Accessories", children)
    }

    /**
     * Opens a folder of the app list as Windows did: its own menu beside the folder's row,
     * the folders inside it opening further menus of their own, and the row lit meanwhile.
     */
    private fun showStartMenuFolder(folder: StartMenuFolder, row: View) {
        startMenuFolderMenu?.dismiss()
        // The folder's menu takes over from the search box: the keyboard goes, and without
        // the focus it does not come back when the menu closes or one of its programs starts.
        if (::searchBox.isInitialized) {
            val imm = attributionContext("system").getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(searchBox.windowToken, 0)
            searchBox.clearFocus()
        }
        val folderIcon = AppCompatResources.getDrawable(this, themeManager.getFolderIconRes(themeManager.getSelectedTheme()))
        fun itemsOf(children: List<Any>): List<ContextMenuItem> = children.mapNotNull { child ->
            when (child) {
                is StartMenuFolder -> ContextMenuItem(
                    child.name.replace("&", "&&"), icon = folderIcon, submenu = itemsOf(child.children)
                )
                is AppInfo -> ContextMenuItem(
                    child.name.replace("&", "&&"), icon = child.icon,
                    action = { appsAdapter?.launchApp(child) },
                    onLongPress = { x, y -> showStartMenuFolderAppContextMenu(child, x, y) }
                )
                else -> null
            }
        }
        row.isSelected = true
        startMenuFolderMenu = WinMenuPopup(WinUi(this)).also { menu ->
            menu.onPicked = { menu.dismiss() }
            // Tapping the next folder in the list opens it straight away
            menu.passTapsToSiblings = true
            menu.show(row, itemsOf(folder.children), toTheSide = true) {
                row.isSelected = false
                if (startMenuFolderMenu === menu) startMenuFolderMenu = null
            }
        }
    }

    /** A program in a Start menu folder: pinning it to Start, or a shortcut to it on the desktop. */
    private fun showStartMenuFolderAppContextMenu(appInfo: AppInfo, x: Float, y: Float) {
        if (!::contextMenu.isInitialized) return
        val pinText = if (isAppPinned(appInfo.packageName)) "Unpin from Start" else "Pin to Start"
        val menuItems = listOf(
            ContextMenuItem(pinText, action = {
                togglePinnedApp(appInfo.packageName)
                // As from the list itself: the start menu stays open, the list catches up once
                // the context menu has closed
                refreshCommandsList()
                Handler(Looper.getMainLooper()).postDelayed({ loadInstalledApps() }, 50)
            }),
            ContextMenuItem("Send to Desktop", action = {
                createDesktopShortcut(appInfo)
                hideStartMenu()
            }),
        )
        contextMenu.showMenu(menuItems, x, y)
        isContextMenuVisible = true
    }

    private fun refreshAppListManually() {
        Log.d("MainActivity", "Manual app list refresh requested")
        cachedAppList = null // Clear cache
        isAppListLoading = false // Reset loading flag
        loadInstalledApps()

        // Also refresh the commands list
        refreshCommandsList()

        // Also call the original manual refresh for desktop icons
        manualRefreshAppsAndDesktop()
    }

    private fun setupSearchBox() {
        // A slanted face is for the hint alone: what is typed over it stands upright.
        val hintTypeface = searchBox.typeface
        val typedTypeface = if (hintTypeface?.isItalic == true) Typeface.create(hintTypeface, Typeface.NORMAL) else null
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString() ?: ""
                if (typedTypeface != null) {
                    val face = if (query.isEmpty()) hintTypeface else typedTypeface
                    if (searchBox.typeface !== face) searchBox.typeface = face
                }
                // filter() reports whether the visible set actually changed, so we only pay
                // for a scroll when the results moved.
                if (appsAdapter?.filter(query) == true && ::appsRecyclerView.isInitialized) {
                    appsRecyclerView.scrollToPosition(0)
                }
            }
        })

        // Handle search key press to open search intent
        searchBox.setOnKeyListener { _, keyCode, event ->
            if ((keyCode == android.view.KeyEvent.KEYCODE_SEARCH || keyCode == android.view.KeyEvent.KEYCODE_ENTER) && event.action == KeyEvent.ACTION_DOWN) {
                handleSearchBoxEnter()
                true
            } else {
                false
            }
        }
    }

    /**
     * Enter in the Start menu search box opens the top result, the way the real Start menu
     * runs its highlighted first hit. Only when nothing matched does the query fall through
     * to the web search.
     */
    private fun handleSearchBoxEnter() {
        val query = searchBox.text.toString().trim()
        if (query.isEmpty()) return

        // "marti" always opens its page, even when an app matches the query
        if (query == "marti") {
            showInternetExplorerDialog("https://gorjan.rocks/clients/marti/")
            hideStartMenu()
            return
        }

        // A program name, as typed into the real Run box: cmd, mspaint.exe, C:\WINDOWS\SOL.EXE
        val program = query.lowercase().substringAfterLast('\\').removeSuffix(".exe")
        runnablePrograms()[program]?.let { packageName ->
            // In the order a row of the list does it
            launchSystemApp(packageName)
            hideStartMenu()
            return
        }

        if (appsAdapter?.launchFirstResult() == true) {
            Log.d("MainActivity", "Enter launched first search result for '$query'")
            return
        }

        openSearchWithQuery(query)
        hideStartMenu()
    }

    /**
     * The launcher's own programs by the name Run and the Command Prompt know them by: each
     * one's exe name without ".exe", plus the real Windows names where ours differ.
     */
    private fun runnablePrograms(): Map<String, String> =
        getSystemAppsList().mapNotNull { app -> app.exeName?.let { it.lowercase().removeSuffix(".exe") to app.packageName } }.toMap() +
            PROGRAM_ALIASES

    private fun openSearchWithQuery(query: String) {
        // Open Internet Explorer floating window with Google search
        val searchUrl = "https://www.google.com/search?q=${Uri.encode(query)}"
        showInternetExplorerDialog(searchUrl)
        Log.d("MainActivity", "Opened IE window with search query: '$query'")
    }

    private fun setupProfilePictureClickListener() {
        profilePictureView = findViewById(R.id.profile_picture)
        profileNameView = findViewById(R.id.profile_name)
        profilePictureView?.setOnClickListener {
            hideStartMenu()
            showUserIconSelectionDialog()
        }

        profilePictureView?.setOnLongClickListener {
            playNextEggSound()
            true
        }
        
        // Add click listener to profile name for changing user name
        profileNameView?.setOnClickListener {
            showUserNameDialog()
        }
        
        // Load saved user name and picture on startup
        updateProfileName()
        updateProfilePicture()
    }
    
    private fun playNextEggSound() {
        if (eggSounds.isNotEmpty()) {
            val resourceId = eggSounds[currentEggSoundIndex]

            // Switch profile picture and name to Balmer while sound plays
            profilePictureView?.setImageResource(R.drawable.balmer)
            profileNameView?.text = "Balmer"

            // Play the sound using MediaPlayer for longer sounds
            playLongSound(resourceId)
            Log.d("MainActivity", "Playing egg sound (index $currentEggSoundIndex)")

            // Get the actual duration for this sound and schedule revert
            val duration = getMediaDuration(resourceId)
            Handler(Looper.getMainLooper()).postDelayed({
                // Revert profile picture and name back to original
                updateProfilePicture() // Use saved user icon
                updateProfileName() // Use saved user name instead of hardcoded "Gorjan"
                Log.d("MainActivity", "Reverted profile picture and name back to original after $duration ms")
            }, duration)

            // Move to next sound, wrap around to 0 when reaching the end
            currentEggSoundIndex = (currentEggSoundIndex + 1) % eggSounds.size
        }
    }
    
    private fun toggleStartMenu() {
        Log.d("MainActivity", "Toggle start menu called")
        if (!::startMenu.isInitialized) {
            Log.d("MainActivity", "Start menu not initialized")
            return
        }
        
        if (isStartMenuVisible) {
            hideStartMenu()
        } else {
            showStartMenu()
        }
    }
    
    private fun showStartMenu() {
        hideWin7TrayFlyout()
        if (::startMenu.isInitialized) {
            startMenu.visibility = View.VISIBLE
            isStartMenuVisible = true
            MenuAnimator.show(
                startMenu, themeManager.getSelectedTheme(), MenuAnimator.Direction.UP, isStartMenu = true,
            )

            // The start menu lives outside main_background, so applyPlus95Theme's walk never
            // reaches it — tint (or reset) it here every time it opens. Passing CLASSIC_GRAY when
            // no Plus! theme is active clears any stale tint left over from a previous selection.
            if (themeManager.getSelectedTheme() is AppTheme.WindowsClassic) {
                val menuColor = themeManager.getActivePlus95()?.menuColor ?: ThemeManager.CLASSIC_GRAY
                applyPlus95MenuColor(startMenu, menuColor)
            }

            // For Windows Classic theme, keep app list invisible when opened via Start button
            val appList98 = findViewById<RelativeLayout>(R.id.start_menu_app_list_98)
            appList98?.visibility = View.INVISIBLE
            isProgramsMenuExpanded = false
            commandsAdapter?.setProgramsExpanded(false)

            // XP and the Aero themes: reset to show the command list instead of the app list
            if (!themeManager.isClassicTheme()) {
                val appListWrapper = findViewById<LinearLayout>(R.id.app_list_wrapper)
                val commandListWrapper = findViewById<LinearLayout>(R.id.command_list_wrapper)
                val allProgramsText = findViewById<TextView>(R.id.all_programs_text)
                val allProgramsArrow = findViewById<ImageView>(R.id.all_programs_arrow)

                // Reset state and UI
                isStartMenuShowingApps = false
                appListWrapper?.visibility = View.GONE
                commandListWrapper?.visibility = View.VISIBLE
                allProgramsText?.text = "All Programs"
                allProgramsArrow.rotation = 0f
            }

            // Adjust for keyboard if needed (async to avoid blocking)
            if (isKeyboardOpen) {
                adjustStartMenuForKeyboard()
            }

            scrollAppListToTop()

            // Hide context menu if visible
            if (isContextMenuVisible) {
                hideContextMenu()
            }
        }
    }
    
    fun hideStartMenu() {
        if (::startMenu.isInitialized) {
            isStartMenuVisible = false
            // Fades out under XP and Aero, goes at once under 9x. Reopening during the fade
            // cancels it, so the check only guards against a callback that outlived a reopen.
            MenuAnimator.hide(startMenu, themeManager.getSelectedTheme()) {
                if (!isStartMenuVisible) startMenu.visibility = View.GONE
            }

            // Hide context menu if visible
            if (isContextMenuVisible) {
                hideContextMenu()
            }

            // Reset app list visibility to invisible for Windows Classic theme and Programs menu state
            val appList98 = findViewById<RelativeLayout>(R.id.start_menu_app_list_98)
            appList98?.visibility = View.INVISIBLE
            isProgramsMenuExpanded = false
            commandsAdapter?.setProgramsExpanded(false)

            // Close keyboard and clear search box
            if (::searchBox.isInitialized) {
                // Hide keyboard
                val inputContext =
                    attributionContext("system")
                val imm = inputContext.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(searchBox.windowToken, 0)

                // Clear search text
                searchBox.setText("")
            }
            startMenuFolderMenu?.dismiss()
            win31MenuTracker?.close()

            // Reset keyboard state flag and restore original layout
            isKeyboardOpen = false
            originalStartMenuLayoutParams?.let { originalParams ->
                val startMenuContainer = findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.start_menu_container)
                startMenuContainer?.layoutParams = originalParams
                // The copy may be from before a rotation, and its shrink margins with it
                applyStartMenuShrink()
            }
            // Reset saved params so they get re-saved fresh next time
            originalStartMenuLayoutParams = null

            // Showing hidden apps lasts only for one opening of the menu. Rebuild both lists
            // now (while the app cache is still warm) so the next open starts clean.
            if (isShowingHiddenApps) {
                isShowingHiddenApps = false
                refreshCommandsList()
                loadInstalledApps()
            }

            // MEMORY OPTIMIZATION: Clear cached app list to release icon memory when menu closes
            // Icons will be reloaded (from cache) next time menu opens
            cachedAppList = null
        }
    }
    
    /**
     * Opens the start menu on its full app list with hidden apps included, drawn at half
     * opacity. Long pressing one of them offers "Unhide app".
     */
    private fun showStartMenuWithHiddenApps() {
        if (!::startMenu.isInitialized) {
            Log.d("MainActivity", "Start menu not initialized")
            return
        }

        isShowingHiddenApps = true
        refreshCommandsList()
        loadInstalledApps()

        // showStartMenu resets the menu to its command list, so switch to apps afterwards
        showStartMenu()
        showAppList()
    }

    /**
     * Switches the open start menu to its app list - the same state the "All Programs" /
     * "Programs" entry puts it in, minus the click.
     */
    private fun showAppList() {
        if (themeManager.isClassicTheme()) {
            val appList98 = findViewById<RelativeLayout>(R.id.start_menu_app_list_98)
            appList98?.visibility = View.VISIBLE
            isProgramsMenuExpanded = true
            commandsAdapter?.setProgramsExpanded(true)
            scrollAppListToTop()
        } else {
            isStartMenuShowingApps = true
            findViewById<LinearLayout>(R.id.app_list_wrapper)?.visibility = View.VISIBLE
            scrollAppListToTop()
            findViewById<LinearLayout>(R.id.command_list_wrapper)?.visibility = View.GONE
            findViewById<TextView>(R.id.all_programs_text)?.text = "Back to Pinned"
            findViewById<ImageView>(R.id.all_programs_arrow)?.rotation = 180f
        }
    }

    fun showStartMenuWithSearch() {
        if (::startMenu.isInitialized) {
            startMenu.visibility = View.VISIBLE
            isStartMenuVisible = true
            MenuAnimator.show(
                startMenu, themeManager.getSelectedTheme(), MenuAnimator.Direction.UP, isStartMenu = true,
            )

            // For Windows Classic theme, make app list visible when opened via swipe up
            // For Vista, keep showing command list until user starts typing
            if (themeManager.isClassicTheme()) {
                val appList98 = findViewById<RelativeLayout>(R.id.start_menu_app_list_98)
                appList98?.visibility = View.VISIBLE
                isProgramsMenuExpanded = true
                commandsAdapter?.setProgramsExpanded(true)
            } else {
                val appListWrapper = findViewById<LinearLayout>(R.id.app_list_wrapper)
                val commandListWrapper = findViewById<LinearLayout>(R.id.command_list_wrapper)
                val allProgramsText = findViewById<TextView>(R.id.all_programs_text)
                val allProgramsArrow = findViewById<ImageView>(R.id.all_programs_arrow)

                // Reset state and UI
                isStartMenuShowingApps = false
                appListWrapper?.visibility = View.GONE
                commandListWrapper?.visibility = View.VISIBLE
                allProgramsText?.text = "All Programs"
                allProgramsArrow.rotation = 0f

            }

            // Adjust for keyboard if needed
            adjustStartMenuForKeyboard()

            scrollAppListToTop()

            // Focus search box and show keyboard
            if (::searchBox.isInitialized) {
                searchBox.requestFocus()
                val inputContext =
                    attributionContext("system")
                val imm = inputContext.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(searchBox, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }

    /**
     * Puts the start menu app list back on its first app. Only records a pending position,
     * so it is cheap to call while the list is hidden; the layouts that follow honour it.
     */
    private fun scrollAppListToTop() {
        if (::appsRecyclerView.isInitialized) {
            when (val layoutManager = appsRecyclerView.layoutManager) {
                is AppListLayoutManager -> layoutManager.pinToTop()
                // The Windows 3.1 group grid starts at the top on its own
                is GridLayoutManager -> layoutManager.scrollToPositionWithOffset(0, 0)
            }
        }
    }

    private fun toggleProgramsMenu() {
        val appList98 = findViewById<RelativeLayout>(R.id.start_menu_app_list_98)

        if (appList98 != null) {
            isProgramsMenuExpanded = !isProgramsMenuExpanded
            appList98.visibility = if (isProgramsMenuExpanded) View.VISIBLE else View.INVISIBLE
            if (isProgramsMenuExpanded) scrollAppListToTop()

            // Update the adapter with the new expanded state
            commandsAdapter?.setProgramsExpanded(isProgramsMenuExpanded)
            playClickSound()
        }
    }

    private fun setupBackPressHandling() {
        // Modern back press handling for Android 13+ (API 33+)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Reset the gesture flag when back is completed

                when {
                    // Nothing gets past the default-apps wall, back included: it is up
                    // because the phone's calls and messages are arriving somewhere they
                    // cannot be answered, and backing out of it would leave them there.
                    // See enforceDefaultAppRoles.
                    defaultAppsGate != null -> {
                        Log.d("MainActivity", "Back pressed (modern): held by the default-apps wall")
                    }
                    desktopDestroyer?.onBackPressed() == true -> {
                        Log.d("MainActivity", "Back pressed (modern): handled by Desktop Destroyer")
                    }
                    wmpAppInstance?.onBackPressed() == true -> {
                        Log.d("MainActivity", "Back pressed: Media Player left the full screen")
                    }
                    isStartMenuVisible -> {
                        // If start menu is open, close it
                        Log.d("MainActivity", "Back pressed (modern): closing start menu")
                        hideStartMenu()
                    }
                    floatingWindowManager.getFrontWindow() != null -> {
                        val frontWindow = floatingWindowManager.getFrontWindow()

                        // Check if front window is Internet Explorer with navigation history
                        val ieApp = frontWindow?.internetExplorerApp as? InternetExplorerApp
                        if (ieApp != null && ieApp.canNavigateBack()) {
                            // Navigate back in browser history
                            Log.d("MainActivity", "Back pressed (modern): navigating back in IE")
                            ieApp.navigateBack()
                        } else {
                            // Check if front window is My Computer with navigation history
                            val mcApp = frontWindow?.myComputerApp as? rocks.gorjan.gokixp.apps.explorer.MyComputerApp
                            if (mcApp != null && mcApp.canNavigateBack()) {
                                // Navigate back in folder history
                                Log.d("MainActivity", "Back pressed (modern): navigating back in My Computer")
                                mcApp.navigateBackPublic()
                            } else {
                                // Close the front-most window
                                Log.d("MainActivity", "Back pressed (modern): closing front window")
                                floatingWindowManager.closeFrontWindow()
                            }
                        }
                    }
                    else -> {
                        // If start menu is closed, do nothing
                        // This prevents the home screen from closing/restarting
                        Log.d("MainActivity", "Back pressed (modern): ignored (home screen)")
                    }
                }
                Handler(Looper.getMainLooper()).postDelayed({
                    isBackGestureInProgress = false
                }, 500)

            }

            override fun handleOnBackStarted(backEvent: BackEventCompat) {
                // Mark that back gesture has started
                isBackGestureInProgress = true
                Log.d("MainActivity", "Back gesture started")
            }

            override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                // Back gesture is in progress - keep blocking touches
                // No action needed, just keep the flag set
            }

            override fun handleOnBackCancelled() {
                // User cancelled the back gesture - re-enable touches
                isBackGestureInProgress = false
                potentialBackGestureStartTime = 0L
                Log.d("MainActivity", "Back gesture cancelled")
            }
        })
    }

    private fun setupDesktopInteractions() {
        contextMenu = findViewById(R.id.context_menu)
        Log.d("MainActivity", "Found context menu: $contextMenu")

        // Initialize notification bubble
        notificationBubble = findViewById(R.id.notification_bubble)
        notificationTitle = findViewById(R.id.notification_title)
        notificationText = findViewById(R.id.notification_text)

        // Set up click listener to hide notification on tap
        notificationBubble.setOnClickListener {
            // Call the callback if it exists
            notificationTapCallback?.invoke()
            notificationTapCallback = null // Clear after use
            hideNotification()
        }

        // Set up close button to only close notification (without triggering callback)
        val closeNotificationButton = findViewById<View>(R.id.close_notification_button)
        closeNotificationButton.setOnClickListener {
            // Only hide the notification, don't call the callback
            notificationTapCallback = null // Clear callback to prevent it from being called
            hideNotification()
            // Click listener on child view consumes the event and prevents propagation to parent
        }

        // Set up gesture detector for long press and swipe down
        gestureDetector = GestureDetectorCompat(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onLongPress(e: MotionEvent) {

                if (!isBackGestureInProgress) {
                    Log.v("GOKII", "OPA1")
                    showContextMenu(e.x, e.y)
                }
            }
            
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                Log.d("MainActivity", "Single tap detected")
                hideContextMenu()
                if (::desktopWidgetManager.isInitialized && desktopWidgetManager.isEditing()) {
                    // Tapping the wallpaper is how a widget's Move / Resize is finished
                    exitDesktopWidgetEditMode()
                } else if (isStartMenuVisible) {
                    hideStartMenu()
                } else if (isTapToHideIconsEnabled()) {
                    // Tapping empty desktop space toggles icon visibility.
                    // Icons stay clickable so they can be tapped from memory.
                    toggleDesktopIconsVisibility()
                }
                return true
            }
            
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 != null) {
                    val deltaY = e2.y - e1.y
                    val deltaX = e2.x - e1.x
                    
                    Log.d("MainActivity", "Fling detected: deltaY=$deltaY, deltaX=$deltaX, startY=${e1.y}, velocityY=$velocityY")
                    
                    // Check if this is a swipe down, swipe up, or swipe right gesture from anywhere on the screen
                    val isSwipeDown = deltaY > 0 && abs(deltaY) > abs(deltaX)
                    val isSwipeUp = deltaY < 0 && abs(deltaY) > abs(deltaX)
                    val isSwipeRight = deltaX > 0 && abs(deltaX) > abs(deltaY)
                    val isSwipeLeft = deltaX < 0 && abs(deltaX) > abs(deltaY)
                    val isMinimumDistanceY = abs(deltaY) > 80 // At least 80px movement for vertical
                    val isMinimumDistanceX = abs(deltaX) > 80 // At least 80px movement for horizontal
                    val isMinimumVelocityY = abs(velocityY) > 300 // Minimum velocity for vertical
                    val isMinimumVelocityX = abs(velocityX) > 300 // Minimum velocity for horizontal
                    
                    Log.d("MainActivity", "Swipe conditions: isSwipeDown=$isSwipeDown, isSwipeUp=$isSwipeUp, isSwipeRight=$isSwipeRight, minDistY=$isMinimumDistanceY, minDistX=$isMinimumDistanceX, minVelY=$isMinimumVelocityY, minVelX=$isMinimumVelocityX")
                    
                    if (isSwipeDown && isMinimumDistanceY && isMinimumVelocityY) {
                        Log.d("MainActivity", "✅ Swipe down detected")
                        
                        // Check if start menu is open first
                        if (isStartMenuVisible) {
                            Log.d("MainActivity", "Start menu is open, closing it first")
                            hideStartMenu()
                        } else {
                            Log.d("MainActivity", "Start menu closed, expanding notification shade")
                            expandNotificationShade()
                        }
                        return true
                    } else if (isSwipeUp && isMinimumDistanceY && isMinimumVelocityY) {
                        Log.d("MainActivity", "✅ Swipe up detected, opening start menu with search focus")
                        showStartMenuWithSearch()
                        return true
                    } else if (isSwipeRight && isMinimumDistanceX && isMinimumVelocityX) {
                        Log.d("MainActivity", "✅ Swipe right detected")
                        onDesktopSwipe(rightward = true)
                        return true
                    } else if (isSwipeLeft && isMinimumDistanceX && isMinimumVelocityX) {
                        Log.d("MainActivity", "✅ Swipe left detected")
                        onDesktopSwipe(rightward = false)
                        return true
                    }
                }
                return false
            }
            
            override fun onDown(e: MotionEvent): Boolean {
                return true
            }
        })
        
        // Set touch listener on the main background
        val mainBackground = findViewById<RelativeLayout>(R.id.main_background)
        mainBackground.setOnTouchListener { _, event ->
            // Check if speech bubble should be dismissed when touching outside
            if (event.action == MotionEvent.ACTION_DOWN && ::speechBubbleView.isInitialized) {
                if (speechBubbleView.isInInputMode()) {
                    // Check if touch is outside the speech bubble
                    val location = IntArray(2)
                    speechBubbleView.getLocationOnScreen(location)
                    val bubbleX = location[0]
                    val bubbleY = location[1]
                    val bubbleWidth = speechBubbleView.width
                    val bubbleHeight = speechBubbleView.height
                    
                    val touchX = event.rawX
                    val touchY = event.rawY
                    
                    // If touch is outside the speech bubble bounds, hide it
                    if (touchX < bubbleX || touchX > bubbleX + bubbleWidth ||
                        touchY < bubbleY || touchY > bubbleY + bubbleHeight) {
                        Log.d("MainActivity", "Touch outside speech bubble - dismissing input mode")
                        
                        // Hide the soft keyboard
                        val inputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                        inputMethodManager.hideSoftInputFromWindow(speechBubbleView.windowToken, 0)
                        
                        speechBubbleView.hideSpeech()
                    }
                }
            }
            
            gestureDetector.onTouchEvent(event)
            true // Consume the event
        }
        
    }
    
    private fun setupDesktopAgent() {
        Log.d("MainActivity", "Setting up Desktop Agent...")
        
        // Create and configure ClippyView
        agentView = AgentView(this)
        Log.d("MainActivity", "AgentView created")
        
        // Create speech bubble view
        speechBubbleView = SpeechBubbleView(this)
        Log.d("MainActivity", "SpeechBubbleView created")
        
        // Set up speech request listener (when user types and clicks send). What was typed is
        // either the agent's next line, or a question for the AI - see the Desktop Agent settings.
        speechBubbleView.setOnSpeechRequestListener { message ->
            Log.d("MainActivity", "Speech requested: '$message'")
            if (AgentAiSettings.isAiMode(this)) {
                askDesktopAgentAi(message)
            } else {
                speakAsAgent(message)
            }
        }
        
        // Set up agent tap callback (shows input bubble)
        agentView.onAgentTapped = { agent, agentX, agentY, agentWidth, agentHeight ->
            if (AgentAiSettings.isAiMode(this)) {
                // Nothing prefilled: whatever is typed is the question
                val provider = AgentAiSettings.provider(this)
                speechBubbleView.showAskBubble("Ask me anything...", provider.credit, agentX, agentY, agentWidth, agentHeight)
                Log.d("MainActivity", "Agent '${agent.name}' tapped, asking ${provider.label}")
            } else {
                val defaultText = agent.getGreetingMessage(this)
                speechBubbleView.showInputBubble(defaultText, agentX, agentY, agentWidth, agentHeight)
                Log.d("MainActivity", "Agent '${agent.name}' tapped, showing input bubble with default: '$defaultText'")
            }
        }
        
        // Set up agent speaking with audio callback (updates bubble with text)
        agentView.onAgentSpeakingWithAudio = { agent, message, _, _, _, _, audioDurationMs ->
            speechBubbleView.showResponse(message)
            Log.d("MainActivity", "Agent '${agent.name}' speaking with audio (${audioDurationMs}ms): '$message'")
        }
        
        // Set up agent speaking text-only callback (fallback)
        agentView.onAgentSpeakingTextOnly = { agent, message, _, _, _, _ ->
            speechBubbleView.showResponse(message)
            Log.d("MainActivity", "Agent '${agent.name}' speaking text-only: '$message'")
        }
        
        // Set up agent long-press callback (shows context menu)
        agentView.onAgentLongPress = { agent, agentX, agentY ->
            showAgentContextMenu(agent, agentX, agentY)
        }
        
        // Create layout params without positioning rules, sized for the current agent
        val density = resources.displayMetrics.density
        val currentAgent = agentView.getCurrentAgent()
        val layoutParams = RelativeLayout.LayoutParams(
            (currentAgent.widthDp * density).toInt(),
            (currentAgent.heightDp * density).toInt()
        )
        
        Log.d("MainActivity", "Layout params set: ${layoutParams.width}x${layoutParams.height}px")
        
        // Add to desktop container (this will render over icons but under menus)
        desktopContainer.addView(agentView, layoutParams)
        
        // Add speech bubble to desktop container (higher elevation than agent)
        val speechBubbleLayoutParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )
        desktopContainer.addView(speechBubbleView, speechBubbleLayoutParams)
        
        // Set elevation to render above desktop icons but below menus
        // Context menu: 100dp, Start menu: 10dp, Taskbar: 15dp
        // 5dp puts it above desktop icons (0dp) but below all menus; whether it also clears the
        // widgets is the user's call (see applyAgentLayer)
        applyAgentLayer()
        
        // Speech bubble should be above the agent
        speechBubbleView.elevation = 6f * resources.displayMetrics.density
        
        // Restore visibility state
        agentView.visibility = if (isRoverVisible()) View.VISIBLE else View.GONE
        
        Log.d("MainActivity", "ClippyView added to desktopContainer with elevation ${agentView.elevation}dp")
        
        // Restore saved position or set default position after adding to layout
        handler.post {
            // Use the same preference system as ClippyView for consistency
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            val savedX = prefs.getSafeFloat(KEY_AGENT_X, -1f)
            val savedY = prefs.getSafeFloat(KEY_AGENT_Y, -1f)

            if (savedX >= 0 && savedY >= 0) {
                // Restore saved position using ClippyView's restore method
                agentView.restorePosition()
                Log.d("MainActivity", "Restored Agent to saved position: x=$savedX, y=$savedY")
            } else {
                // Set default position to avoid notifications bar (200px left, 300px top)
                val defaultX = 200f * resources.displayMetrics.density
                val defaultY = 300f * resources.displayMetrics.density
                agentView.x = defaultX
                agentView.y = defaultY
                // Save the default position so it persists
                agentView.savePosition()
                Log.d("MainActivity", "Set agent to default position and saved: x=$defaultX, y=$defaultY")
            }
        }
        
        // Verify it was added
        Log.d("MainActivity", "Desktop container child count: ${desktopContainer.childCount}")
        
        Log.d("MainActivity", "Rover setup completed")
    }
    
    /** Has the agent read out exactly what was typed, which is the launcher's original behaviour. */
    private fun speakAsAgent(message: String) {
        val currentAgent = agentView.getCurrentAgent()

        // Show loading bubble manually instead of using clippyView.triggerSpeech()
        speechBubbleView.showLoadingBubble(agentView.x, agentView.y, agentView.width, agentView.height)

        // Create TTS service instance and speak directly
        val ttsService = TTSService(this)
        ttsService.speakText(
            text = message,
            agent = currentAgent,
            onStart = {
                Log.d("MainActivity", "TTS started for custom message: '$message'")
            },
            onAudioReady = { audioDurationMs ->
                // Update bubble with text and set talking state
                speechBubbleView.showResponse(message)
                agentView.switchToTalkingState(audioDurationMs)
                Log.d("MainActivity", "Audio ready (${audioDurationMs}ms) for custom message")
            },
            onComplete = {
                // Return agent to waiting state
                agentView.switchToWaitingState()
                Log.d("MainActivity", "TTS completed for custom message")
            },
            onError = { exception ->
                Log.e("MainActivity", "TTS error for custom message", exception)
                // Fallback to text-only display
                speechBubbleView.showResponse(message)
                agentView.switchToTalkingState(readingTimeMs(message))
            }
        )
    }

    /**
     * Sends the typed question to the configured AI and puts the reply in the bubble, in the
     * agent's own voice if "Read response out loud" is on.
     */
    private fun askDesktopAgentAi(question: String) {
        val currentAgent = agentView.getCurrentAgent()
        speechBubbleView.showLoadingBubble(agentView.x, agentView.y, agentView.width, agentView.height)

        AgentAiService.ask(
            context = this,
            agent = currentAgent,
            question = question,
            onReply = { reply ->
                Log.d("MainActivity", "AI replied: '$reply'")
                if (AgentAiSettings.readAloud(this)) {
                    speakAsAgent(reply)
                } else {
                    speechBubbleView.showResponse(reply)
                    agentView.switchToTalkingState(readingTimeMs(reply))
                }
            },
            onError = { message ->
                Log.w("MainActivity", "AI request failed: $message")
                speechBubbleView.showResponse(message)
                agentView.switchToWaitingState()
            }
        )
    }

    /** How long a line stays on screen when there is no audio to match its length to. */
    private fun readingTimeMs(message: String): Long {
        val wordCount = message.split(" ").size
        return maxOf(((wordCount / 140.0) * 60 * 1000).toLong(), 2000L)
    }

    private fun setupDesktopWidgets() {
        desktopWidgetManager = DesktopWidgetManager(this, desktopContainer)
        desktopWidgetManager.currentPage = { currentDesktopPage }
        desktopWidgetManager.onWidgetsChanged = { scheduleDesktopPageCompaction() }
        desktopWidgetManager.onWidgetLongPress = { view, screenX, screenY ->
            showDesktopWidgetContextMenu(view, screenX, screenY)
        }
        desktopWidgetManager.onPlaceholderLongPress = { view, screenX, screenY ->
            showWidgetPlaceholderContextMenu(view, screenX, screenY)
        }
        desktopWidgetManager.restoreWidgets()
    }

    /** A restored widget that is not back yet: put it back, or give up on it. */
    private fun showWidgetPlaceholderContextMenu(view: WidgetPlaceholderView, screenX: Float, screenY: Float) {
        if (!::contextMenu.isInitialized) return
        selectedIcon?.setSelected(false)
        selectedIcon = null
        val installed = view.packageName.isNotEmpty() && AppRestore.isInstalled(this, view.packageName)
        val menuItems = listOf(
            ContextMenuItem(if (installed) "Restore Widget" else "Install App", action = {
                hideContextMenu()
                view.onTap?.invoke(view)
            }),
            ContextMenuItem("Remove", action = {
                hideContextMenu()
                playRecycleSound()
                desktopWidgetManager.removePlaceholder(view)
            })
        )
        contextMenu.showMenu(menuItems, screenX, screenY)
        isContextMenuVisible = true
        if (isStartMenuVisible) hideStartMenu()
    }

    private fun showDesktopWidgetContextMenu(view: DesktopWidgetView, screenX: Float, screenY: Float) {
        if (!::contextMenu.isInitialized) return
        selectedIcon?.setSelected(false)
        selectedIcon = null

        val menuItems = ContextMenuItems.getDesktopWidgetMenuItems(
            onMoveResize = { startDesktopWidgetEditMode(view) },
            onConfigure = if (desktopWidgetManager.canReconfigure(view)) {
                { hideContextMenu(); desktopWidgetManager.reconfigure(view) }
            } else null,
            transparency = MenuStepper(
                onDecrease = { desktopWidgetManager.changeOpacity(view, DesktopWidgetManager.OPACITY_STEP) },
                onIncrease = { desktopWidgetManager.changeOpacity(view, -DesktopWidgetManager.OPACITY_STEP) },
            ),
            onRemove = {
                hideContextMenu()
                playRecycleSound()
                desktopWidgetManager.removeWidget(view)
            }
        )
        contextMenu.showMenu(menuItems, screenX, screenY)
        isContextMenuVisible = true
        if (isStartMenuVisible) hideStartMenu()
    }

    // Like an icon's "Move Icon": only one thing on the desktop is ever being moved
    private fun startDesktopWidgetEditMode(view: DesktopWidgetView) {
        selectedIcon?.setSelected(false)
        selectedIcon = null
        exitIconMoveMode()
        exitQuickGlanceMoveMode()
        hideContextMenu()
        desktopWidgetManager.setEditing(view)
    }

    private fun exitDesktopWidgetEditMode() {
        if (::desktopWidgetManager.isInitialized) desktopWidgetManager.exitEditMode()
    }

    /** The "Add Widget" window, opened from the desktop's context menu at ([x], [y]). */
    private fun showAddWidgetDialog(x: Float, y: Float) {
        hideContextMenu()
        setCursorBusy()
        // Listing every app's widgets takes a moment; let the busy cursor draw first
        Handler(Looper.getMainLooper()).post {
            val windowsDialog = createThemedWindowsDialog()
            windowsDialog.setTitle("Add Widget")

            val picker = WidgetPickerView(
                context = this,
                providers = desktopWidgetManager.availableProviders(),
                appLabel = { desktopWidgetManager.appLabel(it) },
                font = getThemePrimaryFont(),
                onPicked = { info ->
                    playClickSound()
                    floatingWindowManager.removeWindow(windowsDialog)
                    desktopWidgetManager.addWidget(info, x, y)
                }
            )
            windowsDialog.setContentView(picker)
            windowsDialog.setWindowSize(320, 440)
            windowsDialog.setContextMenuView(contextMenu)
            floatingWindowManager.showWindow(windowsDialog)
            setCursorNormal()
        }
    }

    @Deprecated("Widget configuration screens can only be started through AppWidgetHost, which reports here")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (::desktopWidgetManager.isInitialized) {
            desktopWidgetManager.handleActivityResult(requestCode, resultCode)
        }
    }

    private fun setupQuickGlanceWidget() {
        Log.d("MainActivity", "Setting up Quick Glance widget...")
        
        // Create and configure QuickGlanceWidget
        quickGlanceWidget = QuickGlanceWidget(this)
        Log.d("MainActivity", "QuickGlanceWidget created")

        // Set initial theme font based on current theme
        quickGlanceWidget.setThemeFont(themeManager.isClassicTheme())
        Log.d("MainActivity", "QuickGlanceWidget initial theme font set for: ${themeManager.getSelectedTheme()}")
        
        // Create layout params - the widget measures its own width (see QuickGlanceWidget.onMeasure)
        val layoutParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )
        
        // Add to desktop container (this will render over icons but under menus)
        desktopContainer.addView(quickGlanceWidget, layoutParams)
        
        // Set elevation to render above desktop icons but below menus (same as rover)
        quickGlanceWidget.elevation = 5f * resources.displayMetrics.density
        
        Log.d("MainActivity", "QuickGlanceWidget added to desktopContainer with elevation ${quickGlanceWidget.elevation}dp")
        
        // Restore saved position or set default position after adding to layout
        handler.post {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            val savedX = prefs.getSafeFloat(KEY_WIDGET_X, -1f)
            val savedY = prefs.getSafeFloat(KEY_WIDGET_Y, -1f)
            
            if (savedX >= 0 && savedY >= 0) {
                // Restore saved position
                quickGlanceWidget.restorePosition()
                Log.d("MainActivity", "Restored Quick Glance widget to saved position: x=$savedX, y=$savedY")
            } else {
                // Set default position (top-left area) only if no saved position
                val defaultX = 50 * resources.displayMetrics.density
                val defaultY = 100 * resources.displayMetrics.density
                quickGlanceWidget.x = defaultX
                quickGlanceWidget.y = defaultY
                Log.d("MainActivity", "Set Quick Glance widget to default position: x=$defaultX, y=$defaultY")
            }
            
            // Initialize data manager after positioning is set
            quickGlanceWidget.initializeDataManager()
            
            // Set permission request callback
            quickGlanceWidget.setPermissionRequestCallback {
                requestCalendarPermission()
            }
            
            // Set context menu callback
            quickGlanceWidget.setContextMenuCallback { screenX, screenY ->
                showQuickGlanceContextMenu(screenX, screenY)
            }
            
            // Set initial visibility based on saved preference
            quickGlanceWidget.visibility = if (isQuickGlanceVisible()) View.VISIBLE else View.GONE
        }
        
        Log.d("MainActivity", "Quick Glance widget setup completed")
    }
    
    private fun requestCalendarPermission() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_CALENDAR) 
            != PackageManager.PERMISSION_GRANTED) {
            
            Log.d("MainActivity", "Requesting calendar permission")
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.READ_CALENDAR),
                CALENDAR_PERMISSION_REQUEST_CODE
            )
        } else {
            Log.d("MainActivity", "Calendar permission already granted")
        }
    }
    
    /**
     * Asks, once per install, for what the shell needs from the start: location for the
     * taskbar's weather and air quality, and (Android 13+) notifications. In one request,
     * since Android drops a second one made while the first is still on screen.
     *
     * "Once" is per install: a restore takes the flags back off (see AppRestore), because a
     * permission belongs to the phone it was granted on and a new phone has to be asked.
     */
    private fun requestStartupPermissionsIfNeeded() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val toAsk = mutableListOf<String>()

        if (!hasLocationPermission() && !prefs.getBoolean(KEY_LOCATION_PERMISSION_REQUESTED, false)) {
            toAsk += android.Manifest.permission.ACCESS_FINE_LOCATION
            toAsk += android.Manifest.permission.ACCESS_COARSE_LOCATION
        }
        prefs.edit { putBoolean(KEY_LOCATION_PERMISSION_REQUESTED, true) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!prefs.getBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, false) &&
                ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                toAsk += android.Manifest.permission.POST_NOTIFICATIONS
            }
            prefs.edit { putBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, true) }
        }

        if (toAsk.isEmpty()) return
        Log.d("MainActivity", "Asking for startup permissions: $toAsk")
        ActivityCompat.requestPermissions(this, toAsk.toTypedArray(), STARTUP_PERMISSIONS_REQUEST_CODE)
    }

    private fun hasLocationPermission(): Boolean =
        checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Asks for location from a tap on the weather or air quality while it is missing. */
    private fun requestLocationPermission() {
        requestPermissions(
            arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION),
            LOCATION_PERMISSION_REQUEST_CODE
        )
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // For Android 11+, check MANAGE_EXTERNAL_STORAGE
            android.os.Environment.isExternalStorageManager()
        } else {
            // For older versions, check READ_EXTERNAL_STORAGE
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // For Android 11+, request MANAGE_EXTERNAL_STORAGE via settings
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            } catch (e: Exception) {
                // Fallback to general storage settings
                val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                startActivity(intent)
            }
        } else {
            // For older versions, request READ_EXTERNAL_STORAGE
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE),
                STORAGE_PERMISSION_REQUEST_CODE
            )
        }
    }

    private fun showContextMenu(x: Float, y: Float) {
        Log.d("MainActivity", "showContextMenu called")
        Helpers.performHapticFeedback(this)
        
        // Clear any previously selected icon
        selectedIcon?.setSelected(false)
        selectedIcon = null
        
        if (::contextMenu.isInitialized) {

            // Create desktop context menu items
            val menuItems = ContextMenuItems.getDesktopMenuItems(
                onRefresh = {
                    refreshEverything()
                },
                onChangeWallpaper = { createAndShowWallpaperDialog() },
                onOpenInternetExplorer = { showInternetExplorerDialog() },
                onNewFolder = { createNewFolder(x, y) },
                onAddWidget = { showAddWidgetDialog(x, y) }
            )
            
            // Show the menu
            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true
            
            // Hide start menu if visible
            if (isStartMenuVisible) {
                hideStartMenu()
            }
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }

    private fun refreshEverything(){
        refreshDesktopIcons()
        refreshAppListManually()
        refreshWidgetData()
        checkForUpdates()
        Handler(Looper.getMainLooper()).postDelayed({
            playStartupSound()
        }, 1000)
    }

    private fun refreshWidgetData(){
        handleWeatherTempRefresh()

        // Also refresh the QuickGlanceWidget to update its weather display
        if (::quickGlanceWidget.isInitialized) {
            quickGlanceWidget.refreshData()
        }

        val currentState = quickGlanceWidget.isShowCalendarEventsEnabled()
        quickGlanceWidget.setShowCalendarEvents(!currentState)
        quickGlanceWidget.setShowCalendarEvents(currentState)
    }

    fun hideContextMenu() {
        if (::contextMenu.isInitialized) {
            contextMenu.hideMenu()
            isContextMenuVisible = false
        }
        
        // Clear any selected icon
        selectedIcon?.setSelected(false)
        selectedIcon = null
        
        // Recycle bin move mode is now handled by the same system as regular icons
    }
    
    private fun toggleDesktopIconsVisibility() {
        areDesktopIconsHidden = !areDesktopIconsHidden
        // Vista and 7 fade; XP and 9x (Classic) toggle instantly.
        val duration = if (themeManager.isAeroTheme()) 150L else 0L
        desktopIconViews.forEach { iconView ->
            if (areDesktopIconsHidden) {
                // Fade out, then fully hide (INVISIBLE) so hidden icons can't be tapped.
                iconView.animate()
                    .alpha(0f)
                    .setDuration(duration)
                    .withEndAction { iconView.visibility = View.INVISIBLE }
                    .start()
            } else {
                // Make visible (and tappable) again, then fade in.
                iconView.visibility = View.VISIBLE
                iconView.animate()
                    .alpha(1f)
                    .setDuration(duration)
                    .start()
            }
        }
    }

    private fun showStartMenuAppContextMenu(appInfo: AppInfo, x: Float, y: Float) {
        Log.d("MainActivity", "showStartMenuAppContextMenu called for ${appInfo.name}")
        Helpers.performHapticFeedback(this)
        
        // Clear any previously selected icon
        selectedIcon?.setSelected(false)
        selectedIcon = null

        if (::contextMenu.isInitialized && appInfo.isPrivate) {
            val menuItems = ContextMenuItems.getPrivateSpaceAppMenuItems(
                onOpen = {
                    PrivateSpace.launch(this, appInfo)
                    hideStartMenu()
                },
                onProperties = {
                    PrivateSpace.openAppDetails(this, appInfo)
                    hideStartMenu()
                },
                onLock = { setPrivateSpaceLocked(true) }
            )
            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true
            return
        }

        if (::contextMenu.isInitialized) {
            // Check if this is a system app
            val isSystemApp = isSystemApp(appInfo.packageName)

            // Create start menu app context menu items
            val isPinned = isAppPinned(appInfo.packageName)
            val isHidden = isAppHidden(appInfo.packageName)
            val menuItems = ContextMenuItems.getStartMenuAppMenuItems(
                onCreateShortcut = {
                    createDesktopShortcut(appInfo)
                    hideStartMenu()
                },
                onUninstall = {
                    uninstallApp(appInfo)
                },
                onProperties = {
                    openAppInfo(appInfo.packageName)
                    hideStartMenu()
                },
                onPinToggle = {
                    togglePinnedApp(appInfo.packageName)
                    // Immediate UI updates for unpinning or instant feedback
                    refreshCommandsList()
                    // Refresh apps list with slight delay to allow context menu to close first
                    Handler(Looper.getMainLooper()).postDelayed({
                        loadInstalledApps()
                    }, 50) // Small delay for better UX
                    // Keep start menu open for easier bulk pinning/unpinning
                },
                isPinned = isPinned,
                taskbarPin = taskbarPinItemFor(appInfo.packageName),
                onSetSwipeRightApp = {
                    setSwipeRightApp(appInfo)
                    hideStartMenu()
                },
                onSetWeatherApp = {
                    setWeatherApp(appInfo)
                    hideStartMenu()
                },
                onChangeIcon = {
                    // Create a temporary desktop icon for the selection dialog
                    val tempIcon = DesktopIcon(
                        name = appInfo.name,
                        packageName = appInfo.packageName,
                        icon = appInfo.icon,
                        x = 0f,
                        y = 0f
                    )
                    val tempIconView = DesktopIconView(this).apply {
                        setDesktopIcon(tempIcon)
                    }
                    showIconSelectionDialog(tempIconView)
                    hideStartMenu()
                },
                onHideToggle = {
                    toggleHiddenApp(appInfo.packageName)
                    // Same refresh dance as pinning: commands immediately, apps just after the
                    // context menu has closed. The menu stays open so several apps can be
                    // hidden in a row.
                    refreshCommandsList()
                    Handler(Looper.getMainLooper()).postDelayed({
                        loadInstalledApps()
                    }, 50)
                },
                isHidden = isHidden,
                isSystemApp = isSystemApp
            )
            
            // Show the menu
            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }
    
    private fun showPrivateSpaceContextMenu(header: PrivateSpaceHeader, x: Float, y: Float) {
        if (!::contextMenu.isInitialized) return
        Helpers.performHapticFeedback(this)
        val menuItems = ContextMenuItems.getPrivateSpaceMenuItems(
            isLocked = header.isLocked,
            onToggleLock = { setPrivateSpaceLocked(!header.isLocked) },
            onSettings = {
                PrivateSpace.openSettings(this)
                hideStartMenu()
            }
        )
        contextMenu.showMenu(menuItems, x, y)
        isContextMenuVisible = true
    }

    /**
     * Unlocking hands over to the system's credential prompt; either way the list catches up
     * when the profile broadcast lands (see [setupPrivateSpaceReceiver]), not here.
     */
    private fun setPrivateSpaceLocked(locked: Boolean) {
        val user = PrivateSpace.profile(this) ?: return
        PrivateSpace.setLocked(this, user, locked)
    }

    fun showDesktopIconContextMenu(iconView: DesktopIconView, x: Float, y: Float) {
        Log.v("GOKII", "OPA2")

        if(isBackGestureInProgress){
            Log.v("GOKII", "OPA2 BLOCKED")
            return
        }
        Log.d("MainActivity", "showDesktopIconContextMenu called")
        Helpers.performHapticFeedback(this)        
        // Clear any previously selected icon or icon in move mode
        selectedIcon?.setSelected(false)
        if (iconInMoveMode != null) {
            exitIconMoveMode()
        }
        
        // Set this icon as selected
        selectedIcon = iconView
        iconView.setSelected(true)
        
        if (::contextMenu.isInitialized) {
            val icon = iconView.getDesktopIcon()

            // Check if this is a system app
            val isSystemApp = icon?.let { isSystemApp(it.packageName) } ?: false
            val isUrlShortcut = icon?.type == IconType.URL_SHORTCUT

            // Create desktop icon context menu items
            val menuItems = ContextMenuItems.getDesktopIconMenuItems(
                onOpen = {
                    icon?.let { desktopIcon ->
                        try {
                            if (desktopIcon.type == IconType.URL_SHORTCUT) {
                                openUrlShortcut(desktopIcon.targetUrl)
                            } else if (isSystemApp(desktopIcon.packageName)) {
                                launchSystemApp(desktopIcon.packageName)
                            } else {
                                AppRestore.launchOrInstall(this, desktopIcon.packageName)
                            }
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Error launching app: ${desktopIcon.packageName}", e)
                        }
                    }
                },
                onMoveIcon = {
                    startIconMoveMode(iconView)
                },
                onChangeIcon = {
                    showIconSelectionDialog(iconView)
                },
                onDelete = {
                    deleteDesktopIcon(iconView)
                },
                onRename = {
                    showDesktopIconRenameDialog(iconView)
                },
                onProperties = {
                    icon?.let { desktopIcon ->
                        openAppInfo(desktopIcon.packageName)
                    }
                },
                onSetSwipeRightApp = {
                    icon?.let { desktopIcon ->
                        // Create AppInfo from DesktopIcon
                        val appInfo = AppInfo(
                            name = desktopIcon.name,
                            packageName = desktopIcon.packageName,
                            icon = desktopIcon.icon
                        )
                        setSwipeRightApp(appInfo)
                    }
                },
                onSetWeatherApp = {
                    icon?.let { desktopIcon ->
                        // Create AppInfo from DesktopIcon
                        val appInfo = AppInfo(
                            name = desktopIcon.name,
                            packageName = desktopIcon.packageName,
                            icon = desktopIcon.icon
                        )
                        setWeatherApp(appInfo)
                    }
                },
                isSystemApp = isSystemApp,
                isUrlShortcut = isUrlShortcut,
                taskbarPin = icon?.takeIf { it.type == IconType.APP }?.let { taskbarPinItemFor(it.packageName) }
            )
            
            // Show the menu
            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true
            
            // Hide start menu if visible
            if (isStartMenuVisible) {
                hideStartMenu()
            }
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }
    
    fun showRecycleBinContextMenu(recycleBinView: RecycleBinView, x: Float, y: Float) {
        Log.d("MainActivity", "showRecycleBinContextMenu called")
        Helpers.performHapticFeedback(this)

        // Clear any previously selected icon or icon in move mode
        selectedIcon?.setSelected(false)
        if (iconInMoveMode != null) {
            exitIconMoveMode()
        }

        // Set this icon as selected
        selectedIcon = recycleBinView
        recycleBinView.setSelected(true)

        if (::contextMenu.isInitialized) {
            // Create recycle bin context menu items
            val menuItems = ContextMenuItems.getRecycleBinMenuItems(
                onEmptyRecycleBin = {
                    playRecycleSound()
                },
                onMoveRecycleBin = {
                    startIconMoveMode(recycleBinView)
                },
                onHideRecycleBin = {
                    toggleRecycleBin() // Hide the recycle bin
                }
            )

            // Set up context menu click handler
            contextMenu.setOnItemClickListener {
                // Context menu will hide automatically
            }

            // Show the menu
            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }

    fun showFolderContextMenu(folderView: FolderView, x: Float, y: Float) {
        if (isBackGestureInProgress) return

        Log.d("MainActivity", "showFolderContextMenu called")
        Helpers.performHapticFeedback(this)

        // Clear any previously selected icon or icon in move mode
        selectedIcon?.setSelected(false)
        if (iconInMoveMode != null) {
            exitIconMoveMode()
        }

        // Set this folder as selected
        selectedIcon = folderView
        folderView.setSelected(true)

        if (::contextMenu.isInitialized) {
            // Create folder context menu items
            val menuItems = ContextMenuItems.getFolderMenuItems(
                onMove = {
                    startIconMoveMode(folderView)
                },
                onRename = {
                    showFolderRenameDialog(folderView)
                },
                onDelete = {
                    deleteDesktopIcon(folderView)
                },
                onChangeIcon = {
                    showIconSelectionDialog(folderView)
                }
            )

            // Show the menu
            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }

    fun showMyComputerContextMenu(myComputerView: rocks.gorjan.gokixp.apps.explorer.MyComputerView, x: Float, y: Float) {
        Log.d("MainActivity", "showMyComputerContextMenu called")
        Helpers.performHapticFeedback(this)

        // Clear any previously selected icon or icon in move mode
        selectedIcon?.setSelected(false)
        if (iconInMoveMode != null) {
            exitIconMoveMode()
        }

        // Set this icon as selected
        selectedIcon = myComputerView
        myComputerView.setSelected(true)

        if (::contextMenu.isInitialized) {
            // Create My Computer context menu items: Open, separator, Move Icon, Properties
            val menuItems = ContextMenuItems.getMyComputerMenuItems(
                onOpen = {
                    openMyComputer(myComputerView)
                },
                onMove = {
                    startIconMoveMode(myComputerView)
                },
                onHideMyComputer = {
                    toggleMyComputer() // Hide My Computer
                },
                onProperties = {
                    createAndShowWallpaperDialog("settings")
                }
            )

            // Show the menu
            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }

    fun showBriefcaseContextMenu(briefcaseView: rocks.gorjan.gokixp.apps.briefcase.BriefcaseView, x: Float, y: Float) {
        Helpers.performHapticFeedback(this)

        selectedIcon?.setSelected(false)
        if (iconInMoveMode != null) {
            exitIconMoveMode()
        }

        selectedIcon = briefcaseView
        briefcaseView.setSelected(true)

        if (::contextMenu.isInitialized) {
            val menuItems = ContextMenuItems.getBriefcaseMenuItems(
                onOpen = {
                    openBriefcase(briefcaseView)
                },
                onUpdateAll = {
                    // The same round the folder's own Update All runs, from the desktop.
                    setCursorBusy()
                    briefcase.sync(force = true) { setCursorNormal() }
                },
                onMove = {
                    startIconMoveMode(briefcaseView)
                },
                onHideBriefcase = {
                    toggleBriefcase()
                }
            )

            contextMenu.showMenu(menuItems, x, y)
            isContextMenuVisible = true
        } else {
            Log.d("MainActivity", "Context menu not initialized")
        }
    }

    private fun showFolderIconContextMenu(iconView: DesktopIconView, icon: DesktopIcon, parentDialog: WindowsDialog, touchX: Float, touchY: Float) {
        Log.d("MainActivity", "showFolderIconContextMenu called for ${icon.name}")
        Helpers.performHapticFeedback(this)

        // Clear any previously selected icon or icon in move mode
        selectedIcon?.setSelected(false)
        if (iconInMoveMode != null) {
            exitIconMoveMode()
        }

        // Set this icon as selected (shows blue highlight)
        selectedIcon = iconView
        iconView.setSelected(true)

        // Use the dialog's context menu (shared with MainActivity)
        if (::contextMenu.isInitialized) {
            // Create context menu items for icons inside folders (no "Move Icon" option)
            val menuItems = if (icon.type == IconType.FOLDER) {
                // For folders inside folders
                ContextMenuItems.getFolderMenuItems(
                    onMove = {
                        // Remove from current folder and put on desktop at first available grid position
                        icon.parentFolderId = null
                        // Onto the desktop being shown, in its first free cell
                        placeOnDesktopPage(icon, currentDesktopPage)

                        // Find first available grid slot and set position
                        val firstAvailablePosition = findFirstAvailableGridSlot()
                        if (firstAvailablePosition != null) {
                            val (newX, newY) = getGridCoordinates(firstAvailablePosition.first, firstAvailablePosition.second)
                            icon.x = newX
                            icon.y = newY
                        } else {
                            // Fallback to default position if no grid slots available
                            icon.x = 100f
                            icon.y = 100f
                        }

                        hideContextMenu()
                        saveDesktopIcons()
                        // Close the parent folder window and reload desktop
                        floatingWindowManager.removeWindow(parentDialog)
                        refreshDesktopIcons()
                    },
                    onRename = {
                        showFolderIconRenameDialog(icon, parentDialog)
                    },
                    onDelete = {
                        hideContextMenu()
                        deleteFolderIcon(icon, parentDialog)
                    },
                    onChangeIcon = {
                        hideContextMenu()
                        // Change icon not supported for folders inside folders yet
                        showNotification("Change Icon", "Not available for items in folders")
                    }
                )
            } else {
                // For regular apps inside folders
                // Check if this is a system app
                val isSystemApp = isSystemApp(icon.packageName)

                ContextMenuItems.getFolderAppMenuItems(
                    onOpen = {
                        hideContextMenu()
                        try {
                            // Check if this is a system app
                            if (isSystemApp(icon.packageName)) {
                                launchSystemApp(icon.packageName)
                            } else {
                                AppRestore.launchOrInstall(this, icon.packageName)
                            }

                        } catch (e: Exception) {
                            Log.e("MainActivity", "Error launching app: ${icon.packageName}", e)
                        }
                    },
                    onMoveToDesktop = {
                        // Remove from folder and place at first available grid position
                        icon.parentFolderId = null
                        // Onto the desktop being shown, in its first free cell
                        placeOnDesktopPage(icon, currentDesktopPage)

                        // Find first available grid slot and set position
                        val firstAvailablePosition = findFirstAvailableGridSlot()
                        if (firstAvailablePosition != null) {
                            val (newX, newY) = getGridCoordinates(firstAvailablePosition.first, firstAvailablePosition.second)
                            icon.x = newX
                            icon.y = newY
                        } else {
                            // Fallback to default position if no grid slots available
                            icon.x = 100f
                            icon.y = 100f
                        }

                        hideContextMenu()
                        saveDesktopIcons()
                        // Close the parent folder window and reload desktop
                        floatingWindowManager.removeWindow(parentDialog)
                        refreshDesktopIcons()
                    },
                    onChangeIcon = {
                        showFolderIconSelectionDialog(icon, parentDialog)
                    },
                    onDelete = {
                        hideContextMenu()
                        deleteFolderIcon(icon, parentDialog)
                    },
                    onRename = {
                        showFolderIconRenameDialog(icon, parentDialog)
                    },
                    onProperties = {
                        hideContextMenu()
                        openAppInfo(icon.packageName)
                    },
                    onSetSwipeRightApp = {
                        hideContextMenu()
                        // Create AppInfo from DesktopIcon
                        val appInfo = AppInfo(
                            name = icon.name,
                            packageName = icon.packageName,
                            icon = icon.icon
                        )
                        setSwipeRightApp(appInfo)
                    },
                    onSetWeatherApp = {
                        hideContextMenu()
                        // Create AppInfo from DesktopIcon
                        val appInfo = AppInfo(
                            name = icon.name,
                            packageName = icon.packageName,
                            icon = icon.icon
                        )
                        setWeatherApp(appInfo)
                    },
                    isSystemApp = isSystemApp
                )
            }

            // Convert screen touch coordinates to dialog-relative coordinates
            val overlayLocation = IntArray(2)
            parentDialog.getLocationOnScreen(overlayLocation)

            // Calculate position relative to the dialog's overlay
            val x = touchX - overlayLocation[0]
            val y = touchY - overlayLocation[1]

            // Show the menu using the dialog's helper method
            parentDialog.showContextMenu(menuItems, x, y)
            isContextMenuVisible = true
        } else {
            Log.d("MainActivity", "Dialog context menu not initialized")
        }
    }

    private fun showFolderIconRenameDialog(icon: DesktopIcon, parentDialog: WindowsDialog) {
        val currentName = getCustomOrOriginalName(icon.packageName, icon.name)
        val hintText = if (icon.type == IconType.FOLDER) "Folder name" else "Icon name"

        showRenameDialog(
            title = "Rename",
            initialText = currentName,
            hint = hintText
        ) { newName ->
            if (icon.type == IconType.FOLDER) {
                // Update folder name directly in desktopIcon
                val iconIndex = desktopIcons.indexOfFirst { it.id == icon.id }
                if (iconIndex >= 0) {
                    val updatedIcon = icon.copy(name = newName)
                    desktopIcons[iconIndex] = updatedIcon
                }
            } else {
                // Save custom name for app
                customNameMappings[icon.packageName] = newName
                saveCustomNameMappings()
            }

            // Save and reload
            saveDesktopIcons()
            floatingWindowManager.removeWindow(parentDialog)
            // Re-open the folder to show updated name
            val folderView = desktopIconViews.find {
                (it as? FolderView)?.getDesktopIcon()?.id == icon.parentFolderId
            } as? FolderView
            if (folderView != null) {
                showFolderWindow(folderView)
            }
        }
    }

    private fun showFolderIconSelectionDialog(icon: DesktopIcon, parentDialog: WindowsDialog) {
        showIconSelectionDialog(iconView = null, folderIcon = icon, folderDialog = parentDialog)
    }

    private fun deleteFolderIcon(icon: DesktopIcon, parentDialog: WindowsDialog) {
        playRecycleSound()

        // If it's a folder, delete all icons inside it recursively
        if (icon.type == IconType.FOLDER) {
            deleteFolderAndContents(icon.id)
        } else {
            // Remove the icon
            desktopIcons.removeAll { it.id == icon.id }
        }

        saveDesktopIcons()

        // Refresh the folder GridLayout to reflect the deletion
        refreshFolderGridLayout(parentDialog)

    }

    private fun refreshFolderGridLayout(parentDialog: WindowsDialog) {
        Log.d("MainActivity", "refreshFolderGridLayout called")

        // Get the content view from the dialog
        val contentArea = parentDialog.getContentArea()
        if (contentArea.isEmpty()) {
            Log.e("MainActivity", "Content area has no children")
            return
        }

        val contentView = contentArea.getChildAt(0)

        // Find the GridView directly using R.id
        val folderIconsGrid = contentView.findViewById<android.widget.GridView>(R.id.folder_icons_grid)

        if (folderIconsGrid == null) {
            Log.e("MainActivity", "Could not find folder_icons_grid")
            return
        }

        Log.d("MainActivity", "Found GridView")

        // Get the theme
        val isWindows98 = themeManager.isClassicTheme()

        // Get folder ID from the dialog's windowIdentifier (format: "folder:folderId")
        val windowId = parentDialog.windowIdentifier
        if (windowId == null || !windowId.startsWith("folder:")) {
            Log.e("MainActivity", "Invalid or missing window identifier: $windowId")
            return
        }

        val folderId = windowId.removePrefix("folder:")
        Log.d("MainActivity", "Refreshing folder with ID: $folderId")

        // Find the folder icon by ID (more reliable than name matching)
        val folderIcon = desktopIcons.firstOrNull {
            it.type == IconType.FOLDER && it.id == folderId
        }

        if (folderIcon == null) {
            Log.e("MainActivity", "Could not find folder icon for ID: $folderId")
            return
        }

        // Get all icons that belong to this folder
        val iconsInFolder = desktopIcons
            .filter { it.parentFolderId == folderIcon.id }
            .sortedBy { getCustomOrOriginalName(it.packageName, it.name).lowercase() }

        Log.d("MainActivity", "Found ${iconsInFolder.size} icons in folder")

        // Create and set new adapter
        val adapter = FolderIconAdapter(
            this,
            iconsInFolder,
            isWindows98,
            onIconClick = { icon, iconView ->
                when (icon.type) {
                    IconType.APP -> {
                        try {
                            if (isSystemApp(icon.packageName)) {
                                launchSystemApp(icon.packageName)
                            } else {
                                AppRestore.launchOrInstall(this, icon.packageName)
                            }
                            // Close the folder window after launching the app
                            parentDialog.closeWindow()
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Error launching app: ${icon.packageName}", e)
                        }
                    }
                    IconType.FOLDER -> {
                        showFolderWindow(iconView as FolderView)
                    }
                    IconType.URL_SHORTCUT -> {
                        openUrlShortcut(icon.targetUrl)
                    }
                    else -> {}
                }
            },
            onIconLongClick = { icon, iconView, touchX, touchY ->
                showFolderIconContextMenu(iconView, icon, parentDialog, touchX, touchY)
                true
            }
        )

        // Ensure we're on the UI thread and refresh the GridView
        runOnUiThread {
            folderIconsGrid.adapter = adapter

            // Force the GridView to refresh its views
            adapter.notifyDataSetChanged()
            folderIconsGrid.invalidateViews()
            folderIconsGrid.requestLayout()

            // Update item count
            updateFolderItemCount(contentView, iconsInFolder.size)

            Log.d("MainActivity", "GridView refresh complete - ${iconsInFolder.size} icons")
        }
    }

    private fun updateFolderItemCount(contentView: View, count: Int) {
        val itemCountTextView = contentView.findViewById<TextView>(R.id.explorer_number_of_items)
        if (itemCountTextView != null) {
            val itemText = if (count == 1) "1 item" else "$count items"
            itemCountTextView.text = itemText
            Log.d("MainActivity", "Updated folder item count: $itemText")
        } else {
            Log.w("MainActivity", "Could not find explorer_number_of_items TextView")
        }
    }

    private fun deleteFolderAndContents(folderId: String) {
        val folder = desktopIcons.firstOrNull { it.id == folderId } ?: return
        // Through the shared collector, so every route that deletes a folder removes one
        // identical set of rows.
        val doomed = iconIdsWithContents(folder)
        Log.d("MainActivity", "Deleting folder $folderId and its ${doomed.size - 1} contents")
        removeIcons(doomed)
    }

    private fun playRecycleSound() {
        playSound(if (themeManager.isWin7Theme()) R.raw.recycle_win7 else R.raw.recycle)
    }
    
    

    private fun startIconMoveMode(iconView: DesktopIconView) {
        // Clear any previously selected icon (from context menu)
        selectedIcon?.setSelected(false)
        selectedIcon = null
        exitQuickGlanceMoveMode()
        exitDesktopWidgetEditMode()
        
        iconInMoveMode = iconView
        iconView.setSelected(true) // Use blue background selection effect
        iconView.setMoveMode(true)
        hideContextMenu()
    }
    
    fun exitIconMoveMode() {
        iconInMoveMode?.let { iconView ->
            iconView.setSelected(false) // Remove blue background selection effect
            iconView.setMoveMode(false)
        }
        iconInMoveMode = null
    }

    // Quick Glance moves like an icon, minus the grid: the widget holds its own move mode
    // and leaves it on drop. Only one thing is ever in move mode at a time.
    private fun startQuickGlanceMoveMode() {
        selectedIcon?.setSelected(false)
        selectedIcon = null
        exitIconMoveMode()
        exitDesktopWidgetEditMode()
        hideContextMenu()
        quickGlanceWidget.setMoveMode(true)
    }

    private fun exitQuickGlanceMoveMode() {
        if (::quickGlanceWidget.isInitialized) {
            quickGlanceWidget.setMoveMode(false)
        }
    }
    
    private fun showIconSelectionDialog(
        iconView: DesktopIconView? = null,
        folderIcon: DesktopIcon? = null,
        folderDialog: WindowsDialog? = null,
        explorerFolder: File? = null,
        onExplorerFolderChanged: (() -> Unit)? = null
    ) {
        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.setTitle("Change Icon")

        // Create and set the content with theme-appropriate layout
        val selectedTheme = themeManager.getSelectedTheme()
        val contentLayoutResId = when (selectedTheme) {
            AppTheme.WindowsClassic, AppTheme.Windows31 -> R.layout.icon_selection_content
            AppTheme.WindowsVista, AppTheme.Windows7 -> R.layout.icon_selection_content_vista
            AppTheme.WindowsXP -> R.layout.icon_selection_content_xp
        }
        val contentView = layoutInflater.inflate(contentLayoutResId, null)
        windowsDialog.setContentView(contentView)

        val recyclerView = contentView.findViewById<RecyclerView>(R.id.icons_recycler_view)
        val iconTypeButtons = contentView.findViewById<LinearLayout>(R.id.icon_type_buttons)
        val iconSetSpinner = contentView.findViewById<android.widget.Spinner>(R.id.icon_set_spinner)
        val browseRow = contentView.findViewById<LinearLayout>(R.id.browse_icon_row)
        val btnBrowseIcon = contentView.findViewById<TextView>(R.id.btn_browse_icon)
        btnBrowseIcon.setBackgroundResource(getButtonBackgroundForCurrentTheme())

        // Show icon type buttons for desktop icon selection
        iconTypeButtons.visibility = View.VISIBLE

        // Set up window control handlers
        windowsDialog.setOnMinimizeListener {
            // Window is already minimized by minimize() method
        }

        windowsDialog.setOnMaximizeListener {
            // Do nothing for now
        }

        // Set up grid layout (4 columns)
        recyclerView.layoutManager = GridLayoutManager(this, 4)

        // Create initial adapter with default icon only
        val initialIcons = mutableListOf<CustomIconItem>()

        // Determine which icon we're working with
        val desktopIcon = iconView?.getDesktopIcon() ?: folderIcon

        // Add default icon immediately
        if (explorerFolder != null) {
            ContextCompat.getDrawable(this, themeManager.getFolderIconRes(selectedTheme))?.let { folderDefault ->
                initialIcons.add(CustomIconItem(
                    name = "Default",
                    drawable = createSquareDrawable(folderDefault),
                    isDefault = true,
                    filePath = "default"
                ))
            }
        }
        desktopIcon?.let { icon ->
            val defaultIcon = loadAppIcon(icon.packageName)
            if (defaultIcon != null) {
                val processedIcon = createSquareDrawable(defaultIcon)
                initialIcons.add(CustomIconItem(
                    name = "Default",
                    drawable = processedIcon,
                    isDefault = true,
                    filePath = "default"
                ))
            }
        }

        // Applies an icon path ("default", a bundled asset, or an imported image) and closes the window
        fun applyChosenIcon(iconPath: String) {
            if (explorerFolder != null) {
                setExplorerFolderIcon(explorerFolder, iconPath)
                onExplorerFolderChanged?.invoke()
                floatingWindowManager.removeWindow(windowsDialog)
                return
            }
            val packageName = desktopIcon?.packageName ?: ""

            // Apply the custom icon immediately
                    try {
                        val customDrawable = if (iconPath == "default") {
                            // Use default app icon
                            loadAppIcon(packageName)
                        } else {
                            loadIconFromPath(iconPath)
                        }

                        if (customDrawable != null) {
                            // Save the custom icon mapping first
                            if (iconPath == "default") {
                                customIconMappings.remove(packageName)
                            } else {
                                // Save the full path - each theme has different icons
                                customIconMappings[packageName] = iconPath
                                Log.d("MainActivity", "Saving custom icon mapping: $packageName -> $iconPath")
                            }
                            saveCustomIconMappings()

                            // Drop any imported image the mappings no longer point at
                            pruneUnusedImportedIcons()

                            // Clear cached app list so it reloads with new icon
                            cachedAppList = null

                            // Now use the same loading process as refresh to get properly sized icon
                            val properlyScaledIcon = getAppIcon(packageName) ?: customDrawable

                            // Update based on which type of icon this is
                            if (iconView != null) {
                                // Update desktop icon view
                                iconView.setIconDrawable(properlyScaledIcon)
                                iconView.getDesktopIcon()?.icon = properlyScaledIcon

                                // Clear the selection state immediately
                                iconView.setSelected(false)
                                if (selectedIcon == iconView) {
                                    selectedIcon = null
                                }
                            } else if (folderIcon != null && folderDialog != null) {
                                // Update icon in desktopIcons list for folder item
                                val iconIndex = desktopIcons.indexOfFirst { it.id == folderIcon.id }
                                if (iconIndex >= 0) {
                                    desktopIcons[iconIndex] = folderIcon.copy(icon = properlyScaledIcon)
                                }

                                // Save desktop icons to persist the change
                                saveDesktopIcons()

                                // Refresh the folder view to show the new icon
                                refreshFolderGridLayout(folderDialog)

                                // Refresh app list to update start menu, but don't refresh desktop icons
                                // (that would close the folder window)
                                refreshAppListManually()
                            }

                            // Save desktop icons to persist the change (for desktop icon view case)
                            if (iconView != null) {
                                saveDesktopIcons()
                                refreshDesktopIcons()
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Error applying custom icon: ${e.message}")
                    }

                    // Close the window immediately
            floatingWindowManager.removeWindow(windowsDialog)
        }

        // Create adapter that can be updated dynamically
        val adapter = CustomIconAdapter(initialIcons) { chosenIcon ->
            applyChosenIcon(chosenIcon.filePath ?: "default")
        }
        recyclerView.adapter = adapter

        // Browse: use any image on the device as the icon (PNG transparency is kept)
        browseRow.visibility = View.VISIBLE
        btnBrowseIcon.setOnClickListener {
            playClickSound()
            onCustomIconImagePicked = { importedPath -> applyChosenIcon(importedPath) }
            try {
                customIconPickerLauncher.launch("image/*")
            } catch (e: Exception) {
                onCustomIconImagePicked = null
                Log.e("MainActivity", "No app available to pick an icon image", e)
                showNotification("Change Icon", "No app available to pick an image")
            }
        }

        // Which icons to show: a dropdown of the icon sets, each an asset folder, starting on the
        // current theme's own
        val iconSets = listOf(
            "Windows 3.1" to "custom_icons_31",
            "Windows Classic" to "custom_icons_98",
            "Windows XP" to "custom_icons",
            "Windows Vista" to "custom_icons_vista",
            "Windows 7" to "custom_icons_7",
            "Programs" to "custom_icons_programs"
        )
        val iconSetAdapter = android.widget.ArrayAdapter(
            this, themeManager.getSpinnerItemLayoutRes(selectedTheme), iconSets.map { it.first }
        )
        iconSetAdapter.setDropDownViewResource(themeManager.getSpinnerDropdownLayoutRes(selectedTheme))
        iconSetSpinner.adapter = iconSetAdapter

        var currentLoadingThread: Thread? = null
        var shownFolder = getCustomIconKeyForCurrentTheme()
        iconSetSpinner.setSelection(iconSets.indexOfFirst { it.second == shownFolder }.coerceAtLeast(0), false)
        currentLoadingThread = loadCustomIconsLazy(adapter, shownFolder)

        iconSetSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                val folder = iconSets[position].second
                if (folder == shownFolder) return
                shownFolder = folder
                // Cancel any running loading thread, then load the chosen set
                currentLoadingThread?.interrupt()
                playClickSound()
                adapter.clearIcons()
                currentLoadingThread = loadCustomIconsLazy(adapter, folder)
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    private fun showUserIconSelectionDialog() {
        // Set cursor to busy while loading
        setCursorBusy()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowUserIconSelectionDialog()
        }
    }

    private fun createAndShowUserIconSelectionDialog() {
        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.setTitle("Select User Picture")

        // Get current theme for content layout selection
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val selectedTheme = prefs.getString("selected_theme", "Windows XP") ?: "Windows XP"

        // Create and set the content with theme-appropriate layout
        val contentLayoutResId = if (AppTheme.fromString(selectedTheme).isClassic) {
            R.layout.icon_selection_content
        } else {
            R.layout.icon_selection_content_xp
        }
        val contentView = layoutInflater.inflate(contentLayoutResId, null)
        windowsDialog.setContentView(contentView)

        val recyclerView = contentView.findViewById<RecyclerView>(R.id.icons_recycler_view)
        val iconTypeButtons = contentView.findViewById<LinearLayout>(R.id.icon_type_buttons)

        // Hide icon type buttons for user profile selection (keep them hidden)
        iconTypeButtons.visibility = View.GONE

        // Browsing for an image only applies to app icons, not the user picture
        contentView.findViewById<LinearLayout>(R.id.browse_icon_row).visibility = View.GONE

        // Set up window control handlers
        windowsDialog.setOnMinimizeListener {
            // Window is already minimized by minimize() method
        }

        windowsDialog.setOnMaximizeListener {
            // Do nothing for now
        }

        // Set up grid layout (4 columns)
        recyclerView.layoutManager = GridLayoutManager(this, 4)

        // Create adapter for user icons
        val userIcons = mutableListOf<CustomIconItem>()

        // Add default user icon
        val defaultIcon = ContextCompat.getDrawable(this, R.drawable.user)
        if (defaultIcon != null) {
            userIcons.add(CustomIconItem(
                name = "Default",
                drawable = defaultIcon,
                isDefault = true,
                filePath = "default"
            ))
        }

        // Create adapter that handles icon selection
        val adapter = CustomIconAdapter(userIcons) { chosenIcon ->
            val iconPath = chosenIcon.filePath ?: "default"
            prefs.edit {
                putString("user_icon_path", iconPath)
            }

            // Update profile picture display
            updateProfilePicture()

            // Close the window
            floatingWindowManager.removeWindow(windowsDialog)
        }
        recyclerView.adapter = adapter

        // Load user icons from assets in background
        Thread {
            try {
                val assetFiles = assets.list("xp_user_icons") ?: arrayOf()
                for (fileName in assetFiles) {
                    if (fileName.endsWith(".png", ignoreCase = true)) {
                        try {
                            val inputStream = assets.open("xp_user_icons/$fileName")
                            val drawable = Drawable.createFromStream(inputStream, fileName)
                            inputStream.close()

                            if (drawable != null) {
                                val iconName = fileName.substringBeforeLast(".")
                                val iconItem = CustomIconItem(
                                    name = iconName,
                                    drawable = drawable,
                                    isDefault = false,
                                    filePath = "xp_user_icons/$fileName"
                                )

                                runOnUiThread {
                                    userIcons.add(iconItem)
                                    adapter.notifyItemInserted(userIcons.size - 1)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Error loading user icon $fileName: ${e.message}")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error loading user icons: ${e.message}")
            }
        }.start()

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }

    private fun showDesktopIconRenameDialog(iconView: DesktopIconView) {
        val desktopIcon = iconView.getDesktopIcon() ?: return
        val currentDisplayName = getCustomOrOriginalName(desktopIcon.packageName, desktopIcon.name)

        showRenameDialog(
            title = "Rename",
            initialText = currentDisplayName,
            hint = "Icon name"
        ) { newName ->
            if (newName.isEmpty()) {
                // Remove custom name mapping to revert to original
                customNameMappings.remove(desktopIcon.packageName)
            } else {
                // Save custom name
                customNameMappings[desktopIcon.packageName] = newName
            }

            // Save the changes
            saveCustomNameMappings()

            // Update the icon display immediately
            iconView.setDesktopIcon(desktopIcon)

            // Clear selection
            iconView.setSelected(false)
            if (selectedIcon == iconView) {
                selectedIcon = null
            }
        }
    }

    private fun showFolderRenameDialog(folderView: FolderView) {
        val desktopIcon = folderView.getDesktopIcon() ?: return
        val currentName = desktopIcon.name

        showRenameDialog(
            title = "Rename Folder",
            initialText = currentName,
            hint = "Folder name"
        ) { newName ->
            // Find the desktop icon in our list and update its name
            val iconIndex = desktopIcons.indexOfFirst { it.id == desktopIcon.id }
            if (iconIndex >= 0) {
                // Create a new DesktopIcon with the updated name
                val updatedIcon = desktopIcon.copy(name = newName)
                desktopIcons[iconIndex] = updatedIcon

                // Update the view with the new icon
                folderView.setDesktopIcon(updatedIcon)

                // Save the changes
                saveDesktopIcons()
            }

            // Clear selection
            folderView.setSelected(false)
            if (selectedIcon == folderView) {
                selectedIcon = null
            }
        }
    }

    private fun showFileRenameDialog(file: java.io.File, onRename: (String) -> Unit) {
        val currentName = file.name

        showRenameDialog(
            title = "Rename File",
            initialText = currentName,
            hint = "File name"
        ) { newName ->
            onRename(newName)
        }
    }

    fun showFolderWindow(folderView: FolderView) {
        // Set cursor to busy while loading
        setCursorBusy()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowFolderWindow(folderView)
        }
    }

    private fun createAndShowFolderWindow(folderView: FolderView) {
        val desktopIcon = folderView.getDesktopIcon() ?: return
        val folderName = desktopIcon.name
        // Replace newlines (both literal \n and actual newlines) with spaces for display in title bar and address bar
        val folderNameDisplay = folderName.replace("\\n", " ").replace("\n", " ")

        // Check if this folder is already open and bring it to front if so
        val folderId = "folder:${desktopIcon.id}"
        if (floatingWindowManager.findAndFocusWindow(folderId)) {
            Log.d("MainActivity", "Brought existing folder window to front: $folderNameDisplay")
            setCursorNormal()
            return
        }

        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = folderId  // Set identifier for tracking
        windowsDialog.setTitle(folderNameDisplay)

        // Use folder icon as taskbar icon
        val currentTheme = themeManager.getSelectedTheme()
        windowsDialog.setTaskbarIcon(themeManager.getFolderIconRes(currentTheme))

        // Inflate the windows explorer content
        val explorerLayoutRes = themeManager.getWindowsExplorerLayoutRes(currentTheme)
        val contentView = layoutInflater.inflate(explorerLayoutRes, null)

        windowsDialog.setContentView(contentView)

        // Set window size to match the layout dimensions (358dp x 244dp) plus window chrome
        // Content: 358x244, Title bar + Borders: +30dp height, +4dp width (same as IE)

        windowsDialog.setWindowSizePercentage(90f, 30f)
        windowsDialog.setMaximizable(true)
        if (currentTheme.isClassic) {
            val folderNameLarge = contentView.findViewById<TextView>(R.id.folder_name_large)
            val folderIconLarge = contentView.findViewById<ImageView>(R.id.folder_icon_large)
            folderNameLarge.text = folderNameDisplay
            folderIconLarge.setImageDrawable(desktopIcon.icon)
        }


        // Get references to the folder name and icon views
        val folderNameSmall = contentView.findViewById<TextView>(R.id.folder_name_small)
        val folderIconSmall = contentView.findViewById<ImageView>(R.id.folder_icon_small)

        // Set the folder name in both text views (address bar)
        folderNameSmall?.text = folderNameDisplay
        // Set the folder icon in both image views
        folderIconSmall?.setImageDrawable(desktopIcon.icon)

        // Get the GridView for folder contents
        val folderIconsGrid = contentView.findViewById<android.widget.GridView>(R.id.folder_icons_grid)

        // Get all icons that belong to this folder, sorted by name
        val iconsInFolder = desktopIcons
            .filter { it.parentFolderId == desktopIcon.id }
            .sortedBy { getCustomOrOriginalName(it.packageName, it.name).lowercase() }


        // Pre-calculate theme-dependent values
        val isWindows98 = currentTheme.isClassic

        // Create and set adapter
        val adapter = FolderIconAdapter(
            this,
            iconsInFolder,
            isWindows98,
            onIconClick = { icon, iconView ->
                when (icon.type) {
                    IconType.APP -> {
                        try {
                            if (isSystemApp(icon.packageName)) {
                                launchSystemApp(icon.packageName)
                            } else {
                                AppRestore.launchOrInstall(this, icon.packageName)
                            }
                            // Close the folder window after launching the app
                            windowsDialog.closeWindow()
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Error launching app: ${icon.packageName}", e)
                        }
                    }
                    IconType.FOLDER -> {
                        showFolderWindow(iconView as FolderView)
                    }
                    IconType.URL_SHORTCUT -> {
                        openUrlShortcut(icon.targetUrl)
                    }
                    else -> {}
                }
            },
            onIconLongClick = { icon, iconView, touchX, touchY ->
                showFolderIconContextMenu(iconView, icon, windowsDialog, touchX, touchY)
                true
            }
        )
        folderIconsGrid.adapter = adapter

        // Update item count
        updateFolderItemCount(contentView, iconsInFolder.size)

        // Set context menu reference and show as floating window immediately
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }

    private fun openAppInfo(packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            hideContextMenu()
        } catch (e: Exception) {
            Log.e("MainActivity", "Error opening app info for package: $packageName", e)
        }
    }

    private fun loadCustomIconsLazy(adapter: CustomIconAdapter, customIconFolder: String = "custom_icons"): Thread {
        val thread = Thread {
            try {
                // Load custom icons from assets progressively
                val assetManager = assets
                val customIconFiles = assetManager.list(customIconFolder) ?: arrayOf()

                // First, get all file names, filter and sort them completely (case-insensitive)
                val sortedFiles = customIconFiles
                    .filter { it.endsWith(".webp", ignoreCase = true) && it != "README.txt" }
                    .sortedBy { it.lowercase() }

                // Then process the sorted files in smaller batches and update UI immediately
                val batchSize = 20 // Smaller batch size for faster UI updates
                
                for (i in sortedFiles.indices step batchSize) {
                    // Check if thread was interrupted
                    if (Thread.currentThread().isInterrupted) {
                        return@Thread
                    }

                    val batch = sortedFiles.subList(i, minOf(i + batchSize, sortedFiles.size))
                    val batchIcons = mutableListOf<CustomIconItem>()

                    for (fileName in batch) {
                        // Check if thread was interrupted
                        if (Thread.currentThread().isInterrupted) {
                            return@Thread
                        }
                        try {
                            
                            val inputStream = assetManager.open("$customIconFolder/$fileName")
                            val originalDrawable = Drawable.createFromStream(inputStream, fileName)
                            inputStream.close()

                            if (originalDrawable != null) {
                                val squareDrawable = createSquareDrawable(originalDrawable)
                                batchIcons.add(CustomIconItem(
                                    name = fileName.substringBeforeLast("."),
                                    drawable = squareDrawable,
                                    isDefault = false,
                                    filePath = "$customIconFolder/$fileName"
                                ))
                            }
                        } catch (e: Exception) {
                            Log.w("MainActivity", "Failed to load icon: $fileName", e)
                        }
                    }
                    
                    // Update UI on main thread with this batch
                    if (batchIcons.isNotEmpty()) {
                        // Check if thread was interrupted before UI update
                        if (Thread.currentThread().isInterrupted) {
                            return@Thread
                        }
                        runOnUiThread {
                            adapter.addIcons(batchIcons)
                        }
                    }

                    // Small delay to prevent overwhelming the system
                    Thread.sleep(10)
                }
            } catch (e: Exception) {
                Log.w("MainActivity", "Failed to load custom icons lazily", e)
            }
        }
        thread.start()
        return thread
    }

    private fun saveCustomIconMappings() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // The theme names its own map. This used to be worked out backwards from the icon
        // *picker's* asset folder, with anything unrecognised falling back to XP's map, so a
        // new theme silently read and overwrote XP's hand-picked icons.
        val currentTheme = themeManager.getSelectedTheme()
        val themeKey = currentTheme.customIconsKey

        val jsonString = customIconMappings.entries.joinToString(";") { "${it.key}:${it.value}" }
        Log.d("MainActivity", "Saving custom icons to $themeKey for theme $currentTheme: $jsonString")

        prefs.edit {
            putString(themeKey, jsonString)
        }
    }

    // Migrate all settings from old separate SharedPreferences files to current PREFS_NAME
    // This function can be deleted in a future version after users have migrated
    private fun migrateCustomMappingsIfNeeded() {
        val newPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // List of old SharedPreferences files to migrate from
        val oldPrefsToMigrate = listOf(
            "launcher_prefs",
            "agent_settings",
            "quick_glance_position",
            "GokiXP"  // Internet Explorer homepage
        )

        var migrationNeeded = false

        // Check if any old prefs files have data that's not in the new prefs
        oldPrefsToMigrate.forEach { oldPrefsName ->
            val oldPrefs = getSharedPreferences(oldPrefsName, Context.MODE_PRIVATE)
            if (oldPrefs.all.isNotEmpty()) {
                // Check if any key from old prefs is missing in new prefs
                oldPrefs.all.keys.forEach { key ->
                    if (!newPrefs.contains(key)) {
                        migrationNeeded = true
                    }
                }
            }
        }

        if (migrationNeeded) {
            Log.d("MainActivity", "Migrating settings from old SharedPreferences files to $PREFS_NAME")
            newPrefs.edit {
                oldPrefsToMigrate.forEach { oldPrefsName ->
                    val oldPrefs = getSharedPreferences(oldPrefsName, Context.MODE_PRIVATE)
                    val allOldPrefs = oldPrefs.all

                    if (allOldPrefs.isNotEmpty()) {
                        Log.d("MainActivity", "Migrating from $oldPrefsName (${allOldPrefs.size} keys)")

                        allOldPrefs.forEach { (key, value) ->
                            if (!newPrefs.contains(key)) {
                                when (value) {
                                    is String -> {
                                        putString(key, value)
                                        Log.d("MainActivity", "  Migrated String: $key")
                                    }
                                    is Boolean -> {
                                        putBoolean(key, value)
                                        Log.d("MainActivity", "  Migrated Boolean: $key = $value")
                                    }
                                    is Int -> {
                                        putInt(key, value)
                                        Log.d("MainActivity", "  Migrated Int: $key = $value")
                                    }
                                    is Long -> {
                                        putLong(key, value)
                                        Log.d("MainActivity", "  Migrated Long: $key = $value")
                                    }
                                    is Float -> {
                                        putFloat(key, value)
                                        Log.d("MainActivity", "  Migrated Float: $key = $value")
                                    }
                                    else -> {
                                        Log.w("MainActivity", "  Unknown type for key $key: ${value?.javaClass?.name}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Log.d("MainActivity", "Migration completed successfully")
        }
    }

    /**
     * Takes a retired program back out of everything the user had put it in.
     *
     * A program that leaves the shell leaves its traces behind: a desktop shortcut, a
     * pin in the Start menu, an icon or a name the user chose for it by hand. All of
     * those are filed under the package name and nothing prunes them, so without this a
     * shortcut to a program that no longer exists survives as its old name under
     * Internet Explorer's icon - that is the fallback in [loadDesktopIcons] - and
     * tapping it does nothing whatever, there being no action registered any more.
     *
     * The packages already swept are written down rather than a single "done" flag, so
     * that retiring the next program is one entry in [RETIRED_SYSTEM_APPS] and not
     * another migration.
     */
    private fun purgeRetiredSystemApps() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val swept = (prefs.getString(KEY_RETIRED_APPS_PURGED, "") ?: "")
            .split(",").filter { it.isNotEmpty() }.toSet()
        val retiring = RETIRED_SYSTEM_APPS - swept
        if (retiring.isEmpty()) return

        // Nothing is written unless the whole sweep gets through: edit {} applies at the
        // end of the block, so a throw half way leaves the arrangement as it was and the
        // packages unmarked, to be tried again on the next launch.
        try {
            prefs.edit {
                // Desktop shortcuts, and the icons filed inside folders.
                val json = prefs.getString(KEY_DESKTOP_ICONS, null)
                if (json != null) {
                    val gson = Gson()
                    val type = object : TypeToken<List<Map<String, Any>>>() {}.type
                    val icons: List<Map<String, Any>> = gson.fromJson(json, type)
                    val kept = icons.filterNot { it["packageName"] in retiring }
                    if (kept.size != icons.size) putString(KEY_DESKTOP_ICONS, gson.toJson(kept))
                }

                // Pins in the Start menu, and anything the user had hidden from the app list.
                for (key in listOf(KEY_PINNED_APPS, KEY_HIDDEN_APPS, Win7TaskbarPins.KEY)) {
                    purgeListedPackages(prefs, key, ",", retiring) { it }
                }

                // Icons chosen by hand - one set per theme - and renamed shortcuts. Both
                // are "package:value" pairs, and a renamed one escapes the colons in the
                // value, so the package is always what stands before the first.
                for (key in AppTheme.all().map { it.customIconsKey } +
                        RETIRED_CUSTOM_ICON_KEYS + KEY_CUSTOM_NAMES) {
                    purgeListedPackages(prefs, key, ";", retiring) { it.substringBefore(":") }
                }

                // The gestures that are pointed at one particular program.
                for (key in DefaultAppRole.entries.map { it.prefKey }) {
                    if (prefs.getString(key, null) in retiring) remove(key)
                }

                // MSN Messenger read the phone's messages, and stamped when each
                // correspondent was last read. Nothing is left to read those stamps, and
                // message data has no business travelling on in a settings backup.
                if ("system.msn" in retiring) {
                    prefs.all.keys.filter { it.startsWith("last_read_") }.forEach { remove(it) }
                }

                putString(KEY_RETIRED_APPS_PURGED, (swept + retiring).joinToString(","))
            }
            Log.d("MainActivity", "Swept retired programs out of the user arrangement: $retiring")
        } catch (e: Exception) {
            Log.w("MainActivity", "Could not sweep retired programs, will retry next launch", e)
        }
    }

    /**
     * Drops the retired packages from one of the delimited lists the shell keeps.
     *
     * [packageOf] pulls the package out of an entry, which for the plain lists is the
     * entry itself and for the mapped ones is the half before the colon.
     */
    private fun android.content.SharedPreferences.Editor.purgeListedPackages(
        prefs: android.content.SharedPreferences,
        key: String,
        separator: String,
        retiring: Set<String>,
        packageOf: (String) -> String
    ) {
        val entries = (prefs.getString(key, "") ?: "").split(separator).filter { it.isNotEmpty() }
        val kept = entries.filterNot { packageOf(it) in retiring }
        if (kept.size != entries.size) putString(key, kept.joinToString(separator))
    }

    private fun loadCustomIconMappings() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // The theme names its own map. This used to be worked out backwards from the icon
        // *picker's* asset folder, with anything unrecognised falling back to XP's map, so a
        // new theme silently read and overwrote XP's hand-picked icons.
        val currentTheme = themeManager.getSelectedTheme()
        val themeKey = currentTheme.customIconsKey

        Log.d("MainActivity", "Loading custom icon mappings for theme: $currentTheme, key: $themeKey")

        // Try to load theme-specific mappings first
        val jsonString = prefs.getString(themeKey, "") ?: ""
        Log.d("MainActivity", "Theme-specific mappings found: ${jsonString.isNotEmpty()}")

        // TEMPORARILY DISABLED: If no theme-specific mapping exists, try to migrate from legacy storage
        // This migration might be causing cross-theme pollution
        /*
        if (jsonString.isEmpty()) {
            val legacyString = prefs.getString(KEY_CUSTOM_ICONS, "") ?: ""
            Log.d("MainActivity", "Legacy mappings found: ${legacyString.isNotEmpty()}")
            if (legacyString.isNotEmpty()) {
                // Migrate legacy mappings to current theme
                jsonString = legacyString

                // Save to theme-specific key
                prefs.edit {
                    putString(themeKey, legacyString)
                    // Don't remove legacy key yet in case both themes were used
                }
                Log.d("MainActivity", "Migrated legacy mappings to $themeKey")
            }
        }
        */

        customIconMappings.clear()
        if (jsonString.isNotEmpty()) {
            jsonString.split(";").forEach { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    customIconMappings[parts[0]] = parts[1]
                }
            }
        }
        Log.d("MainActivity", "Loaded ${customIconMappings.size} custom icon mappings: ${customIconMappings.keys}")
    }
    
    private fun saveCustomNameMappings() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            // Convert map to JSON string (simple approach)
            val jsonString =
                customNameMappings.entries.joinToString(";") { "${it.key}:${it.value.replace(":", "&#58;").replace(";", "&#59;")}" }
            putString(KEY_CUSTOM_NAMES, jsonString)
        }
    }
    
    private fun loadCustomNameMappings() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonString = prefs.getString(KEY_CUSTOM_NAMES, "") ?: ""
        
        customNameMappings.clear()
        if (jsonString.isNotEmpty()) {
            jsonString.split(";").forEach { entry ->
                val parts = entry.split(":")
                if (parts.size >= 2) {
                    val packageName = parts[0]
                    val customName = parts.drop(1).joinToString(":").replace("&#58;", ":").replace("&#59;", ";")
                    customNameMappings[packageName] = customName
                }
            }
        }
    }
    
    fun getCustomOrOriginalName(packageName: String, originalName: String): String {
        return customNameMappings[packageName] ?: originalName
    }
    
    /**
     * Loads an icon referenced by an icon mapping. Paths either point into the bundled assets
     * or, for icons the user imported from their device, into [IMPORTED_ICONS_DIR] under filesDir.
     */
    private fun loadIconFromPath(iconPath: String): Drawable? {
        val stream = if (iconPath.startsWith("$IMPORTED_ICONS_DIR/")) {
            File(filesDir, iconPath).inputStream()
        } else {
            assets.open(iconPath)
        }
        return stream.use { Drawable.createFromStream(it, iconPath) }
    }

    /**
     * Copies an image the user picked from their device into the app's own icon storage,
     * downsampled to icon size and re-encoded as PNG so transparency is preserved.
     * Returns the path to store in the icon mappings, or null if the image couldn't be read.
     */
    private fun importCustomIconFromUri(uri: Uri): String? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            if (options.outWidth <= 0 || options.outHeight <= 0) return null

            options.inSampleSize = calculateInSampleSize(options, ICON_SIZE_PX, ICON_SIZE_PX)
            options.inJustDecodeBounds = false
            options.inPreferredConfig = Bitmap.Config.ARGB_8888 // keep the alpha channel

            val decoded = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return null

            // Fit inside the icon size without upscaling; createSquareDrawable pads the rest
            val scale = minOf(
                ICON_SIZE_PX.toFloat() / decoded.width,
                ICON_SIZE_PX.toFloat() / decoded.height,
                1f
            )
            val bitmap = if (scale < 1f) {
                decoded.scale(
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1)
                )
            } else {
                decoded
            }

            val iconsDir = File(filesDir, IMPORTED_ICONS_DIR).apply { mkdirs() }
            val iconFile = File(iconsDir, "icon_${System.currentTimeMillis()}.png")
            iconFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            if (bitmap !== decoded) bitmap.recycle()
            decoded.recycle()

            Log.d("MainActivity", "Imported custom icon from $uri to ${iconFile.name}")
            "$IMPORTED_ICONS_DIR/${iconFile.name}"
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to import custom icon from $uri", e)
            null
        }
    }

    /**
     * Deletes imported icon files that no theme's icon mappings reference any more,
     * so replacing a custom icon doesn't leave the old image behind forever.
     */
    private fun pruneUnusedImportedIcons() {
        val iconsDir = File(filesDir, IMPORTED_ICONS_DIR)
        val files = iconsDir.listFiles() ?: return

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val inUse = (AppTheme.all().map { it.customIconsKey } + RETIRED_CUSTOM_ICON_KEYS)
            .flatMap { key -> (prefs.getString(key, "") ?: "").split(";") }
            .mapNotNull { entry -> entry.substringAfter(":", "").takeIf { it.isNotEmpty() } }
            .toSet()

        files.forEach { file ->
            if ("$IMPORTED_ICONS_DIR/${file.name}" !in inUse) {
                if (file.delete()) Log.d("MainActivity", "Removed unused imported icon: ${file.name}")
            }
        }
    }

    /**
     * The icon the user gave a folder in the explorer, or null for the standard one. Unless
     * [loadIfMissing] the answer comes from the bitmap cache only, so a list can ask for it
     * on the main thread; the explorer loads them with it set from its own worker thread.
     */
    fun getExplorerFolderIcon(dir: File, loadIfMissing: Boolean = false): Drawable? {
        val iconPath = customIconMappings[rocks.gorjan.gokixp.apps.explorer.FolderIconKeys.keyFor(dir.absolutePath)]
            ?: return null
        val cacheKey = "custom_dir_$iconPath"
        iconBitmapCache.get(cacheKey)?.let { return it.toDrawable(resources) }
        if (!loadIfMissing) return null
        return try {
            loadIconFromPath(iconPath)?.let { createSquareDrawable(it, cacheKey) }
        } catch (e: Exception) {
            // The image is gone: the folder shows the standard icon
            null
        }
    }

    /** Stores the icon picked for an explorer folder in this theme's icon map ("default" clears it). */
    private fun setExplorerFolderIcon(dir: File, iconPath: String) {
        val key = rocks.gorjan.gokixp.apps.explorer.FolderIconKeys.keyFor(dir.absolutePath)
        if (iconPath == "default") customIconMappings.remove(key) else customIconMappings[key] = iconPath
        saveCustomIconMappings()
        pruneUnusedImportedIcons()
    }

    /** Opens Change Icon for an explorer folder; [onChanged] runs once an icon is picked. */
    fun showExplorerFolderIconDialog(dir: File, onChanged: () -> Unit) {
        showIconSelectionDialog(explorerFolder = dir, onExplorerFolderChanged = onChanged)
    }

    /** Folder icons follow a folder that was renamed or moved, in every theme's map. */
    fun moveExplorerFolderIcons(from: File, to: File) {
        rewriteExplorerFolderIcons {
            rocks.gorjan.gokixp.apps.explorer.FolderIconKeys.move(it, from.absolutePath, to.absolutePath)
        }
    }

    /** Folder icons go with a deleted folder and the folders in it, in every theme's map. */
    fun dropExplorerFolderIcons(dir: File) {
        rewriteExplorerFolderIcons {
            rocks.gorjan.gokixp.apps.explorer.FolderIconKeys.remove(it, dir.absolutePath)
        }
    }

    private fun rewriteExplorerFolderIcons(rewrite: (String) -> String) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            for (theme in AppTheme.all()) {
                val stored = prefs.getString(theme.customIconsKey, null) ?: continue
                val rewritten = rewrite(stored)
                if (rewritten != stored) putString(theme.customIconsKey, rewritten)
            }
        }
        loadCustomIconMappings()
        pruneUnusedImportedIcons()
    }

    /**
     * Central function to get app icon - returns custom icon if available, otherwise default icon
     * This function handles theme awareness and should be used from all places (desktop, command list, app list)
     */
    fun getAppIcon(packageName: String, skipCustom: Boolean = false): Drawable? {

        if(!skipCustom) {
            // First check if there's a custom icon mapping for current theme
            val customIconPath = customIconMappings[packageName]
            if (customIconPath != null) {
                try {
                    val drawable = loadIconFromPath(customIconPath)
                    if (drawable != null) {
                        // Create a square drawable with consistent sizing and cache it
                        val cacheKey = "custom_${packageName}_${customIconPath}"
                        return createSquareDrawable(drawable, cacheKey)
                    }
                } catch (e: Exception) {
                    Log.w(
                        "MainActivity",
                        "Failed to load custom icon for $packageName, falling back to default",
                        e
                    )
                    // Remove invalid mapping
                    customIconMappings.remove(packageName)
                    saveCustomIconMappings()
                }
            }
        }

        // Fall back to default app icon with caching
        return loadAppIcon(packageName)?.let {
            val cacheKey = "app_${packageName}"
            createSquareDrawable(it, cacheKey)
        } ?: run {
            // Restored from a backup and not installed yet: the picture saved with it
            if (!isSystemApp(packageName) && AppRestore.isPending(this, packageName)) {
                AppRestore.placeholderIcon(this, packageName)
            } else null
        }
    }
    
    private fun createSquareDrawable(originalDrawable: Drawable, cacheKey: String? = null): Drawable {
        val iconSize = ICON_SIZE_PX // Standard size for desktop icons

        // Check cache first if we have a cache key
        if (cacheKey != null) {
            val cachedBitmap = iconBitmapCache.get(cacheKey)
            if (cachedBitmap != null) {
                return cachedBitmap.toDrawable(resources)
            }
        }

        // Create a bitmap with square dimensions
        val bitmap = createBitmap(iconSize, iconSize)
        val canvas = Canvas(bitmap)

        // Calculate scaling to fit the drawable in the square while maintaining aspect ratio
        val originalWidth = originalDrawable.intrinsicWidth
        val originalHeight = originalDrawable.intrinsicHeight

        val scale = if (originalWidth > 0 && originalHeight > 0) {
            minOf(iconSize.toFloat() / originalWidth, iconSize.toFloat() / originalHeight)
        } else {
            1f
        }

        val scaledWidth = (originalWidth * scale).toInt()
        val scaledHeight = (originalHeight * scale).toInt()

        // Center the drawable in the square
        val left = (iconSize - scaledWidth) / 2
        val top = (iconSize - scaledHeight) / 2
        val right = left + scaledWidth
        val bottom = top + scaledHeight

        // Set bounds and draw
        originalDrawable.setBounds(left, top, right, bottom)
        originalDrawable.draw(canvas)

        // Cache the bitmap if we have a cache key
        if (cacheKey != null) {
            iconBitmapCache.put(cacheKey, bitmap)
        }

        // Create drawable from bitmap
        return bitmap.toDrawable(resources)
    }
    
    private fun createDesktopShortcut(appInfo: AppInfo) {
        // Find the first available grid slot (ignoring tap location)
        val firstAvailablePosition = findFirstAvailableGridSlot()
        if (firstAvailablePosition != null) {
            val (newX, newY) = getGridCoordinates(firstAvailablePosition.first, firstAvailablePosition.second)
            addDesktopIcon(appInfo, newX, newY)
        } else {
            // Fallback to default position if no grid slots available
            addDesktopIcon(appInfo, 100f, 100f)
        }
    }
    
    private fun findFirstAvailableGridSlot(): Pair<Int, Int>? {
        // Get all currently occupied positions
        val occupiedPositions = mutableSetOf<Pair<Int, Int>>()
        
        // Add positions for all existing desktop icons (including recycle bin) on this desktop
        desktopIconViews.forEach { iconView ->
            if ((iconView.getDesktopIcon()?.page ?: 0) != currentDesktopPage) return@forEach
            val centerX = iconView.x + iconView.width / 2
            val centerY = iconView.y + iconView.height / 2
            val (cellWidth, cellHeight) = getGridDimensions()
            
            // Account for top margin (status bar + padding)
            val topMarginPx = 80f * resources.displayMetrics.density
            val adjustedCenterY = centerY - topMarginPx
            
            val col = (centerX / cellWidth).coerceIn(0f, (GRID_COLUMNS - 1).toFloat()).toInt()
            val row = (adjustedCenterY / cellHeight).coerceIn(0f, (GRID_ROWS - 1).toFloat()).toInt()
            
            occupiedPositions.add(Pair(row, col))
        }
        
        // Search for first available slot from top-left to bottom-right
        for (row in 0 until GRID_ROWS) {
            for (col in 0 until GRID_COLUMNS) {
                val position = Pair(row, col)
                if (!occupiedPositions.contains(position)) {
                    return position
                }
            }
        }
        
        // No available slots found
        return null
    }

    private fun createNewFolder(menuX: Float, menuY: Float) {
        Log.d("MainActivity", "createNewFolder called at ($menuX, $menuY)")

        // Get the appropriate folder icon
        val isWindows98 = themeManager.isClassicTheme()
        val folderIconResource = themeManager.getFolderIconRes(themeManager.getSelectedTheme())

        val folderIcon =AppCompatResources.getDrawable(this, folderIconResource)!!

        // Use the same grid system as icon dragging for consistency
        val currentOrientation = getCurrentOrientation()
        val columns = calculateGridColumns(currentOrientation)
        val rows = calculateGridRows(currentOrientation)

        // Get all occupied grid indices (same as snapSingleIconToGrid)
        val occupiedIndices = mutableSetOf<Int>()
        desktopIcons.forEach { icon ->
            // Skip icons in folders
            if (icon.parentFolderId != null) return@forEach

            // Only this desktop's icons take up its cells
            if (icon.page != currentDesktopPage) return@forEach

            val view = desktopIconViews.find { it.getDesktopIcon() == icon }
            if (view != null && view.parent != null && view.isVisible) {
                val gridIndex = when (currentOrientation) {
                    ScreenOrientation.PORTRAIT -> icon.portraitGridIndex
                    ScreenOrientation.LANDSCAPE -> icon.landscapeGridIndex
                }

                if (gridIndex != null) {
                    occupiedIndices.add(gridIndex)
                }
            }
        }

        // Convert menu position to grid index
        val menuGridIndex = convertXYToGridIndex(menuX, menuY, currentOrientation)

        // Find nearest available index
        var nearestIndex = menuGridIndex
        if (occupiedIndices.contains(nearestIndex)) {
            nearestIndex = findNearestAvailableIndex(menuGridIndex, occupiedIndices, columns, rows)
        }

        // Convert grid index to position (same as snapSingleIconToGrid)
        val (row, col) = convertIndexToPosition(nearestIndex, currentOrientation)
        val (newX, newY) = getGridCoordinatesFromIndex(row, col)
        val gridIndex = nearestIndex

        // Generate unique ID for the folder
        val folderId = "folder_${System.currentTimeMillis()}"

        // Create desktop icon for the folder with proper grid index
        val desktopIcon = DesktopIcon(
            name = "New Folder",
            packageName = folderId,
            icon = folderIcon,
            x = newX,
            y = newY,
            id = folderId,
            type = IconType.FOLDER,
            portraitGridIndex = if (currentOrientation == ScreenOrientation.PORTRAIT) gridIndex else null,
            landscapeGridIndex = if (currentOrientation == ScreenOrientation.LANDSCAPE) gridIndex else null,
            portraitPage = currentDesktopPage,
            landscapePage = currentDesktopPage
        )

        desktopIcons.add(desktopIcon)

        // Create folder view
        val folderView = FolderView(this).apply {
            setDesktopIcon(desktopIcon)
            setThemeFont(isWindows98)
            setThemeIcon(isWindows98)
        }

        val layoutParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )

        desktopContainer.addView(folderView, layoutParams)
        desktopIconViews.add(folderView)

        // Set position after adding to container
        folderView.post {
            folderView.x = newX
            folderView.y = newY
        }

        // Save the desktop icons
        saveDesktopIcons()

        Log.d("MainActivity", "New folder created at ($newX, $newY)")
    }

    private fun uninstallApp(appInfo: AppInfo) {
        try {
            // Check if this is a system app (cannot be uninstalled by regular users)
            val packageInfo = packageManager.getPackageInfo(appInfo.packageName, 0)
            val isSystemApp = packageInfo.applicationInfo?.let { applicationInfo ->
                (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            } ?: false
            
            if (isSystemApp) {
                showNotification("Error", "Cannot uninstall system app: ${appInfo.name}")
                return
            }
            
            // Launch the system uninstall dialog
            val uninstallIntent = Intent(Intent.ACTION_DELETE)
            uninstallIntent.data = "package:${appInfo.packageName}".toUri()
            uninstallIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(uninstallIntent)
            
            // Hide the start menu
            hideStartMenu()
            
        } catch (e: Exception) {
            Log.e("MainActivity", "Error uninstalling app: ${appInfo.packageName}", e)
            showNotification("Error", "Cannot uninstall ${appInfo.name}")
        }
    }

    /**
     * The chosen screensaver, as one of [SaverCatalog]'s ids.
     *
     * Versions up to 2.1.0 stored the spinner's position instead, back when the list was only
     * (None), 3D Pipes and Underwater. That int is translated once and written back as an id,
     * so the list is free to grow and be reordered from here on.
     */
    private fun savedScreensaverId(): String {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.getString(KEY_SELECTED_SCREENSAVER_ID, null)?.let { return it }
        val legacy = prefs.safeGetInt(KEY_SELECTED_SCREENSAVER, -1)
        val id = if (legacy >= 0) SaverCatalog.fromLegacyPosition(legacy) else SaverCatalog.DEFAULT
        prefs.edit { putString(KEY_SELECTED_SCREENSAVER_ID, id) }
        return id
    }

    /**
     * The video behind the Custom... entry, or null if there is none the app can still read -
     * the user can revoke the grant, or delete the file, long after it was picked.
     */
    private fun savedScreensaverVideoUri(): Uri? {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val saved = prefs.getString(KEY_SCREENSAVER_CUSTOM_VIDEO, null) ?: return null
        val uri = saved.toUri()
        val held = contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        if (!held) {
            Log.w("MainActivity", "Lost read access to the custom screensaver video, forgetting it")
            prefs.edit { remove(KEY_SCREENSAVER_CUSTOM_VIDEO) }
            return null
        }
        return uri
    }

    /**
     * The parts of Display Properties still built from Android widgets, in 3.1's clothes:
     * USER's own check box glyph, the black-lined drop-down with its combo button, the
     * scroll-bar slider, single black rules, and 3.1 scroll bars on the lists.
     */
    private fun dressWin31Controls(root: View) {
        val ui = rocks.gorjan.gokixp.winui.WinUi(this, AppTheme.Windows31)
        val divider = AppCompatResources.getDrawable(this, R.drawable.settings_section_divider)?.constantState
        fun walk(view: View) {
            when (view) {
                is android.widget.CheckBox -> view.setButtonDrawable(R.drawable.win31_check)
                is android.widget.Spinner -> view.setBackgroundResource(R.drawable.win31_combo)
                is android.widget.SeekBar -> ui.dressTrackBar(view)
                is EditText -> if (view !is rocks.gorjan.gokixp.winui.dialog.WinEditText) {
                    view.background = ui.fieldBackground()
                }
                is RecyclerView, is android.widget.ScrollView -> themeManager.applyThemedScrollbars(view, AppTheme.Windows31)
            }
            // The etched section rules
            if (view !is ViewGroup && divider != null && view.background?.constantState == divider) {
                view.setBackgroundColor(Color.BLACK)
                view.layoutParams = view.layoutParams.apply { height = (resources.displayMetrics.density).roundToInt().coerceAtLeast(1) }
            }
            if (view is ViewGroup) for (i in 0 until view.childCount) walk(view.getChildAt(i))
        }
        walk(root)
    }

    private fun createAndShowWallpaperDialog(initScreen: String? = null) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        // Get current theme
        val currentTheme = themeManager.getSelectedTheme()
        val themeResId = themeManager.getThemeStyleRes(currentTheme)
        val themedContext = ContextThemeWrapper(this, themeResId)

        // Create Windows-style dialog with themed context and correct theme from start
        val windowsDialog = WindowsDialog(themedContext, initialTheme = currentTheme)
        windowsDialog.setTitle("Display Properties")
        windowsDialog.setWindowSizeToContent()

        // Set theme-appropriate taskbar icon
        val taskbarIcon = getDisplayPropertiesIconForCurrentTheme()
        windowsDialog.setTaskbarIcon(taskbarIcon)

        // Create and set the unified content view using themed inflater
        val themedInflater = LayoutInflater.from(themedContext)
        val contentView = themedInflater.inflate(R.layout.wallpaper_selection_content, null)
        // The dialog's geometry is Windows 98's whatever the shell; only the paint changes.
        (contentView as? WinLayout)?.applySkin(WinSkin.of(currentTheme))
        if (currentTheme is AppTheme.Windows31) dressWin31Controls(contentView)
        windowsDialog.setContentView(contentView)

        // Inflate the theme-appropriate RecyclerView into the container
        val recyclerView = contentView.findViewById<RecyclerView>(R.id.wallpapers_recycler_view)

        // Get references to screen containers
        val wallpaperSelectScreen = contentView.findViewById<View>(R.id.wallpaper_select_screen)
        val screensaverScreen = contentView.findViewById<View>(R.id.wallpaper_screensaver_screen)
        val appearanceScreen = contentView.findViewById<View>(R.id.wallpaper_appearance_screen)
        val settingsScreen = contentView.findViewById<View>(R.id.wallpaper_settings_screen)

        // The tab row. Widths are design pixels off a real Display Properties window; Effects
        // and Web are there for the look of the thing, greyed out as they never had anything
        // to offer here.
        val tabView = contentView.findViewById<WinTabView>(R.id.display_tabs)
        tabView.setTabs(
            listOf(
                WinTabView.Tab("Background", 74),
                WinTabView.Tab("Screen Saver", 81),
                WinTabView.Tab("Appearance", 74),
                WinTabView.Tab("Effects", 49, enabled = false),
                WinTabView.Tab("Web", 46, enabled = false),
                WinTabView.Tab("Settings", 57),
            )
        )
        val tabPages = listOf(
            wallpaperSelectScreen, screensaverScreen, appearanceScreen, null, null, settingsScreen
        )

        fun showScreen(screenToShow: View) {
            val index = tabPages.indexOf(screenToShow).coerceAtLeast(0)
            tabPages.forEachIndexed { i, page ->
                page?.visibility = if (i == index) View.VISIBLE else View.GONE
            }
            tabView.selected = index
        }

        tabView.onTabSelected = { index ->
            tabPages[index]?.let { showScreen(it) }
            playClickSound()
        }


        // Get references to UI elements
        val themeSpinner = contentView.findViewById<android.widget.Spinner>(R.id.theme_spinner)
        val flavourLabel = contentView.findViewById<TextView>(R.id.flavour_label)
        val flavourSpinner = contentView.findViewById<android.widget.Spinner>(R.id.flavour_spinner)
        val gestureBarCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_under_taskbar_checkbox)
        val showAgentCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_agent_checkbox)
        val agentSpinner = contentView.findViewById<android.widget.Spinner>(R.id.agent_spinner)
        val agentAboveWidgetsCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.agent_above_widgets_checkbox)
        val agentAiProviderSpinner = contentView.findViewById<android.widget.Spinner>(R.id.agent_ai_provider_spinner)
        val agentAiKeyInput = contentView.findViewById<EditText>(R.id.agent_ai_key_input)
        val agentAiEnabledCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.agent_ai_enabled_checkbox)
        val agentAiSpeakCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.agent_ai_speak_checkbox)
        val showQuickGlanceCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_quick_glance_checkbox)
        val alignRightCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.quick_glance_align_right_checkbox)
        val showRecycleBinCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_recycle_bin_checkbox)
        val showBriefcaseCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_briefcase_checkbox)
        val showMyComputerCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_my_computer_checkbox)
        val showShortcutArrowOnIcons = contentView.findViewById<android.widget.CheckBox>(R.id.show_shortcut_arrow)
        val tapToHideIconsCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.tap_to_hide_icons_checkbox)
        val tapTaskbarToSearchCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.tap_taskbar_to_search_checkbox)
        val openUrlsInIeCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.open_urls_in_ie_checkbox)
        val showAirQualityCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_air_quality_checkbox)
        val airQualityAttribution = contentView.findViewById<TextView>(R.id.air_quality_attribution)
        val showCursorCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_cursor_checkbox)
        val playEmailSoundCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.play_email_sound_checkbox)
        val showNotificationDotsCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_notification_dots_checkbox)
        val screensaverSelector = contentView.findViewById<android.widget.Spinner>(R.id.screensaver_selector)
        val previewScreensaverVideo = contentView.findViewById<VideoView>(R.id.preview_screensaver_video)
        val previewScreensaverWeb = contentView.findViewById<android.webkit.WebView>(R.id.preview_screensaver_web)
        val previewScreensaverButton = contentView.findViewById<View>(R.id.preview_screensaver_button)
        val customWallpaperButton = contentView.findViewById<View>(R.id.custom_wallpaper_button)

        // Set up theme spinner with appropriate layouts based on current theme.
        // Taken from AppTheme.all() rather than written out again, so a theme that is
        // added or retired there does not have to be remembered here too - which is
        // exactly how "Windows Phone 8" outlived its own removal in this list once.
        val themes = AppTheme.all().map { it.toString() }.toTypedArray()
        val spinnerLayoutId = themeManager.getSpinnerItemLayoutRes(currentTheme)
        val dropdownLayoutId = themeManager.getSpinnerDropdownLayoutRes(currentTheme)

        val spinnerAdapter = android.widget.ArrayAdapter(this, spinnerLayoutId, themes)
        spinnerAdapter.setDropDownViewResource(dropdownLayoutId)
        themeSpinner.adapter = spinnerAdapter

        // Set current theme
        val currentThemeString = currentTheme.toString()
        val themeIndex = themes.indexOf(currentThemeString)
        if (themeIndex != -1) {
            themeSpinner.setSelection(themeIndex)
        }

        // Set up flavour spinner
        val flavours = arrayOf("Windows 95", "Windows 98", "Windows ME", "Windows 2000")
        val flavourValues = mapOf(
            "Windows 95" to "start_banner_95",
            "Windows 98" to "start_banner_98",
            "Windows ME" to "start_banner_me",
            "Windows 2000" to "start_banner_2000"
        )

        val flavourSpinnerAdapter = android.widget.ArrayAdapter(this, spinnerLayoutId, flavours)
        flavourSpinnerAdapter.setDropDownViewResource(dropdownLayoutId)
        flavourSpinner.adapter = flavourSpinnerAdapter

        // Set current flavour from SharedPreferences
        val currentFlavourValue = prefs.getString(KEY_START_BANNER_98, "start_banner_98") ?: "start_banner_98"
        val currentFlavourName = flavourValues.entries.find { it.value == currentFlavourValue }?.key ?: "Windows 98"
        val flavourIndex = flavours.indexOf(currentFlavourName)
        if (flavourIndex != -1) {
            flavourSpinner.setSelection(flavourIndex)
        }

        // Set up Plus! theme spinner
        val plusThemeLabel = contentView.findViewById<TextView>(R.id.plus_theme_label)
        val plusThemeSpinner = contentView.findViewById<android.widget.Spinner>(R.id.plus_theme_spinner)
        val plusThemeDefaults = arrayOf("Default") + themeManager.getAllPlus95Themes().map { it.displayName }.toTypedArray()
        val plusSlugByName = mapOf(
            "Default" to ThemeManager.PLUS95_DEFAULT
        ) + themeManager.getAllPlus95Themes().associate { it.displayName to it.slug }
        val plusSpinnerAdapter = android.widget.ArrayAdapter(this, spinnerLayoutId, plusThemeDefaults)
        plusSpinnerAdapter.setDropDownViewResource(dropdownLayoutId)
        plusThemeSpinner.adapter = plusSpinnerAdapter

        val currentPlusSlug = themeManager.getPlus95Slug()
        val currentPlusName = plusSlugByName.entries.find { it.value == currentPlusSlug }?.key ?: "Default"
        val plusIndex = plusThemeDefaults.indexOf(currentPlusName)
        if (plusIndex != -1) {
            plusThemeSpinner.setSelection(plusIndex)
        }

        // Show/hide flavour + plus spinners based on current theme
        var flavourVisibility = if (shouldShowFlavourSpinner()) View.VISIBLE else View.GONE
        flavourLabel.visibility = flavourVisibility
        flavourSpinner.visibility = flavourVisibility
        plusThemeLabel.visibility = flavourVisibility
        plusThemeSpinner.visibility = flavourVisibility

        // Track pending theme and flavour selections (don't apply immediately)
        var pendingTheme: String? = null
        var pendingFlavour: String? = null
        var pendingPlus95: String? = null

        // Handle flavour selection - just track it, don't apply
        flavourSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>, view: View?, position: Int, id: Long) {
                val selectedFlavour = flavours[position]
                pendingFlavour = flavourValues[selectedFlavour]
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {
                // Do nothing
            }
        }

        // Handle Plus! theme selection - just track it, don't apply
        plusThemeSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>, view: View?, position: Int, id: Long) {
                pendingPlus95 = plusSlugByName[plusThemeDefaults[position]] ?: ThemeManager.PLUS95_DEFAULT
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {
                // Do nothing
            }
        }

        // Set up gesture bar checkbox
        val gestureBarVisible = prefs.getBoolean(KEY_GESTURE_BAR_VISIBLE, true)
        gestureBarCheckbox.isChecked = gestureBarVisible

        gestureBarCheckbox.setOnCheckedChangeListener { _, isChecked ->
            // Save new state to SharedPreferences
            prefs.edit { putBoolean(KEY_GESTURE_BAR_VISIBLE, isChecked) }

            // Apply the change immediately
            val gestureBarBackground = findViewById<View>(R.id.gesture_bar_background)
            gestureBarBackground.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE

            Log.d("MainActivity", "Gesture bar visibility changed to: ${if (isChecked) "VISIBLE" else "INVISIBLE"}")
        }

        // Set up Show Agent checkbox
        showAgentCheckbox.isChecked = isRoverVisible()
        showAgentCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isRoverVisible()) {
                toggleRover()
            }
        }

        // Set up the agent picker - the same list the agent's own context menu offers
        val agents = Agent.ALL_AGENTS
        val agentAdapter = android.widget.ArrayAdapter(this, spinnerLayoutId, agents.map { it.name })
        agentAdapter.setDropDownViewResource(dropdownLayoutId)
        agentSpinner.adapter = agentAdapter
        val shownAgent = if (::agentView.isInitialized) agentView.getCurrentAgent() else Agent.DEFAULT
        agentSpinner.setSelection(agents.indexOf(shownAgent).coerceAtLeast(0))
        agentSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>, view: View?, position: Int, id: Long) {
                val selected = agents[position]
                if (::agentView.isInitialized && selected != agentView.getCurrentAgent()) {
                    agentView.setCurrentAgent(selected)
                    // Keeps the start menu's agent command naming the right character
                    refreshCommandsList()
                    Log.d("MainActivity", "Agent changed to: ${selected.name}")
                }
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {}
        }

        // Set up whether the agent is drawn over or under the desktop widgets
        agentAboveWidgetsCheckbox.isChecked = isAgentAboveWidgets()
        agentAboveWidgetsCheckbox.setOnCheckedChangeListener { _, isChecked ->
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit { putBoolean(KEY_AGENT_ABOVE_WIDGETS, isChecked) }
            applyAgentLayer()
        }

        setupDefaultAppSpinners(contentView, spinnerLayoutId, dropdownLayoutId)

        // Set up the AI side: a key per service, and the two modes it unlocks
        val aiProviders = AiProvider.entries
        val aiProviderAdapter = android.widget.ArrayAdapter(this, spinnerLayoutId, aiProviders.map { it.label })
        aiProviderAdapter.setDropDownViewResource(dropdownLayoutId)
        agentAiProviderSpinner.adapter = aiProviderAdapter

        // Whichever service the key field is currently showing, so a switch doesn't file one
        // service's key under the other
        var keyFieldProvider = AgentAiSettings.provider(this)

        fun syncAiControls() {
            val hasKey = AgentAiSettings.hasApiKey(this)
            agentAiEnabledCheckbox.isEnabled = hasKey
            agentAiEnabledCheckbox.alpha = if (hasKey) 1.0f else 0.5f
            val aiMode = hasKey && agentAiEnabledCheckbox.isChecked
            agentAiSpeakCheckbox.isEnabled = aiMode
            agentAiSpeakCheckbox.alpha = if (aiMode) 1.0f else 0.5f
        }

        agentAiProviderSpinner.setSelection(aiProviders.indexOf(keyFieldProvider).coerceAtLeast(0))
        agentAiKeyInput.setText(AgentAiSettings.apiKey(this, keyFieldProvider))
        agentAiEnabledCheckbox.isChecked = AgentAiSettings.isAiModeChecked(this)
        agentAiSpeakCheckbox.isChecked = AgentAiSettings.readAloud(this)
        syncAiControls()

        agentAiProviderSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>, view: View?, position: Int, id: Long) {
                val selected = aiProviders[position]
                AgentAiSettings.setProvider(this@MainActivity, selected)
                keyFieldProvider = selected
                agentAiKeyInput.setText(AgentAiSettings.apiKey(this@MainActivity, selected))
                syncAiControls()
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {}
        }

        agentAiKeyInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: android.text.Editable?) {
                AgentAiSettings.setApiKey(this@MainActivity, keyFieldProvider, s?.toString() ?: "")
                syncAiControls()
            }
        })

        agentAiEnabledCheckbox.setOnCheckedChangeListener { _, isChecked ->
            AgentAiSettings.setAiModeChecked(this, isChecked)
            syncAiControls()
        }

        agentAiSpeakCheckbox.setOnCheckedChangeListener { _, isChecked ->
            AgentAiSettings.setReadAloud(this, isChecked)
        }

        // Set up Show Quick Glance checkbox
        showQuickGlanceCheckbox.isChecked = isQuickGlanceVisible()
        showQuickGlanceCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isQuickGlanceVisible()) {
                toggleQuickGlance()
            }
        }

        // Set up Align right checkbox (Quick Glance)
        alignRightCheckbox.isChecked =
            if (::quickGlanceWidget.isInitialized) quickGlanceWidget.isAlignRightEnabled() else false
        alignRightCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (::quickGlanceWidget.isInitialized && isChecked != quickGlanceWidget.isAlignRightEnabled()) {
                quickGlanceWidget.setAlignRight(isChecked)
            }
        }

        // Set up Show My Briefcase checkbox
        showBriefcaseCheckbox.isChecked = isBriefcaseVisible()
        showBriefcaseCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isBriefcaseVisible()) {
                toggleBriefcase()
            }
        }

        // Set up Show Recycle Bin checkbox
        showRecycleBinCheckbox.isChecked = isRecycleBinVisible()
        showRecycleBinCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isRecycleBinVisible()) {
                toggleRecycleBin()
            }
        }

        // Set up Show My Computer checkbox
        showMyComputerCheckbox.isChecked = isMyComputerVisible()
        showMyComputerCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isMyComputerVisible()) {
                toggleMyComputer()
            }
        }

        // Set up Show Shortcut Arrow checkbox
        showShortcutArrowOnIcons.isChecked = isShortcutArrowVisible()
        showShortcutArrowOnIcons.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isShortcutArrowVisible()) {
                toggleShortcutArrow()
            }
        }

        // Set up Tap Taskbar To Search checkbox
        tapTaskbarToSearchCheckbox.isChecked = isTapTaskbarToSearchEnabled()
        tapTaskbarToSearchCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_TAP_TASKBAR_TO_SEARCH, isChecked) }
        }

        // Set up Tap Desktop To Hide Icons checkbox
        tapToHideIconsCheckbox.isChecked = isTapToHideIconsEnabled()
        tapToHideIconsCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_TAP_TO_HIDE_ICONS, isChecked) }
            Log.d("MainActivity", "Tap to hide icons changed to: $isChecked")
            // If disabling while icons are hidden, restore them so the user isn't stuck.
            if (!isChecked && areDesktopIconsHidden) {
                toggleDesktopIconsVisibility()
            }
        }

        // Set up Open Desktop URLs In Internet Explorer checkbox
        openUrlsInIeCheckbox.isChecked = isOpenUrlsInIeEnabled()
        openUrlsInIeCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_OPEN_URLS_IN_IE, isChecked) }
            Log.d("MainActivity", "Open URLs in IE changed to: $isChecked")
        }

        // Set up Show Air Quality checkbox (opt-in; default off)
        showAirQualityCheckbox.isChecked = isShowAqiEnabled()
        showAirQualityCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_SHOW_AQI, isChecked) }
            Log.d("MainActivity", "Show air quality changed to: $isChecked")
            val aqiContainer = findViewById<LinearLayout>(R.id.aqi_container)
            if (isChecked) {
                // Turned on: show cached value now and pull fresh data.
                aqiContainer?.visibility = View.VISIBLE
                getCachedAqi()?.let { if (isAqiDataFresh(90)) updateAqiDisplay(it) }
                refreshAqiData()
            } else {
                // Turned off: hide the taskbar indicator immediately.
                aqiContainer?.visibility = View.GONE
            }
            // Keep the Quick Glance tile in sync.
            if (::quickGlanceWidget.isInitialized) {
                quickGlanceWidget.refreshData()
            }
        }

        // Make "AirCare" in the attribution a link to the AirCare website.
        airQualityAttribution?.let { attribution ->
            val fullText = "(provided by AirCare)"
            val linkStart = fullText.indexOf("AirCare")
            val spannable = android.text.SpannableString(fullText)
            if (linkStart >= 0) {
                val clickable = object : android.text.style.ClickableSpan() {
                    override fun onClick(widget: View) {
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(AIRCARE_URL)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Error opening AirCare link", e)
                        }
                    }

                    override fun updateDrawState(ds: android.text.TextPaint) {
                        super.updateDrawState(ds)
                        ds.color = "#0000EE".toColorInt()
                        ds.isUnderlineText = true
                    }
                }
                spannable.setSpan(clickable, linkStart, linkStart + "AirCare".length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            attribution.text = spannable
            attribution.movementMethod = android.text.method.LinkMovementMethod.getInstance()
        }

        // Set up Show Cursor checkbox
        showCursorCheckbox.isChecked = isCursorVisible()
        showCursorCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isCursorVisible()) {
                toggleCursorVisibility()
            }
        }

        // Set up Play Email Sound checkbox
        val playEmailSoundEnabled = prefs.getBoolean(KEY_PLAY_EMAIL_SOUND, true)
        playEmailSoundCheckbox.isChecked = playEmailSoundEnabled

        // Set up email permission error text
        val emailPermissionError = contentView.findViewById<TextView>(R.id.email_permission_error)
        emailPermissionError.paintFlags = emailPermissionError.paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
        emailPermissionError.setOnClickListener {
            val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
            startActivity(intent)
        }

        // Update email error visibility
        val updateEmailPermissionErrorFunc = {
            emailPermissionError.visibility = if (playEmailSoundCheckbox.isChecked && !isNotificationListenerEnabled()) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
        // Store reference for use in onResume
        updateEmailPermissionError = updateEmailPermissionErrorFunc
        updateEmailPermissionErrorFunc()

        playEmailSoundCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_PLAY_EMAIL_SOUND, isChecked) }
            Log.d("MainActivity", "Play email sound changed to: $isChecked")
            updateEmailPermissionErrorFunc()
        }

        // Set up Show Notification Dots checkbox
        val showNotificationDotsEnabled = prefs.getBoolean(KEY_SHOW_NOTIFICATION_DOTS, true)
        showNotificationDotsCheckbox.isChecked = showNotificationDotsEnabled

        // Set up notification dots permission error text
        val notificationDotsPermissionError = contentView.findViewById<TextView>(R.id.notification_dots_permission_error)
        notificationDotsPermissionError.paintFlags = notificationDotsPermissionError.paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
        notificationDotsPermissionError.setOnClickListener {
            val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
            startActivity(intent)
        }

        // Update notification dots error visibility
        val updateNotificationDotsPermissionErrorFunc = {
            notificationDotsPermissionError.visibility = if (showNotificationDotsCheckbox.isChecked && !isNotificationListenerEnabled()) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
        // Store reference for use in onResume
        updateNotificationDotsPermissionError = updateNotificationDotsPermissionErrorFunc
        updateNotificationDotsPermissionErrorFunc()

        showNotificationDotsCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_SHOW_NOTIFICATION_DOTS, isChecked) }
            Log.d("MainActivity", "Show notification dots changed to: $isChecked")
            updateNotificationDotsPermissionErrorFunc()
            // Update notification dots immediately
            updateNotificationDots()
        }

        // Set up Backup & Restore - what the Registry Editor's bottom-left corner used to
        // be. Export and Import act at once rather than waiting on OK, like everything
        // else on this page; the checkbox only arms the hourly sync, which is driven from
        // onCreate and keeps running with this window shut.
        val exportSettingsButton = contentView.findViewById<TextView>(R.id.export_settings_button)
        val importSettingsButton = contentView.findViewById<TextView>(R.id.import_settings_button)
        val autoSyncDriveCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.auto_sync_drive_checkbox)
        val lastDriveSyncText = contentView.findViewById<TextView>(R.id.last_drive_sync_text)

        val updateLastDriveSyncTextFunc = { lastDriveSyncText.text = describeLastDriveSync() }
        // Stored for the sync timer, which finishes long after this runs
        updateLastDriveSyncText = updateLastDriveSyncTextFunc
        updateLastDriveSyncTextFunc()

        exportSettingsButton.setOnClickListener {
            playClickSound()
            askWhereToBackUp(
                title = "Export Settings",
                message = "Where would you like to export your settings?",
                toLocalFile = { exportToLocalFile(prefs) },
                toGoogleDrive = { exportToGoogleDrive(prefs) }
            )
        }

        importSettingsButton.setOnClickListener {
            playClickSound()
            askWhereToBackUp(
                title = "Import Settings",
                message = "Where would you like to import your settings from?",
                toLocalFile = { importFromLocalFile() },
                toGoogleDrive = { importFromGoogleDrive() }
            )
        }

        autoSyncDriveCheckbox.isChecked = prefs.getBoolean(KEY_AUTO_SYNC_GOOGLE_DRIVE, false)
        autoSyncDriveCheckbox.setOnCheckedChangeListener { _, isChecked ->
            playClickSound()
            prefs.edit { putBoolean(KEY_AUTO_SYNC_GOOGLE_DRIVE, isChecked) }
            // Turning it on syncs straight away, so say so until that comes back. Only
            // when there is an account to sync to, though: without one this opens the
            // sign-in flow instead, which the user may well walk away from.
            if (isChecked && googleDriveHelper.isSignedIn()) lastDriveSyncText.text = "Syncing..."
            handleAutoSyncChanged(isChecked)
        }

        // Set up Show Christmas Lights checkbox
        val showChristmasLightsCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_christmas_lights_checkbox)
        val christmasLightsEnabled = prefs.getBoolean(KEY_CHRISTMAS_LIGHTS_VISIBLE, false)
        showChristmasLightsCheckbox.isChecked = christmasLightsEnabled

        // Set up Christmas Lights margin slider
        val christmasLightsMarginContainer = contentView.findViewById<LinearLayout>(R.id.christmas_lights_margin_container)
        val christmasLightsMarginSlider = contentView.findViewById<android.widget.SeekBar>(R.id.christmas_lights_margin_slider)
        val christmasLightsMarginValue = contentView.findViewById<TextView>(R.id.christmas_lights_margin_value)

        // Load saved margin value
        val savedMargin = prefs.getSafeInt(KEY_CHRISTMAS_LIGHTS_MARGIN, 0)
        christmasLightsMarginSlider.progress = savedMargin
        christmasLightsMarginValue.text = savedMargin.toString()

        // Show/hide slider based on checkbox state
        christmasLightsMarginContainer.visibility = if (christmasLightsEnabled) View.VISIBLE else View.GONE

        // Handle slider changes
        christmasLightsMarginSlider.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                // Update the value display
                christmasLightsMarginValue.text = progress.toString()

                // Save to SharedPreferences
                prefs.edit { putInt(KEY_CHRISTMAS_LIGHTS_MARGIN, progress) }

                // Apply margin immediately if lights are visible
                val container = findViewById<LinearLayout>(R.id.christmas_lights)
                val layoutParams = container.layoutParams as RelativeLayout.LayoutParams
                layoutParams.topMargin = (progress * resources.displayMetrics.density).toInt()
                container.layoutParams = layoutParams

                Log.d("MainActivity", "Christmas lights margin changed to: ${progress}dp")
            }

            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
        })

        val showMm2CarsCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.show_mm2_cars_checkbox)
        showMm2CarsCheckbox.isChecked = prefs.getBoolean(KEY_MM2_CARS_VISIBLE, false)
        showMm2CarsCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_MM2_CARS_VISIBLE, isChecked) }
            if (isChecked) initializeTaskbarCars() else cleanupTaskbarCars()
        }

        showChristmasLightsCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_CHRISTMAS_LIGHTS_VISIBLE, isChecked) }
            Log.d("MainActivity", "Show Christmas lights changed to: $isChecked")

            // Show/hide margin slider
            christmasLightsMarginContainer.visibility = if (isChecked) View.VISIBLE else View.GONE

            // Apply the change immediately
            if (isChecked) {
                initializeChristmasLights()
            } else {
                cleanupChristmasLights()
            }
        }

        // Set up Taskbar Height Slider
        val taskbarHeightSlider = contentView.findViewById<android.widget.SeekBar>(R.id.taskbar_height_slider)
        val taskbarHeightValue = contentView.findViewById<TextView>(R.id.taskbar_height_value)

        // Load current offset from SharedPreferences (range -30 to +30, slider range 0-60)
        val currentOffset = prefs.safeGetInt(KEY_TASKBAR_HEIGHT_OFFSET, 0)
        taskbarHeightSlider.progress = currentOffset + 30 // Convert from -30..30 to 0..60
        taskbarHeightValue.text = currentOffset.toString()

        // Track pending offset value (for OK/Apply buttons)
        var pendingTaskbarOffset: Int? = null

        // Handle slider changes
        taskbarHeightSlider.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                // Convert slider value (0-60) to offset (-30 to +30)
                val offset = progress - 30
                taskbarHeightValue.text = offset.toString()
                pendingTaskbarOffset = offset

                // Save to SharedPreferences
                prefs.edit { putInt(KEY_TASKBAR_HEIGHT_OFFSET, offset) }

                // Apply immediately
                applyTaskbarHeightOffset(offset)

                Log.d("MainActivity", "Taskbar height offset changed to: $offset")
            }

            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
        })

        // Set up Widget Size slider: 50%..150% in steps of 5, applied live
        val widgetScaleSlider = contentView.findViewById<android.widget.SeekBar>(R.id.widget_scale_slider)
        val widgetScaleValue = contentView.findViewById<TextView>(R.id.widget_scale_value)
        val currentWidgetPercent = (desktopWidgetManager.widgetScale * 100).roundToInt()
        widgetScaleSlider.progress = (currentWidgetPercent - 50) / 5
        widgetScaleValue.text = "$currentWidgetPercent%"
        widgetScaleSlider.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val percent = 50 + progress * 5
                widgetScaleValue.text = "$percent%"
                desktopWidgetManager.setWidgetScale(percent / 100f)
            }

            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
        })

        // Set up UI Size slider: 50%..150% in steps of 5. Unlike the sliders above it only takes
        // effect on OK/Apply, because the density can only change by recreating the activity.
        val uiScaleSlider = contentView.findViewById<android.widget.SeekBar>(R.id.ui_scale_slider)
        val uiScaleValue = contentView.findViewById<TextView>(R.id.ui_scale_value)
        val savedUiScale = UiScale.clamp(prefs.safeGetInt(KEY_UI_SCALE_PERCENT, UiScale.DEFAULT_PERCENT))
        uiScaleSlider.progress = (savedUiScale - UiScale.MIN_PERCENT) / UiScale.STEP_PERCENT
        uiScaleValue.text = "$savedUiScale%"
        var pendingUiScale = savedUiScale
        uiScaleSlider.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                pendingUiScale = UiScale.MIN_PERCENT + progress * UiScale.STEP_PERCENT
                uiScaleValue.text = "$pendingUiScale%"
            }

            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
        })

        // Set up Slide Desktop Wallpaper checkbox + duration slider
        val slideWallpaperCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.slide_wallpaper_checkbox)
        val slideWallpaperDurationContainer = contentView.findViewById<LinearLayout>(R.id.slide_wallpaper_duration_container)
        val slideWallpaperDurationSlider = contentView.findViewById<android.widget.SeekBar>(R.id.slide_wallpaper_duration_slider)
        val slideWallpaperDurationValue = contentView.findViewById<TextView>(R.id.slide_wallpaper_duration_value)

        val slideWallpaperEnabled = prefs.getBoolean(KEY_SLIDE_WALLPAPER_ENABLED, false)
        val slideWallpaperDuration = prefs.safeGetInt(KEY_SLIDE_WALLPAPER_DURATION, DEFAULT_SLIDE_WALLPAPER_DURATION)
        slideWallpaperCheckbox.isChecked = slideWallpaperEnabled
        slideWallpaperDurationSlider.progress = slideWallpaperDuration
        slideWallpaperDurationValue.text = "${slideWallpaperDuration}s"
        slideWallpaperDurationContainer.visibility = if (slideWallpaperEnabled) View.VISIBLE else View.GONE

        slideWallpaperCheckbox.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(KEY_SLIDE_WALLPAPER_ENABLED, isChecked) }
            slideWallpaperDurationContainer.visibility = if (isChecked) View.VISIBLE else View.GONE
            if (isChecked) startWallpaperSlideIfEnabled() else stopWallpaperSlide()
            Log.d("MainActivity", "Slide desktop wallpaper changed to: $isChecked")
        }

        slideWallpaperDurationSlider.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                val seconds = progress.coerceIn(10, 60) // slider range 10s–60s
                slideWallpaperDurationValue.text = "${seconds}s"
                prefs.edit { putInt(KEY_SLIDE_WALLPAPER_DURATION, seconds) }
                // Restart with the new duration if the slide is currently running
                if (wallpaperSlideRunnable != null) startWallpaperSlideIfEnabled()
                Log.d("MainActivity", "Slide wallpaper duration changed to: ${seconds}s")
            }

            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
        })

        // Set up Screensaver Selector
        val screensaverAdapter = android.widget.ArrayAdapter(this, R.layout.spinner_item_screensaver, SaverCatalog.labels)
        screensaverAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item_screensaver)
        screensaverSelector.adapter = screensaverAdapter

        // Load saved screensaver selection (default to 3D Pipes for backward compatibility)
        val selectedScreensaver = savedScreensaverId()
        screensaverSelector.setSelection(SaverCatalog.positionOf(selectedScreensaver))

        // Track pending screensaver selection (don't save immediately)
        var pendingScreensaverSelection: String = selectedScreensaver
        var pendingScreensaverVideo: Uri? = savedScreensaverVideoUri()

        // Show whichever screensaver is picked in the dialog's little monitor: a video in the
        // VideoView, one of the savers ported from winos in the WebView, and nothing for (None).
        fun showPreview(saverId: String) {
            val saver = SaverCatalog.byId(saverId)
            val videoUri = when (saver.kind) {
                SaverCatalog.Kind.VIDEO -> "android.resource://${packageName}/${R.raw.screensaver_underwater}".toUri()
                SaverCatalog.Kind.CUSTOM_VIDEO -> pendingScreensaverVideo
                else -> null
            }

            previewScreensaverVideo.stopPlayback()
            previewScreensaverVideo.visibility = View.INVISIBLE
            ScreensaverManager.stopWebSaver(previewScreensaverWeb)
            previewScreensaverWeb.visibility = View.INVISIBLE

            if (videoUri != null) {
                previewScreensaverVideo.setVideoURI(videoUri)
                previewScreensaverVideo.visibility = View.VISIBLE
                previewScreensaverVideo.setOnPreparedListener { mediaPlayer ->
                    mediaPlayer.isLooping = true
                    mediaPlayer.start()
                }
                // Start the VideoView to begin preparing and playing the video
                previewScreensaverVideo.start()
            } else if (saver.kind == SaverCatalog.Kind.WEB) {
                previewScreensaverWeb.visibility = View.VISIBLE
                ScreensaverManager.startWebSaver(previewScreensaverWeb, saver.id, preview = true)
            }
        }

        // Every way out of this dialog goes through here: the preview WebView has to be
        // destroyed rather than dropped, and a video picker still out there must not come
        // back to views that have gone.
        fun releaseScreensaverPreview() {
            onScreensaverVideoPicked = null
            previewScreensaverVideo.stopPlayback()
            ScreensaverManager.releaseWebSaver(previewScreensaverWeb)
        }

        // Play initial preview
        showPreview(selectedScreensaver)

        // Spinner.setSelection() only takes effect on the next layout pass, so the listener
        // below can still hear the saved selection once before the user has touched anything.
        // Only a move away from it is a choice, which is what may open the video picker.
        var shownScreensaverPosition = SaverCatalog.positionOf(selectedScreensaver)

        // Handle screensaver selection changes
        screensaverSelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                val previousPosition = shownScreensaverPosition
                shownScreensaverPosition = position
                val saver = SaverCatalog.at(position)
                pendingScreensaverSelection = saver.id

                // Custom... asks for a video the first time it is picked, and every time it is
                // picked again afterwards. Backing out of the picker leaves the old choice alone.
                if (saver.kind == SaverCatalog.Kind.CUSTOM_VIDEO && position != previousPosition) {
                    onScreensaverVideoPicked = { pickedUri ->
                        if (pickedUri != null) {
                            pendingScreensaverVideo = pickedUri
                            showPreview(saver.id)
                        } else if (pendingScreensaverVideo == null) {
                            // Backed out with nothing to play - go back to what was picked before
                            shownScreensaverPosition = previousPosition
                            pendingScreensaverSelection = SaverCatalog.at(previousPosition).id
                            screensaverSelector.setSelection(previousPosition)
                        } else {
                            // Backed out but an earlier video is still there, so keep playing it
                            showPreview(saver.id)
                        }
                    }
                    screensaverVideoPickerLauncher.launch(arrayOf("video/*"))
                    return
                }

                showPreview(saver.id)
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {
                // Do nothing
            }
        }

        // Set up Preview Screensaver button
        previewScreensaverButton.setOnClickListener {
            if (::screensaverManager.isInitialized && pendingScreensaverSelection != SaverCatalog.NONE) {
                // Shows the pending pick without making it the chosen one - only OK and Apply do that
                screensaverManager.showScreensaver(pendingScreensaverSelection, pendingScreensaverVideo)
            }
        }

        // Set up Screensaver Timeout EditText
        val screensaverTimeoutInput = contentView.findViewById<EditText>(R.id.preview_screensaver_timeout_time)

        // Load saved timeout (default to 30 seconds)
        val savedTimeout = prefs.safeGetInt(KEY_SCREENSAVER_TIMEOUT, DEFAULT_SCREENSAVER_TIMEOUT)
        screensaverTimeoutInput.setText(savedTimeout.toString())

        // Track pending timeout value (don't save immediately)
        var pendingScreensaverTimeout: Int = savedTimeout

        // Handle text changes
        screensaverTimeoutInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                // Out of range is held to the nearest end rather than dropped. Dropped, typing
                // 300 quietly kept whatever was there before, and the saver kept coming back.
                val value = s.toString().toIntOrNull()
                pendingScreensaverTimeout = value?.coerceIn(SCREENSAVER_TIMEOUT_RANGE) ?: DEFAULT_SCREENSAVER_TIMEOUT
            }
        })

        // The spin box beside the field, held to the same range a typed value is.
        val screensaverTimeoutSpin = contentView.findViewById<WinSpinButtons>(R.id.screensaver_timeout_spin)
        fun nudgeScreensaverTimeout(by: Int) {
            val current = screensaverTimeoutInput.text.toString().toIntOrNull() ?: pendingScreensaverTimeout
            screensaverTimeoutInput.setText((current + by).coerceIn(SCREENSAVER_TIMEOUT_RANGE).toString())
            screensaverTimeoutInput.setSelection(screensaverTimeoutInput.text?.length ?: 0)
        }
        screensaverTimeoutSpin.onUp = { nudgeScreensaverTimeout(1) }
        screensaverTimeoutSpin.onDown = { nudgeScreensaverTimeout(-1) }

        // Note: the Browse (custom wallpaper) button handler is set up later, after the
        // preview ImageView exists, so a picked image can update the live preview.

        // Apply fonts based on selected theme
        applyThemeFontsToDialog(contentView)

        // Create the dialog container without interfering with system UI
        // Handle theme selection - just track it and update UI, don't apply
        themeSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>, view: View?, position: Int, id: Long) {
                val selectedTheme = themes[position]
                pendingTheme = selectedTheme

                flavourVisibility = if (shouldShowFlavourSpinner(AppTheme.fromString(pendingTheme))) View.VISIBLE else View.GONE
                // Update flavour spinner visibility based on selected theme
                flavourLabel.visibility = flavourVisibility
                flavourSpinner.visibility = flavourVisibility
                plusThemeLabel.visibility = flavourVisibility
                plusThemeSpinner.visibility = flavourVisibility
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {
                // Do nothing
            }
        }

        // Set up window control handlers
        windowsDialog.setOnMinimizeListener {
        }

        windowsDialog.setOnMaximizeListener {
            // For now, do nothing (could implement maximize later)
        }

        // Closing from the title bar or the back button skips the OK and Cancel handlers
        windowsDialog.setOnCloseListener {
            releaseScreensaverPreview()
        }

        // Set up list layout for wallpapers
        recyclerView.layoutManager = LinearLayoutManager(this)

        // Load wallpapers
        val wallpapers = loadWallpapers()

        // Track selected wallpaper for preview
        var selectedWallpaper: WallpaperItem? = null

        // Track a custom image picked via Browse (mutually exclusive with selectedWallpaper)
        var pickedCustomUri: Uri? = null

        // Clear any stale picker callbacks from a previous dialog instance
        onWallpaperImagePicked = null
        onScreensaverVideoPicked = null

        // Get wallpaper preview ImageView
        val wallpaperPreview = contentView.findViewById<ImageView>(R.id.wallpaper_preview)
        // The monitor mockup the preview goes in is 138x102dp - see
        // wallpaper_selection_content.xml. Nothing here draws a wallpaper bigger than that.
        val previewPx = (138 * resources.displayMetrics.density).toInt()

        // Load and display current wallpaper in preview
        val (pathKey, uriKey) = getCurrentThemeWallpaperKeys()
        var currentWallpaperPath = prefs.getString(pathKey, null) ?: getDefaultWallpaperForTheme()

        // Track the horizontal focus point [0,1] used to pan the wallpaper.
        // 0.5 == centered (CENTER_CROP). Lower => show more left, higher => show more right.
        val focusXKey = getCurrentThemeWallpaperFocusXKey()
        var currentFocusX = prefs.getSafeFloat(focusXKey, 0.5f)

        // Sets the preview scaleType and applies the current focus when appropriate.
        // "(m)" wallpapers stay FIT_CENTER (no cropping, dragging is disabled for them).
        fun configurePreviewForCurrent(isMinimized: Boolean) {
            if (isMinimized) {
                wallpaperPreview.scaleType = ImageView.ScaleType.FIT_CENTER
            } else {
                applyWallpaperFocusXToImageView(wallpaperPreview, currentFocusX)
            }
        }

        // Check if there's a custom wallpaper URI first
        val customWallpaperUri = prefs.getString(uriKey, null)
        if (customWallpaperUri != null) {
            // Load custom wallpaper from URI (downsampled to preview size to avoid huge bitmaps)
            try {
                val uri = customWallpaperUri.toUri()
                val previewPx = (160 * resources.displayMetrics.density).toInt()
                val bitmap = decodeSampledBitmapFromUri(uri, previewPx, previewPx)
                if (bitmap != null) {
                    wallpaperPreview.setImageDrawable(bitmap.toDrawable(resources))
                    configurePreviewForCurrent(isMinimized = false)
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Failed to load custom wallpaper for preview: $customWallpaperUri", e)
            }
        } else {
            // Load built-in wallpaper from assets
            try {
                // Sampled down to the monitor mockup it goes in, like every other preview.
                val currentDrawable = loadWallpaperPreview(currentWallpaperPath, previewPx)
                if (currentDrawable != null) {
                    wallpaperPreview.setImageDrawable(currentDrawable)
                    configurePreviewForCurrent(isMinimized = currentWallpaperPath.contains("(m)"))
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Failed to load current wallpaper for preview: $currentWallpaperPath", e)
            }
        }

        // Horizontal drag on the preview pans the wallpaper live (preview + launcher).
        var dragStartRawX = 0f
        var dragStartFocusX = 0.5f
        var dragScaledImgWidthPx = 0f
        wallpaperPreview.setOnTouchListener { v, event ->
            if (wallpaperPreview.scaleType != ImageView.ScaleType.MATRIX) return@setOnTouchListener false
            val drawable = wallpaperPreview.drawable ?: return@setOnTouchListener false
            val imgW = drawable.intrinsicWidth.toFloat()
            val imgH = drawable.intrinsicHeight.toFloat()
            val vw = wallpaperPreview.width.toFloat()
            val vh = wallpaperPreview.height.toFloat()
            if (imgW <= 0f || imgH <= 0f || vw <= 0f || vh <= 0f) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartRawX = event.rawX
                    dragStartFocusX = currentFocusX
                    dragScaledImgWidthPx = maxOf(vw / imgW, vh / imgH) * imgW
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragScaledImgWidthPx > 0f) {
                        val dx = event.rawX - dragStartRawX
                        val focusDelta = -dx / dragScaledImgWidthPx
                        currentFocusX = (dragStartFocusX + focusDelta).coerceIn(0f, 1f)
                        applyWallpaperFocusXToImageView(wallpaperPreview, currentFocusX)
                        val launcherWallpaper = findViewById<RelativeLayout>(R.id.main_background)
                            ?.findViewWithTag<ImageView>("wallpaper")
                        if (launcherWallpaper != null) {
                            applyWallpaperFocusXToImageView(launcherWallpaper, currentFocusX)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.edit { putFloat(focusXKey, currentFocusX) }
                    true
                }
                else -> false
            }
        }

        // Get button references
        val okButton = contentView.findViewById<View>(R.id.wallpaper_ok_button)
        val cancelButton = contentView.findViewById<View>(R.id.wallpaper_cancel_button)
        val applyButton = contentView.findViewById<View>(R.id.wallpaper_apply_button)

        val adapter = WallpaperAdapter(wallpapers) { wallpaper ->
            // Preview the wallpaper instead of showing target dialog immediately
            selectedWallpaper = wallpaper
            pickedCustomUri = null
            // Decoded here rather than carried by every row: one preview is on screen at a
            // time, and the other seventy-one would be pictures nothing is looking at.
            wallpaperPreview.setImageDrawable(
                wallpaper.drawable ?: wallpaper.filePath?.let {
                    loadWallpaperPreview(it, previewPx)
                }
            )
            configurePreviewForCurrent(isMinimized = wallpaper.name.contains("(m)"))
            playClickSound()
        }
        recyclerView.adapter = adapter

        // Shows a picked image in the live preview and holds it until OK or Apply.
        fun previewPickedImage(uri: Uri) {
            try {
                val previewPx = (160 * resources.displayMetrics.density).toInt()
                val bitmap = decodeSampledBitmapFromUri(uri, previewPx, previewPx)
                if (bitmap != null) {
                    selectedWallpaper = null
                    pickedCustomUri = uri
                    currentFocusX = 0.5f
                    wallpaperPreview.setImageDrawable(bitmap.toDrawable(resources))
                    // Custom images support panning/cropping like built-in ones
                    configurePreviewForCurrent(isMinimized = false)
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Failed to load picked wallpaper for preview: $uri", e)
            }
        }

        // Browse button: pick a custom image and show it in the live preview immediately.
        customWallpaperButton.setOnClickListener {
            playClickSound()
            onWallpaperImagePicked = { uri -> previewPickedImage(uri) }
            imagePickerLauncher.launch("image/*")
        }

        // Color button: a solid colour, written out as a small JPG so it goes through the same
        // path as a picked image - the launcher, the phone's home screen and its lock screen.
        contentView.findViewById<View>(R.id.color_wallpaper_button).setOnClickListener {
            playClickSound()
            showSolidColorPickerDialog(lastSolidWallpaperColor(pickedCustomUri)) { color ->
                val file = writeSolidColorWallpaper(color)
                if (file != null) previewPickedImage(Uri.fromFile(file))
            }
        }

        // Set up OK button - apply theme/flavour changes, show target dialog if wallpaper changed, then close
        okButton.setOnClickListener {
            playClickSound()

            // Apply pending Plus! theme first so wallpaper/cursor/sound pick up its overrides
            if (pendingPlus95 != null && pendingPlus95 != themeManager.getPlus95Slug()) {
                applyPlus95Theme(pendingPlus95!!)
            }

            // Apply pending theme changes
            if (pendingTheme != null && pendingTheme != currentTheme.toString()) {
                prefs.edit {
                    putString("selected_theme", pendingTheme)
                    // Switching away from Classic resets the Plus! slug to "default"
                    if (AppTheme.fromString(pendingTheme) !is AppTheme.WindowsClassic) {
                        putString(ThemeManager.KEY_PLUS95_THEME, ThemeManager.PLUS95_DEFAULT)
                    }
                }
                applyTheme(pendingTheme!!)
            }

            // Apply pending flavour changes
            if (pendingFlavour != null && pendingFlavour != currentFlavourValue) {
                prefs.edit { putString(KEY_START_BANNER_98, pendingFlavour) }
                val startMenuContent = findViewById<View>(R.id.start_menu_content)
                val bannerFrame = startMenuContent?.findViewById<android.widget.FrameLayout>(R.id.start_banner_frame)
                bannerFrame?.let { frame ->
                    loadCurrentStartBanner(frame)
                }
            }

            // Apply pending taskbar height offset
            if (pendingTaskbarOffset != null) {
                prefs.edit {putInt(KEY_TASKBAR_HEIGHT_OFFSET, pendingTaskbarOffset!!) }
                applyTaskbarHeightOffset(pendingTaskbarOffset!!)
            }

            // Apply pending screensaver selection
            prefs.edit {
                putString(KEY_SELECTED_SCREENSAVER_ID, pendingScreensaverSelection)
                putString(KEY_SCREENSAVER_CUSTOM_VIDEO, pendingScreensaverVideo?.toString())
            }
            if (::screensaverManager.isInitialized) {
                screensaverManager.setCustomVideoUri(pendingScreensaverVideo)
                screensaverManager.setSelectedScreensaver(pendingScreensaverSelection)
            }

            // Apply pending screensaver timeout
            prefs.edit { putInt(KEY_SCREENSAVER_TIMEOUT, pendingScreensaverTimeout) }
            if (::screensaverManager.isInitialized) {
                screensaverManager.setInactivityTimeout(pendingScreensaverTimeout)
            }

            currentWallpaperPath = prefs.getString(pathKey, null) ?: getDefaultWallpaperForTheme()

            // Apply wallpaper if changed
            if (pickedCustomUri != null) {
                handleSelectedImage(pickedCustomUri!!)
            } else if (selectedWallpaper != null) {
                showWallpaperTargetDialog(selectedWallpaper)
            }

            releaseScreensaverPreview()
            floatingWindowManager.removeWindow(windowsDialog)
            applyUiScaleIfChanged(pendingUiScale)
        }

        // Set up Cancel button - close without applying
        cancelButton.setOnClickListener {
            playClickSound()
            // Restore the saved screensaver selection if it was changed during preview
            if (::screensaverManager.isInitialized) {
                screensaverManager.setCustomVideoUri(savedScreensaverVideoUri())
                screensaverManager.setSelectedScreensaver(savedScreensaverId())
            }
            releaseScreensaverPreview()
            floatingWindowManager.removeWindow(windowsDialog)
        }

        // Set up Apply button - apply theme/flavour and wallpaper, but don't close
        applyButton.setOnClickListener {
            playClickSound()

            // Apply pending Plus! theme first
            if (pendingPlus95 != null && pendingPlus95 != themeManager.getPlus95Slug()) {
                applyPlus95Theme(pendingPlus95!!)
                pendingPlus95 = null
            }

            // Apply pending theme changes
            if (pendingTheme != null && pendingTheme != currentTheme.toString()) {
                prefs.edit {
                    putString("selected_theme", pendingTheme)
                    if (AppTheme.fromString(pendingTheme) !is AppTheme.WindowsClassic) {
                        putString(ThemeManager.KEY_PLUS95_THEME, ThemeManager.PLUS95_DEFAULT)
                    }
                }
                applyTheme(pendingTheme!!)
                pendingTheme = null // Clear after applying
            }

            // Apply pending flavour changes
            if (pendingFlavour != null && pendingFlavour != currentFlavourValue) {
                prefs.edit { putString(KEY_START_BANNER_98, pendingFlavour) }
                val startMenuContent = findViewById<View>(R.id.start_menu_content)
                val bannerFrame = startMenuContent?.findViewById<android.widget.FrameLayout>(R.id.start_banner_frame)
                bannerFrame?.let { frame ->
                    loadCurrentStartBanner(frame)
                }
                pendingFlavour = null // Clear after applying
            }

            // Apply pending taskbar height offset
            if (pendingTaskbarOffset != null) {
                prefs.edit {putInt(KEY_TASKBAR_HEIGHT_OFFSET, pendingTaskbarOffset!!) }
                applyTaskbarHeightOffset(pendingTaskbarOffset!!)
                pendingTaskbarOffset = null // Clear after applying
            }

            // Apply pending screensaver selection
            prefs.edit {
                putString(KEY_SELECTED_SCREENSAVER_ID, pendingScreensaverSelection)
                putString(KEY_SCREENSAVER_CUSTOM_VIDEO, pendingScreensaverVideo?.toString())
            }
            if (::screensaverManager.isInitialized) {
                screensaverManager.setCustomVideoUri(pendingScreensaverVideo)
                screensaverManager.setSelectedScreensaver(pendingScreensaverSelection)
            }

            // Apply pending screensaver timeout
            prefs.edit { putInt(KEY_SCREENSAVER_TIMEOUT, pendingScreensaverTimeout) }
            if (::screensaverManager.isInitialized) {
                screensaverManager.setInactivityTimeout(pendingScreensaverTimeout)
            }

            // Apply wallpaper if changed
            if (pickedCustomUri != null) {
                handleSelectedImage(pickedCustomUri!!)
                pickedCustomUri = null
            } else if (selectedWallpaper != null) {
                showWallpaperTargetDialog(selectedWallpaper)
                // Update current wallpaper path after applying
                selectedWallpaper = null
            }

            applyUiScaleIfChanged(pendingUiScale)
        }

        // Show as floating window
        Log.d("MainActivity", "Showing wallpaper dialog as floating window")
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
            when(initScreen){
                "screensaver" -> showScreen(screensaverScreen)
                "appearance" -> showScreen(appearanceScreen)
                "settings" -> showScreen(settingsScreen)
                "default_apps" -> {
                    showScreen(settingsScreen)
                    // Straight to the section the notification was about, rather than the
                    // top of a page it is some way down
                    val header = contentView.findViewById<View>(R.id.default_apps_header)
                    (header.parent?.parent as? android.widget.ScrollView)?.let { scroller ->
                        scroller.post { scroller.smoothScrollTo(0, header.top) }
                    }
                }
            }
        }, 100) // Small delay to ensure window is fully rendered
    }

    /**
     * The Color dialog: Windows' 48 basic colours, plus a hex field for any other.
     * [onPicked] gets an opaque ARGB colour when OK is pressed.
     */
    private fun showSolidColorPickerDialog(initialColor: Int, onPicked: (Int) -> Unit) {
        val theme = themeManager.getSelectedTheme()
        val themedContext = ContextThemeWrapper(this, themeManager.getThemeStyleRes(theme))
        val windowsDialog = WindowsDialog(themedContext, initialTheme = theme)
        windowsDialog.setTitle("Color")
        windowsDialog.setWindowSizeToContent()
        windowsDialog.setTaskbarIcon(getDisplayPropertiesIconForCurrentTheme())

        val contentView = LayoutInflater.from(themedContext).inflate(R.layout.color_picker_content, null)
        (contentView as? WinLayout)?.applySkin(WinSkin.of(theme))
        windowsDialog.setContentView(contentView)

        val grid = contentView.findViewById<WinLayout>(R.id.color_grid)
        val preview = contentView.findViewById<rocks.gorjan.gokixp.winui.dialog.WinColorSwatch>(R.id.color_preview)
        val hexInput = contentView.findViewById<EditText>(R.id.color_hex_input)

        var current = initialColor or 0xFF000000.toInt()
        val swatches = mutableListOf<rocks.gorjan.gokixp.winui.dialog.WinColorSwatch>()
        var updatingHex = false

        fun select(color: Int, fromHex: Boolean = false) {
            current = color or 0xFF000000.toInt()
            preview.color = current
            swatches.forEach { it.isSelected = it.color == current }
            if (!fromHex) {
                updatingHex = true
                hexInput.setText(String.format("#%06X", current and 0xFFFFFF))
                hexInput.setSelection(hexInput.text.length)
                updatingHex = false
            }
        }

        BASIC_COLORS.forEachIndexed { i, rgb ->
            val swatch = rocks.gorjan.gokixp.winui.dialog.WinColorSwatch(themedContext)
            swatch.color = rgb or 0xFF000000.toInt()
            swatch.layoutParams = WinLayout.LayoutParams(0, 0).apply {
                winX = (i % 8) * 26
                winY = (i / 8) * 20
                winW = 24
                winH = 20
            }
            swatch.setOnClickListener {
                playClickSound()
                select(swatch.color)
            }
            swatches += swatch
            grid.addView(swatch)
        }

        hexInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (updatingHex) return
                val hex = s?.toString()?.trim()?.removePrefix("#") ?: return
                if (hex.length == 6 && hex.all { it.isDigit() || it.uppercaseChar() in 'A'..'F' }) {
                    select(hex.toInt(16), fromHex = true)
                }
            }
        })

        select(current)

        contentView.findViewById<View>(R.id.color_ok_button).setOnClickListener {
            playClickSound()
            floatingWindowManager.removeWindow(windowsDialog)
            onPicked(current)
        }
        contentView.findViewById<View>(R.id.color_cancel_button).setOnClickListener {
            playClickSound()
            floatingWindowManager.removeWindow(windowsDialog)
        }

        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    /**
     * Writes [color] out as a screen-sized JPG under files/solid_wallpapers, one file per colour,
     * so it can be handed around as an image like any picked from the gallery.
     */
    private fun writeSolidColorWallpaper(color: Int): java.io.File? {
        return try {
            val dir = java.io.File(filesDir, SOLID_WALLPAPER_DIR).apply { mkdirs() }
            val file = java.io.File(dir, String.format("solid_%06X.jpg", color and 0xFFFFFF))
            if (!file.exists()) {
                val metrics = resources.displayMetrics
                val w = minOf(metrics.widthPixels, metrics.heightPixels).coerceIn(1, 1440)
                val h = maxOf(metrics.widthPixels, metrics.heightPixels).coerceIn(1, 3200)
                val bitmap = createBitmap(w, h, Bitmap.Config.RGB_565)
                bitmap.eraseColor(color or 0xFF000000.toInt())
                val tmp = java.io.File(dir, file.name + ".tmp")
                tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                bitmap.recycle()
                if (!tmp.renameTo(file)) throw java.io.IOException("Could not move $tmp to $file")
            }
            file
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to write solid colour wallpaper", e)
            null
        }
    }

    /** The colour of the solid wallpaper in play (just picked, or saved for this theme), if any. */
    private fun lastSolidWallpaperColor(pending: Uri?): Int {
        val uri = pending ?: getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString(getCurrentThemeWallpaperKeys().second, null)?.toUri()
        val name = uri?.takeIf { it.scheme == "file" }?.lastPathSegment
        val hex = name?.removePrefix("solid_")?.removeSuffix(".jpg")
        return hex?.takeIf { name.startsWith("solid_") && it.length == 6 }?.toIntOrNull(16)
            ?: 0x008080 // the Windows desktop teal
    }

    private fun showWallpaperTargetDialog(
        wallpaperItem: WallpaperItem? = null,
        uri: Uri? = null,
        drawable: Drawable? = null
    ) {
        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.setTitle("Apply Wallpaper To")

        windowsDialog.setWindowSizeToContent()

        // Create content view from XML layout, dressed in the current shell's skin
        val theme = themeManager.getSelectedTheme()
        val contentView = layoutInflater.inflate(R.layout.wallpaper_target_dialog_content, null)
        (contentView as? WinLayout)?.applySkin(WinSkin.of(theme))
        if (theme is AppTheme.Windows31) dressWin31Controls(contentView)
        windowsDialog.setContentView(contentView)

        // Get references to UI elements
        val launcherCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.launcher_checkbox)
        val homeScreenCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.home_screen_checkbox)
        val lockScreenCheckbox = contentView.findViewById<android.widget.CheckBox>(R.id.lock_screen_checkbox)
        val applyButton = contentView.findViewById<View>(R.id.apply_button)

        // Apply theme fonts to the entire dialog content
        applyThemeFontsToDialog(contentView)

        // Apply button click handler
        applyButton.setOnClickListener {
            playClickSound()

            if (launcherCheckbox.isChecked) {
                if (wallpaperItem != null) {
                    applyCustomWallpaper(wallpaperItem)
                } else if (drawable != null) {
                    applyWallpaperDrawable(drawable, uri)
                }
            }

            val setHome = homeScreenCheckbox.isChecked
            val setLock = lockScreenCheckbox.isChecked
            floatingWindowManager.removeWindow(windowsDialog)

            // The phone's own wallpapers take WallpaperManager seconds to write and crop, so
            // that goes off the main thread, with the hourglass up until it is done.
            if (setHome || setLock) {
                holdBusyCursor()
                lifecycleScope.launch {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        if (wallpaperItem != null) {
                            applyWallpaperToDevice(wallpaperItem, setHome, setLock)
                        } else if (drawable != null) {
                            applyWallpaperToDeviceFromDrawable(drawable, setHome, setLock)
                        }
                    }
                    releaseBusyCursor()
                }
            } else {
                setCursorNormal()
            }
        }

        // Set close listener to restore cursor if dialog is closed without applying
        windowsDialog.setOnCloseListener {
            setCursorNormal()
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    private fun showInternetExplorerDialog(initialUrl: String? = null, appInfo: AppInfo? = null) {
        // Check if an IE window is already open
        val existingIEWindow = findExistingInternetExplorerWindow()

        if (existingIEWindow != null && initialUrl != null) {
            // Reuse existing window and navigate to new URL
            val ieApp = existingIEWindow.internetExplorerApp as? InternetExplorerApp
            if (ieApp != null) {
                ieApp.navigateToUrl(initialUrl)
                // Bring the window to front and restore if minimized
                existingIEWindow.bringToFront()
                if (existingIEWindow.isMinimized()) {
                    existingIEWindow.restore()
                }
                setCursorNormal()
                return
            }
        }

        // Set cursor to busy while loading
        setCursorBusy()
        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowInternetExplorerDialog(initialUrl, appInfo)
        }
    }

    /**
     * Find an existing Internet Explorer window if one is open
     */
    private fun findExistingInternetExplorerWindow(): WindowsDialog? {
        val floatingWindowsContainer = findViewById<android.widget.FrameLayout>(R.id.floating_windows_container)
        for (i in 0 until floatingWindowsContainer.childCount) {
            val child = floatingWindowsContainer.getChildAt(i)
            if (child is WindowsDialog && child.windowIdentifier == "system.internet_explorer") {
                return child
            }
        }
        return null
    }

    private fun createAndShowInternetExplorerDialog(initialUrl: String? = null, appInfo: AppInfo? = null) {
        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.internet_explorer"  // Set identifier for tracking
        windowsDialog.setTitle("Internet Explorer")
        windowsDialog.setTaskbarIcon(themeManager.getIEIcon())

        // Set minimum window size from AppInfo if available
        if (appInfo != null) {
            windowsDialog.setMinimumWindowSize(appInfo)
        }

        // Inflate the internet explorer content
        val contentView = layoutInflater.inflate(themeManager.getIELayout(), null)
        windowsDialog.setContentView(contentView)

        // Set window size: 358dp width + borders/padding, 424dp height + title bar + borders/padding
        // Content: 300x424, Title bar: 36dp, Margins: 2dp sides+bottom
        windowsDialog.setWindowSizePercentage(  90f, 60f)
        windowsDialog.setMaximizable(true)


        // Create Internet Explorer app instance
        val ieApp = InternetExplorerApp(
            context = this,
            onSoundPlay = { playClickSound() },
            onShowNotification = { title, message -> showNotification(title, message) },
            onUpdateWindowTitle = { title -> windowsDialog.setTitle(title) },
            onShowContextMenu = { items, x, y ->
                if (::contextMenu.isInitialized) {
                    contextMenu.showMenu(items, x, y)
                }
            }
        )

        ieApp.setupApp(contentView, initialUrl)

        // Store IE app instance in window for back navigation handling
        windowsDialog.internetExplorerApp = ieApp

        // Set up window control handlers
        windowsDialog.setOnMinimizeListener {
            // Window is already minimized by minimize() method
        }

        windowsDialog.setOnMaximizeListener {
            // Do nothing for now
        }

        windowsDialog.setOnCloseListener {
            ieApp.cleanup()
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }

    /**
     * Asks whether a backup goes to (or comes from) a file or Google Drive.
     *
     * Three buttons rather than a list because that is what this asked when it lived in
     * the Registry Editor, and a two-way choice is what Windows put in a message box.
     */
    private fun askWhereToBackUp(
        title: String,
        message: String,
        toLocalFile: () -> Unit,
        toGoogleDrive: () -> Unit
    ) {
        android.app.AlertDialog.Builder(this, R.style.LightAlertDialog)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Local File") { _, _ -> toLocalFile() }
            .setNegativeButton("Google Drive") { _, _ -> toGoogleDrive() }
            .setNeutralButton("Cancel", null)
            .show()
    }

    /** How long ago the Drive sync last got through, in the words under the checkbox. */
    private fun describeLastDriveSync(): String {
        val lastSync = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getSafeLong(KEY_LAST_GOOGLE_DRIVE_SYNC, 0L)
        if (lastSync == 0L) return "Never synced"

        val elapsed = System.currentTimeMillis() - lastSync
        val minutes = TimeUnit.MILLISECONDS.toMinutes(elapsed)
        val hours = TimeUnit.MILLISECONDS.toHours(elapsed)
        val days = TimeUnit.MILLISECONDS.toDays(elapsed)
        return when {
            minutes < 1 -> "Synced just now"
            minutes < 60 -> "Synced $minutes min ago"
            hours < 24 -> "Synced $hours hr ago"
            days == 1L -> "Synced yesterday"
            else -> "Synced $days days ago"
        }
    }

    private fun exportToLocalFile(@Suppress("UNUSED_PARAMETER") prefs: android.content.SharedPreferences) {
        lifecycleScope.launch {
            try {
                // Every settings file, plus the icons, wallpapers and skins they point at
                val snapshot = withContext(Dispatchers.IO) { FullBackup.create(applicationContext) }
                // Store the JSON temporarily for the launcher callback
                pendingExportJson = snapshot.json

                // Launch file picker with suggested filename
                exportPrefsLauncher.launch("windows_launcher_settings_export.json")
            } catch (e: Exception) {
                Log.e("MainActivity", "Error exporting preferences", e)
                showNotification("Export Failed", "Export failed: ${e.message}")
            }
        }
    }

    /**
     * Puts a backup back - a file or the Drive copy - and rebuilds the launcher around it.
     * Apps it mentions that are not installed stay as placeholders until they are.
     */
    private fun restoreFullBackup(json: String, doneMessage: String) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { FullBackup.restore(applicationContext, json) }
                // What was restored is not what was last uploaded: let the next sync go up
                FullBackup.forgetUpload(applicationContext)
                Log.d("MainActivity", doneMessage)
                showNotification("Restore", doneMessage)
                recreate()
            } catch (e: Exception) {
                Log.e("MainActivity", "Error restoring backup", e)
                showNotification("Import Failed", "Failed to restore backup: ${e.message}")
            }
        }
    }

    private fun importFromLocalFile() {
        try {
            // Launch file picker for JSON files
            importPrefsLauncher.launch(arrayOf("application/json", "*/*"))
        } catch (e: Exception) {
            Log.e("MainActivity", "Error starting import", e)
            showNotification("Import Failed", "Import failed: ${e.message}")
        }
    }

    private fun exportToGoogleDrive(prefs: android.content.SharedPreferences) {
        Log.d("MainActivity", "exportToGoogleDrive called, isSignedIn=${googleDriveHelper.isSignedIn()}")

        // Check if signed in
        if (!googleDriveHelper.isSignedIn()) {
            Log.d("MainActivity", "Not signed in, launching sign-in flow")
            // Save the action to perform after sign-in
            pendingImportCallback = {
                Log.d("MainActivity", "Callback executing after sign-in")
                exportToGoogleDrive(prefs)
            }
            // Start sign-in flow
            googleSignInLauncher.launch(googleDriveHelper.getSignInIntent())
            return
        }

        // Export to Google Drive
        try {
            Log.d("MainActivity", "Starting export to Google Drive")

            lifecycleScope.launch {
                try {
                    val snapshot = withContext(Dispatchers.IO) { FullBackup.create(applicationContext) }
                    Log.d("MainActivity", "Backup prepared, size=${snapshot.json.length} bytes")
                    // The hourly sync uploads only when something changed
                    val result = if (FullBackup.isNewSinceUpload(applicationContext, snapshot)) {
                        googleDriveHelper.exportToGoogleDrive(snapshot.json)
                            .onSuccess { FullBackup.markUploaded(applicationContext, snapshot) }
                    } else {
                        Log.d("MainActivity", "Nothing changed since the last upload")
                        Result.success("Up to date")
                    }
                    result.onSuccess {
                        // Record last sync time
                        val currentTime = System.currentTimeMillis()
                        prefs.edit { putLong(KEY_LAST_GOOGLE_DRIVE_SYNC, currentTime) }

                        // Retell the sync in Display Properties, if it is open
                        updateLastDriveSyncText?.invoke()
                    }.onFailure { error ->
                        Log.e("MainActivity", "Google Drive export failed", error)
                        // Take "Syncing..." back down to whenever it last did work
                        updateLastDriveSyncText?.invoke()
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "Exception in coroutine", e)
                    updateLastDriveSyncText?.invoke()
                    showNotification("Export Failed", "Error: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error exporting to Google Drive", e)
            showNotification("Export Failed", "Export failed: ${e.message}")
        }
    }

    private fun importFromGoogleDrive() {
        Log.d("MainActivity", "importFromGoogleDrive called, isSignedIn=${googleDriveHelper.isSignedIn()}")

        // Check if signed in
        if (!googleDriveHelper.isSignedIn()) {
            Log.d("MainActivity", "Not signed in, launching sign-in flow")
            // Save the action to perform after sign-in
            pendingImportCallback = {
                Log.d("MainActivity", "Callback executing after sign-in")
                importFromGoogleDrive()
            }
            // Start sign-in flow
            googleSignInLauncher.launch(googleDriveHelper.getSignInIntent())
            return
        }

        // Import from Google Drive
        Log.d("MainActivity", "Starting import from Google Drive")
        showNotification("Google Drive", "Downloading backup...")

        lifecycleScope.launch {
            try {
                Log.d("MainActivity", "Calling importFromGoogleDrive on helper")
                val result = googleDriveHelper.importFromGoogleDrive()
                result.onSuccess { jsonString ->
                    Log.d("MainActivity", "Import successful (${jsonString.length} bytes)")
                    restoreFullBackup(jsonString, "Settings imported successfully from Google Drive")
                }.onFailure { error ->
                    Log.e("MainActivity", "Google Drive import failed", error)
                    showNotification("Import Failed", "Failed to download from Google Drive: ${error.message}")
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Exception in coroutine", e)
                showNotification("Import Failed", "Error: ${e.message}")
            }
        }
    }

    private fun handleAutoSyncChanged(enabled: Boolean) {
        Log.d("MainActivity", "Auto-sync changed: $enabled")
        if (enabled) {
            startAutoSync()
        } else {
            stopAutoSync()
        }
    }

    private fun startAutoSync() {
        // Stop any existing timer first
        stopAutoSync()

        Log.d("MainActivity", "Starting auto-sync timer (interval: ${AUTO_SYNC_INTERVAL}ms)")

        // Perform immediate sync when auto-sync is enabled
        if (googleDriveHelper.isSignedIn()) {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            exportToGoogleDrive(prefs)
        } else {
            Log.d("MainActivity", "Skipping initial auto-sync: not signed in to Google Drive")
        }

        autoSyncRunnable = object : Runnable {
            override fun run() {
                Log.d("MainActivity", "Auto-sync timer triggered")

                // Only sync if user is signed in to Google Drive
                if (googleDriveHelper.isSignedIn()) {
                    val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    exportToGoogleDrive(prefs)
                } else {
                    Log.d("MainActivity", "Skipping auto-sync: not signed in to Google Drive")
                }

                // Schedule next sync
                autoSyncHandler.postDelayed(this, AUTO_SYNC_INTERVAL)
            }
        }

        // Start the timer
        autoSyncHandler.postDelayed(autoSyncRunnable!!, AUTO_SYNC_INTERVAL)
    }

    private fun stopAutoSync() {
        autoSyncRunnable?.let {
            Log.d("MainActivity", "Stopping auto-sync timer")
            autoSyncHandler.removeCallbacks(it)
            autoSyncRunnable = null
        }
    }

    private fun commandPromptEra(): DosEra = when (themeManager.getSelectedTheme()) {
        AppTheme.Windows31 -> DosEra.DOS31
        AppTheme.WindowsClassic -> DosEra.WIN98
        AppTheme.WindowsXP -> DosEra.XP
        AppTheme.WindowsVista -> DosEra.VISTA
        AppTheme.Windows7 -> DosEra.WIN7
    }

    private fun showCommandPromptDialog() {
        // C: is the shared storage, the same one My Computer shows, so it needs the same permission
        if (!hasStoragePermission()) {
            requestStoragePermission()
            return
        }
        val era = commandPromptEra()
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.command_prompt"
        windowsDialog.setTitle(era.windowTitle)
        windowsDialog.setTaskbarIcon(themeManager.getCommandPromptIcon())

        val programs = runnablePrograms()
        val app = try {
            CommandPromptApp(
                context = this,
                era = era,
                root = android.os.Environment.getExternalStorageDirectory(),
                programs = programs,
                launch = { packageName -> runOnUiThread { launchSystemApp(packageName) } },
                onCloseWindow = { windowsDialog.closeWindow() }
            )
        } catch (e: java.io.IOException) {
            // The storage can be unmounted or encrypted even though the permission is there
            showDialogBox(rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR, "C:\\ is not accessible")
            return
        } catch (e: SecurityException) {
            showDialogBox(rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR, "C:\\ is not accessible")
            return
        }
        windowsDialog.setContentView(app.setupApp())
        windowsDialog.setMaximizable(true)
        windowsDialog.setWindowSizePercentage(90f, 50f)
        windowsDialog.setOnCloseListener { app.cleanup() }
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    private fun showNotepadDialog() {
        // Set cursor to busy while loading
        setCursorBusy()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowNotepadDialog()
        }
    }

    private fun createAndShowNotepadDialog() {
        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.notepad"  // Set identifier for tracking
        windowsDialog.setTitle("Notepad")
        windowsDialog.setTaskbarIcon(themeManager.getNotepadIcon())

        // Inflate the notepad content
        val contentView = layoutInflater.inflate(R.layout.program_notepad, null)

        // Create Notepad app instance
        val notepadApp = NotepadApp(
            context = this,
            onSoundPlay = { soundType ->
                when (soundType) {
                    "click" -> playClickSound()
                    else -> playClickSound()
                }
            },
            onShowContextMenu = { menuItems, x, y ->
                if (::contextMenu.isInitialized) {
                    contextMenu.showMenu(menuItems, x, y)
                }
            },
            onShowRenameDialog = { title, initialText, hint, onOk ->
                showRenameDialog(title, initialText, hint, onOk)
            },
            onUpdateWindowTitle = { title ->
                windowsDialog.setTitle(title)
            },
            galleryPickerLauncher = notepadGalleryPickerLauncher,
            onCameraCapture = { uri ->
                pendingCameraUri = uri
                notepadCameraPickerLauncher.launch(uri)
            },
            onShowFullscreenImage = { uri ->
                showFullscreenImage(uri)
            },
            getCursorPosition = {
                Pair(cursorEffect.x, cursorEffect.y)
            }
        )

        // Store reference for launchers to call back
        currentNotepadApp = notepadApp

        // Setup the app
        notepadApp.setupApp(contentView)

        windowsDialog.setContentView(contentView)
        windowsDialog.setMaximizable(true)

//        windowsDialog.setWindowSize(360, 382)
        windowsDialog.setWindowSizePercentage(90f, 50f)

        // Set up window control handlers
        windowsDialog.setOnMinimizeListener {
            notepadApp.onMinimize()
        }

        windowsDialog.setOnMaximizeListener {
            // Do nothing for now
        }

        // Cleanup on close
        windowsDialog.setOnCloseListener {
            notepadApp.cleanup()
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }

    /**
     * Public API to open Paint on a picture file, which is what Explorer's Edit does.
     */
    fun openPaint(imagePath: String) {
        setCursorBusy()
        Handler(Looper.getMainLooper()).post {
            createAndShowPaintDialog(java.io.File(imagePath))
        }
    }

    private fun showPaintDialog() {
        // Set cursor to busy while loading
        setCursorBusy()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowPaintDialog(null)
        }
    }

    private fun createAndShowPaintDialog(file: java.io.File?) {
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier =
            if (file == null) "system.paint" else "system.paint.${file.absolutePath.hashCode()}"
        windowsDialog.setTitle(if (file == null) "untitled - Paint" else "${file.name} - Paint")
        windowsDialog.setTaskbarIcon(themeManager.getPaintIcon())

        // Inflate the Paint content
        val contentView = layoutInflater.inflate(R.layout.program_paint, null)

        // The window has to be able to name itself to the picture picker, and it cannot do
        // that from inside its own constructor, so the reference is filled in just below.
        var thisPaint: rocks.gorjan.gokixp.apps.paint.PaintApp? = null

        val paintApp = rocks.gorjan.gokixp.apps.paint.PaintApp(
            context = this,
            onSoundPlay = { playClickSound() },
            onShowMenu = { menuItems, x, y ->
                if (::contextMenu.isInitialized) {
                    contextMenu.showMenu(menuItems, x, y)
                }
            },
            onAskText = { title, initialText, hint, onOk ->
                showRenameDialog(title, initialText, hint, onOk)
            },
            onSayMessage = { title, message ->
                showMessageDialog(title, message)
            },
            onAskConfirm = { title, message, onConfirm, onDecline ->
                showConfirmDialog(title, message, onConfirm, onDecline)
            },
            onUpdateWindowTitle = { title ->
                windowsDialog.setTitle(title)
            },
            onBrowseForPicture = {
                currentPaintApp = thisPaint
                paintGalleryPickerLauncher.launch("image/*")
            },
            onSetWallpaper = { uri ->
                handleSelectedImage(uri)
            },
            onClose = {
                windowsDialog.closeWindow()
            },
            initialFile = file
        )

        // Store reference so the picture picker can call back into this window
        thisPaint = paintApp
        currentPaintApp = paintApp

        paintApp.setupApp(contentView)

        windowsDialog.setContentView(contentView)
        windowsDialog.setMaximizable(true)
        windowsDialog.setWindowSizePercentage(95f, 70f)

        windowsDialog.setOnMinimizeListener {
            paintApp.onMinimize()
        }

        windowsDialog.setOnCloseListener {
            if (currentPaintApp === paintApp) currentPaintApp = null
            paintApp.cleanup()
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100)
    }

    /**
     * A message box with nothing to decide: one OK button, the way Paint's warnings work.
     */
    private fun showMessageDialog(title: String, message: String) {
        val windowsDialog = createThemedWindowsDialog()
        val contentView = layoutInflater.inflate(R.layout.program_dialog_box, null)

        val dialogBoxApp = rocks.gorjan.gokixp.apps.dialogbox.DialogBoxApp(
            context = this,
            theme = themeManager.getSelectedTheme(),
            themeManager = themeManager,
            dialogType = rocks.gorjan.gokixp.apps.dialogbox.DialogType.INFORMATION,
            message = message,
            onClose = {
                playClickSound()
                floatingWindowManager.removeWindow(windowsDialog)
            },
            onPlaySound = { soundResId -> playSound(soundResId) }
        )

        dialogBoxApp.setupDialog(contentView)

        windowsDialog.setTitle(title)
        windowsDialog.setTaskbarIcon(dialogBoxApp.getIconResId())
        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSize(280)
        windowsDialog.setMinimizable(false)
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    private fun showFullscreenImage(uri: Uri) {
        val dialog = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val imageView = ImageView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
        }

        try {
            // First, decode the bitmap
            val inputStream = contentResolver.openInputStream(uri)
            var bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (bitmap == null) {
                dialog.dismiss()
                return
            }

            // Read EXIF orientation and rotate if needed
            try {
                val exifInputStream = contentResolver.openInputStream(uri)
                val exif = exifInputStream?.use {
                    androidx.exifinterface.media.ExifInterface(it)
                }

                val orientation = exif?.getAttributeInt(
                    androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
                ) ?: androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL

                val rotationAngle = when (orientation) {
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }

                if (rotationAngle != 0f) {
                    val matrix = android.graphics.Matrix()
                    matrix.postRotate(rotationAngle)
                    val rotatedBitmap = android.graphics.Bitmap.createBitmap(
                        bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                    )
                    if (rotatedBitmap != bitmap) {
                        bitmap.recycle()
                    }
                    bitmap = rotatedBitmap
                }
            } catch (exifException: Exception) {
                // Continue with unrotated bitmap if EXIF reading fails
                Log.e("MainActivity", "Error reading EXIF data", exifException)
            }

            imageView.setImageBitmap(bitmap)
        } catch (e: Exception) {
            e.printStackTrace()
            dialog.dismiss()
            return
        }

        imageView.setOnClickListener {
            playClickSound()
            dialog.dismiss()
        }

        dialog.setContentView(imageView)
        dialog.show()
    }



    /**
     * Gets the button background drawable resource for the current theme
     */
    fun getThemedButtonBackground(): Int {
        return when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsClassic -> R.drawable.win98_start_menu_border
            AppTheme.Windows31 -> R.drawable.win31_button
            AppTheme.WindowsXP -> R.drawable.button_xp_background
            AppTheme.WindowsVista -> R.drawable.button_xp_background
            AppTheme.Windows7 -> R.drawable.button_win7
        }
    }

    /**
     * Generic dialog for renaming items with Windows XP/98 styling
     * @param title Dialog title
     * @param initialText Initial text to show in the input field
     * @param hint Placeholder hint text (optional)
     * @param onOk Callback when OK is clicked, receives the new text
     */
    private fun showRenameDialog(
        title: String,
        initialText: String,
        hint: String = "",
        onOk: (String) -> Unit
    ) {
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.setTitle(title)

        val contentView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dpToPx(), 12.dpToPx(), 12.dpToPx(), 12.dpToPx())
        }

        // Create EditText
        val editText = EditText(this).apply {
            setText(initialText)
            selectAll()
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            highlightColor = "#7a94f4".toColorInt()
            textSize = 12f
            setBackgroundResource(R.drawable.win98_edit_text_border)
            setPadding(8.dpToPx(), 6.dpToPx(), 8.dpToPx(), 6.dpToPx())
            isSingleLine = true
            if (hint.isNotEmpty()) {
                setHint(hint)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 12.dpToPx()
            }
        }

        contentView.addView(editText)

        // Create buttons container
        val buttonsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.END
        }

        // Create OK button
        val okButton = TextView(this).apply {
            text = "OK"
            setTextColor(Color.BLACK)
            textSize = 12f
            gravity = android.view.Gravity.CENTER
            setPadding(20.dpToPx(), 4.dpToPx(), 20.dpToPx(), 4.dpToPx())
            background = ContextCompat.getDrawable(this@MainActivity, getThemedButtonBackground())
            backgroundTintList = null
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 8.dpToPx()
            }
        }

        // Create Cancel button
        val cancelButton = TextView(this).apply {
            text = "Cancel"
            setTextColor(Color.BLACK)
            textSize = 12f
            gravity = android.view.Gravity.CENTER
            setPadding(20.dpToPx(), 4.dpToPx(), 20.dpToPx(), 4.dpToPx())
            background = ContextCompat.getDrawable(this@MainActivity, getThemedButtonBackground())
            backgroundTintList = null
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        buttonsContainer.addView(okButton)
        buttonsContainer.addView(cancelButton)
        contentView.addView(buttonsContainer)

        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSize(250, null)

        // OK button handler
        okButton.setOnClickListener {
            playClickSound()
            val newText = editText.text.toString().trim()
            if (newText.isNotEmpty()) {
                onOk(newText)
            }
            // Hide keyboard
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(editText.windowToken, 0)
            floatingWindowManager.removeWindow(windowsDialog)
        }

        // Cancel button handler
        cancelButton.setOnClickListener {
            playClickSound()
            // Hide keyboard
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(editText.windowToken, 0)
            floatingWindowManager.removeWindow(windowsDialog)
        }

        // Set context menu reference
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Show keyboard
        editText.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
    }

    /**
     * Generic confirmation dialog with Windows XP/98 styling
     * @param title Dialog title
     * @param message Confirmation message
     * @param onConfirm Callback when OK is clicked
     */
    private fun showConfirmDialog(
        title: String,
        message: String,
        onConfirm: () -> Unit,
        onDecline: (() -> Unit)? = null
    ) {
        // Create Windows dialog
        val windowsDialog = createThemedWindowsDialog()

        // Inflate layout
        val contentView = layoutInflater.inflate(R.layout.program_dialog_box, null)

        // Create DialogBoxApp instance with cancel button enabled
        val dialogBoxApp = rocks.gorjan.gokixp.apps.dialogbox.DialogBoxApp(
            context = this,
            theme = themeManager.getSelectedTheme(),
            themeManager = themeManager,
            dialogType = rocks.gorjan.gokixp.apps.dialogbox.DialogType.WARNING,
            message = message,
            onClose = {
                playClickSound()
                onConfirm()
                floatingWindowManager.removeWindow(windowsDialog)
            },
            onPlaySound = { soundResId ->
                playSound(soundResId)
            },
            showCancelButton = true,
            onCancel = {
                playClickSound()
                floatingWindowManager.removeWindow(windowsDialog)
                onDecline?.invoke()
            }
        )

        // Setup the dialog
        dialogBoxApp.setupDialog(contentView)

        // Set window properties
        windowsDialog.setTitle(title)
        windowsDialog.setTaskbarIcon(dialogBoxApp.getIconResId())
        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSize(260)
        windowsDialog.setMinimizable(false)

        // Set context menu reference
        windowsDialog.setContextMenuView(contextMenu)

        // Show the window
        floatingWindowManager.showWindow(windowsDialog)
    }


    // Winamp state for permission handling
    private var winampAppInstance: rocks.gorjan.gokixp.apps.winamp.WinampApp? = null

    // WMP state for permission handling
    private var wmpAppInstance: rocks.gorjan.gokixp.apps.wmp.WmpApp? = null

    private fun showMinesweeperDialog(appInfo: AppInfo? = null) {
        // Create Windows-style dialog
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.minesweeper"  // Set identifier for tracking
        windowsDialog.setTitle("Minesweeper")
        windowsDialog.setTaskbarIcon(themeManager.getMinesweeperIcon())

        // Inflate the minesweeper layout
        val contentView = layoutInflater.inflate(themeManager.getMinesweeperLayout(), null)

        // Create Minesweeper game instance
        val minesweeperGame = MinesweeperGame(this, themeManager.isAeroTheme()) { soundType ->
            when (soundType) {
                "click" -> playClickSound()
                else -> playClickSound()
            }
        }

        // Setup the game
        minesweeperGame.setupGame(contentView)

        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSize(280, 372)

        // Cleanup on close
        windowsDialog.setOnCloseListener {
            minesweeperGame.cleanup()
        }

        // Cleanup on minimize
        windowsDialog.setOnMinimizeListener {
            // Game continues running when minimized
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    private fun showSolitareDialog(appInfo: AppInfo? = null) {
        // Create Windows-style dialog
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.solitare"  // Set identifier for tracking
        windowsDialog.setTitle("Solitaire")
        windowsDialog.setTaskbarIcon(themeManager.getSolitareIcon())

        // Inflate the solitare layout
        val contentView = layoutInflater.inflate(R.layout.program_solitare, null)

        // Create Solitare game instance
        val solitareGame = SolitareGame(this)

        // Setup the game
        solitareGame.setupGame(contentView)

        windowsDialog.setContentView(contentView)
        windowsDialog.setMaximizable(true)
        windowsDialog.setWindowSizePercentage(90f, 60f)

        // Cleanup on close
        windowsDialog.setOnCloseListener {
            solitareGame.cleanup()
        }

        // Cleanup on minimize
        windowsDialog.setOnMinimizeListener {
            // Game continues running when minimized
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    /**
     * The window a card game draws in, and the dialogs it opens: each a window of its own, as
     * the originals' were, sized for a phone rather than for 640x480.
     */
    private fun cardHost(windowsDialog: WindowsDialog, iconRes: Int) = object : rocks.gorjan.gokixp.apps.cards.CardHost {
        override fun openDialog(title: String, content: View, widthDp: Int, onClosed: () -> Unit): () -> Unit {
            val dialog = createThemedWindowsDialog()
            dialog.setTitle(title)
            dialog.setTaskbarIcon(iconRes)
            dialog.setContentView(content)
            dialog.setWindowSize(widthDp)
            dialog.setMinimizable(false)
            dialog.setOnCloseListener(onClosed)
            dialog.setContextMenuView(contextMenu)
            floatingWindowManager.showWindow(dialog)
            return { dialog.closeWindow() }
        }

        override fun playSound(resId: Int) = this@MainActivity.playSound(resId)
        override fun setTitle(title: String) = windowsDialog.setTitle(title)
        override fun closeWindow() = windowsDialog.closeWindow()
    }

    private fun showFreeCellDialog() {
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.freecell"
        windowsDialog.setTitle("FreeCell")
        windowsDialog.setTaskbarIcon(R.drawable.freecell_icon)
        val game = rocks.gorjan.gokixp.apps.freecell.FreeCellGame(this, cardHost(windowsDialog, R.drawable.freecell_icon))
        windowsDialog.setContentView(game.root)
        windowsDialog.setMaximizable(true)
        windowsDialog.setWindowSizePercentage(96f, 70f)
        windowsDialog.setOnCloseListener { game.cleanup() }
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    private fun showHeartsDialog() {
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.hearts"
        windowsDialog.setTitle("The Microsoft Hearts Network")
        windowsDialog.setTaskbarIcon(R.drawable.hearts_icon)
        val game = rocks.gorjan.gokixp.apps.hearts.HeartsGame(this, cardHost(windowsDialog, R.drawable.hearts_icon))
        windowsDialog.setContentView(game.root)
        windowsDialog.setWindowSizePercentage(96f, 70f)
        windowsDialog.setOnCloseListener { game.cleanup() }
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    /**
     * Desktop Destroyer covers the whole launcher rather than opening a window: it snapshots
     * the desktop and lets you wreck the snapshot, as the original did with Windows.
     */
    private fun showDesktopDestroyer() {
        if (desktopDestroyer != null) return
        desktopDestroyer = DesktopDestroyerApp(this) { desktopDestroyer = null }.also { it.launch() }
    }

    private fun showPinballDialog(appInfo: AppInfo? = null) {
        // Create Windows-style dialog
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.pinball"  // Set identifier for tracking
        windowsDialog.setTitle("Pinball")
        windowsDialog.setTaskbarIcon(R.drawable.pinball)

        // Inflate the pinball layout (a full-bleed WebView)
        val contentView = layoutInflater.inflate(R.layout.program_pinball, null)

        // Create Pinball app instance and load the bundled web game
        val pinballApp = rocks.gorjan.gokixp.apps.pinball.PinballApp(this)
        pinballApp.setupApp(contentView)

        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSizePercentage(90f, 60f)  // Restore size when un-maximized
        windowsDialog.setMaximizable(true)

        // Cleanup on close
        windowsDialog.setOnCloseListener {
            pinballApp.cleanup()
        }
        // Cleanup on minimize
        windowsDialog.setOnMinimizeListener {
            // Game continues running when minimized
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Always open maximized (after the window is added and laid out)
        Handler(Looper.getMainLooper()).postDelayed({
            windowsDialog.maximizeWindow()
        }, 100)
    }

    /**
     * Public API to open Winamp with optional file to play
     */
    fun openWinamp(fileToPlay: String? = null) {
        showWinampDialog(fileToPlay = fileToPlay)
    }

    /** Opens Winamp, if it is not open already, and dresses it in the skin at [skinPath]. */
    fun openWinampSkin(skinPath: String) {
        val skinFile = java.io.File(skinPath)
        withWinampOpen { it.importSkin(skinFile) }
    }

    /** Opens Winamp, if it is not open already, and hands it to [then]. */
    private fun withWinampOpen(then: (rocks.gorjan.gokixp.apps.winamp.WinampApp) -> Unit) {
        if (floatingWindowManager.findWindowByIdentifier("system.winamp") != null) {
            floatingWindowManager.findAndFocusWindow("system.winamp")
            winampAppInstance?.let(then)
            return
        }
        setCursorBusy()
        Handler(Looper.getMainLooper()).post {
            createAndShowWinampDialog()
            winampAppInstance?.let(then)
        }
    }

    /**
     * A `.wsz` opened from outside - a file manager, or a browser's download - comes in as
     * ACTION_VIEW. Winamp opens wearing it. Returns whether the intent carried one.
     */
    private fun handleWinampSkinIntent(intent: Intent?): Boolean {
        if (intent?.action != Intent.ACTION_VIEW) return false
        val uri = intent.data ?: return false
        // Cleared so a rotation or a return to the launcher does not load it again
        intent.data = null
        intent.action = null
        // Posted so the desktop is up before the window opens over it on a cold start
        Handler(Looper.getMainLooper()).postDelayed({
            withWinampOpen { it.importSkin(uri) }
        }, 300)
        return true
    }

    /** Winamp's "Get skins...": the Winamp Skin Museum, in the phone's own browser. */
    private fun openWinampSkinMuseum() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://skins.webamp.org/")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Log.e("MainActivity", "No browser for the Winamp Skin Museum", e)
        }
    }

    private fun showWinampDialog(appInfo: AppInfo? = null, fileToPlay: String? = null) {
        // Check if Winamp is already open
        val existingWindow = floatingWindowManager.findWindowByIdentifier("system.winamp")
        if (existingWindow != null) {
            // Winamp already open, bring to front
            floatingWindowManager.findAndFocusWindow("system.winamp")
            // If a file was specified, play it
            if (fileToPlay != null) {
                winampAppInstance?.playSpecificFile(fileToPlay)
            }
            return
        }

        // Set cursor to busy while loading
        setCursorBusy()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowWinampDialog(fileToPlay)
        }
    }

    private fun createAndShowWinampDialog(fileToPlay: String? = null) {
        // Create Windows-style dialog
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.winamp"  // Set identifier for tracking

        // Inflate the winamp content
        val contentView = layoutInflater.inflate(R.layout.program_winamp, null)

        // Create Winamp app instance
        val winampApp = rocks.gorjan.gokixp.apps.winamp.WinampApp(
            context = this,
            onRequestPermissions = {
                // Request storage permissions
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // For Android 13+, request READ_MEDIA_AUDIO
                    requestPermissions(arrayOf(android.Manifest.permission.READ_MEDIA_AUDIO), AUDIO_PERMISSION_REQUEST_CODE)
                } else {
                    // For older Android versions, request READ_EXTERNAL_STORAGE
                    requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), AUDIO_PERMISSION_REQUEST_CODE)
                }
            },
            hasAudioPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    checkSelfPermission(android.Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
                } else {
                    checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                }
            },
            onShowRenameDialog = { title, initialText, hint, onConfirm ->
                showRenameDialog(title, initialText, hint, onConfirm)
            },
            onShowConfirmDialog = { title, message, onConfirm ->
                showConfirmDialog(title, message, onConfirm)
            },
            contextMenuView = contextMenu,
            fileToPlay = fileToPlay,
            onPickSkinFile = {
                winampSkinPickerLauncher.launch(arrayOf("*/*"))
            },
            onGetSkins = { openWinampSkinMuseum() }
        )

        // Store reference for permission callback
        winampAppInstance = winampApp

        // Setup the app
        winampApp.setupApp(contentView)

        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSize(358, 420)

        // Get the custom drag view from the content
        val customDragView = contentView.findViewById<View>(R.id.dialog_title_bar)

        // Make the dialog borderless and set up dragging with the custom view
        windowsDialog.setBorderless(customDragView)

        // Set the Winamp icon for the taskbar
        windowsDialog.setTaskbarIcon(themeManager.getWinampIcon())

        // Set window title (won't be visible due to borderless, but needed for taskbar)
        windowsDialog.setTitle("Winamp")

        // Set up window control handlers
        windowsDialog.setOnMinimizeListener {
            // Keep playing when minimized
        }

        windowsDialog.setOnCloseListener {
            // Stop playback and cleanup
            winampApp.cleanup()
            winampAppInstance = null
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)


        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }

    /**
     * Public API to open Windows Media Player with optional file to play
     */
    fun openWmp(fileToPlay: String? = null) {
        showWmpDialog(fileToPlay = fileToPlay)
    }

    private fun showWmpDialog(appInfo: AppInfo? = null, fileToPlay: String? = null) {
        // Check if WMP is already open
        val existingWindow = floatingWindowManager.findWindowByIdentifier("system.wmp")
        if (existingWindow != null) {
            // WMP already open, bring to front
            floatingWindowManager.findAndFocusWindow("system.wmp")
            // If a file was specified, play it
            if (fileToPlay != null) {
                wmpAppInstance?.playSpecificFile(fileToPlay)
            }
            return
        }

        // Set cursor to busy while loading
        setCursorBusy()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowWmpDialog(fileToPlay)
        }
    }

    private fun createAndShowWmpDialog(fileToPlay: String? = null) {
        // Create Windows-style dialog
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.wmp"  // Set identifier for tracking
        windowsDialog.setTitle("Windows Media Player")
        windowsDialog.setTaskbarIcon(themeManager.getWmpIcon())

        // Inflate the wmp content based on theme
        val contentView = layoutInflater.inflate(themeManager.getWmpLayout(), null)

        // Create WMP app instance
        val wmpApp = rocks.gorjan.gokixp.apps.wmp.WmpApp(
            context = this,
            onRequestPermissions = {
                // Request video permissions
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // For Android 13+, request READ_MEDIA_VIDEO
                    requestPermissions(arrayOf(android.Manifest.permission.READ_MEDIA_VIDEO), VIDEO_PERMISSION_REQUEST_CODE)
                } else {
                    // For older Android versions, request READ_EXTERNAL_STORAGE
                    requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), VIDEO_PERMISSION_REQUEST_CODE)
                }
            },
            hasVideoPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    checkSelfPermission(android.Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
                } else {
                    checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                }
            },
            fileToPlay = fileToPlay
        )

        // Store reference for permission callback
        wmpAppInstance = wmpApp

        // Setup the app
        wmpApp.setupApp(contentView)

        // Disable state persistence - WMP opens at its own size in every theme
        windowsDialog.setSaveState(false)

        // Set window size based on theme
        // Each size is program_wmp_*'s fixed size plus that theme's chrome, so the screenshot
        // isn't shrunk out from under the controls laid over it. 3.1 shares the 98 layout but
        // has a thicker frame (5dp all round, 19dp caption) than 98's (2dp, 18dp caption).
        // It is also the smallest size, except on a screen narrower than that (see WmpLayout).
        val (normalWidthDp, normalHeightDp) = when {
            themeManager.isWin31Theme() -> 292 to 421
            themeManager.isClassicTheme() -> 286 to 414
            themeManager.isAeroTheme() -> 384 to 284
            else -> 384 to 262
        }
        // setWindowSize adds Windows 7's thicker frame by itself, the rest has to include it.
        val isWindows7 = themeManager.getSelectedTheme() is AppTheme.Windows7
        val extraWidthDp = if (isWindows7) 8 else 0
        val extraHeightDp = if (isWindows7) 6 else 0
        val widthDp = minOf(normalWidthDp, resources.configuration.screenWidthDp - extraWidthDp)
        val heightDp = normalHeightDp * widthDp / normalWidthDp
        windowsDialog.setMinimumWindowSize(widthDp + extraWidthDp, heightDp + extraHeightDp)
        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSize(widthDp, heightDp)
        windowsDialog.setMaximizable(true)

        // Set up window control handlers
        windowsDialog.setOnMinimizeListener {
            // Keep playing when minimized
        }

        windowsDialog.setOnCloseListener {
            // Stop playback and cleanup
            wmpApp.cleanup()
            wmpAppInstance = null
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }

    /**
     * Public API to open Photo Viewer with an image file
     */
    fun openPhotoViewer(imagePath: String) {
        // Set cursor to busy while loading
        setCursorBusy()

        // Defer the actual loading to allow cursor to render
        Handler(Looper.getMainLooper()).post {
            createAndShowPhotoViewerDialog(imagePath)
        }
    }

    private fun createAndShowPhotoViewerDialog(imagePath: String) {
        val imageFile = java.io.File(imagePath)
        if (!imageFile.exists()) {
            Log.e("MainActivity", "Image file does not exist: $imagePath")
            setCursorNormal()
            return
        }

        // Create Windows-style dialog
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = "system.photoviewer.${imagePath.hashCode()}"  // Unique identifier per image
        windowsDialog.setTitle(imageFile.name)
        windowsDialog.setTaskbarIcon(themeManager.getPhotosIcon())

        // Inflate the photo viewer content
        val contentView = layoutInflater.inflate(R.layout.program_photos, null)

        // Create Photo Viewer app instance
        val photoViewerApp = rocks.gorjan.gokixp.apps.photos.PhotoViewerApp(
            context = this,
            imageFile = imageFile
        )

        // Setup the app
        photoViewerApp.setupApp(contentView)

        windowsDialog.setContentView(contentView)
        windowsDialog.setMaximizable(true)
        windowsDialog.setWindowSizePercentage(90f, 40f)

        // Cleanup on close
        windowsDialog.setOnCloseListener {
            photoViewerApp.cleanup()
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Set cursor back to normal after window is shown and loaded
        Handler(Looper.getMainLooper()).postDelayed({
            setCursorNormal()
        }, 100) // Small delay to ensure window is fully rendered
    }

    /**
     * Shows the welcome screen once per app version
     */
    private fun showWelcomeScreenIfNeeded() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        // Get current app version
        val currentVersion = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            "unknown"
        }

        // Check if welcome was already shown for this version
        val shownForVersion = prefs.getString(KEY_SHOWN_WELCOME_FOR_VERSION, null)

        // Someone who was running the phone theme is not looking at a new version of the
        // launcher they had - they are looking at a different one. That is the thing to
        // explain, and it takes the place of the changelog rather than queueing behind it.
        if (wasWindowsPhoneUser && !prefs.getBoolean(WP8Migration.KEY_NOTICE_SHOWN, false)) {
            showWindowsPhoneMovedNotice()
            prefs.edit {
                putBoolean(WP8Migration.KEY_NOTICE_SHOWN, true)
                putString(KEY_SHOWN_WELCOME_FOR_VERSION, currentVersion)
            }
            return
        }

        if (shownForVersion != currentVersion) {
            // Welcome not shown for this version yet, show it
            if (shownForVersion == null) {
                showWelcomeToWindows()
            } else {
                showWelcomeToWindows(showChangeLog = true)
            }

            // Save that we've shown it for this version
            prefs.edit { putString(KEY_SHOWN_WELCOME_FOR_VERSION, currentVersion) }
        }
    }

    /**
     * Tells someone who was running Windows Phone 8.1 where it went.
     *
     * Shown once, on the first launch after it moved out. Without it the launcher simply
     * looks different one morning, which reads as a fault rather than a change - the
     * whole shell is replaced, and nothing on screen would say why.
     *
     * The keyboard gets its own line, and only when it is actually the one in use: it is
     * the part of the phone theme that leaves the launcher entirely, and Android will
     * quietly fall back to another one without saying so.
     */
    private fun showWindowsPhoneMovedNotice() {
        val message = buildString {
            append("Windows Phone 8 is now its own app.\n\n")
            append("It has moved out of Windows Launcher so it can grow on its own, ")
            append("and this desktop has been set back to Windows Vista.\n\n")
            append("Your Start screen, tiles, colours and icons have been kept. ")
            append("Install Windows Phone Launcher and it will offer to bring them across.")
            if (isWindowsPhoneKeyboardActive()) {
                append("\n\nYour Windows Phone keyboard moved with it, so your phone has ")
                append("switched to another one for now.")
            }
            append("\n\nOpen the download page?")
        }

        showConfirmDialog("Windows Phone 8 has moved", message, onConfirm = {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, WINDOWS_PHONE_LAUNCHER_URL.toUri()))
            }.onFailure {
                Log.w("MainActivity", "Nothing on this phone opens a web page", it)
            }
        })
    }

    /** Whether the phone theme's keyboard is the input method currently in use. */
    private fun isWindowsPhoneKeyboardActive(): Boolean = runCatching {
        android.provider.Settings.Secure.getString(
            contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD
        )?.contains("WP81KeyboardService") == true
    }.getOrDefault(false)

    /** The About box is licensed to the phone it runs on. */
    private fun fillWin31AboutBox(contentView: View) {
        val manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        contentView.findViewById<TextView>(R.id.licensed_device)?.text =
            if (Build.MODEL.startsWith(manufacturer, ignoreCase = true)) Build.MODEL else "$manufacturer ${Build.MODEL}"
        contentView.findViewById<TextView>(R.id.licensed_android)?.text = "Android ${Build.VERSION.RELEASE}"
    }

    private fun showWelcomeToWindows(showChangeLog: Boolean = false) {
        // Get theme preferences
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        // Determine the layout based on theme and flavor
        val theme = themeManager.getSelectedTheme()
        val layoutRes = when (theme) {
            AppTheme.WindowsClassic -> {
                val flavor = prefs.getString(KEY_START_BANNER_98, "start_banner_98") ?: "start_banner_98"
                when (flavor) {
                    "start_banner_95" -> R.layout.program_welcome_95
                    "start_banner_98" -> R.layout.program_welcome_98
                    "start_banner_2000" -> R.layout.program_welcome_2000
                    "start_banner_me" -> R.layout.program_welcome_me
                    else -> R.layout.program_welcome_98
                }
            }
            AppTheme.WindowsVista, AppTheme.Windows7 -> R.layout.program_welcome_vista
            AppTheme.WindowsXP -> R.layout.program_welcome_xp
            // Windows 3.1 had no Welcome screen; it gets its About box
            AppTheme.Windows31 -> R.layout.program_welcome_31
        }

        // Create MediaPlayer for welcome sound - choose based on theme
        val soundRes = when (theme) {
            AppTheme.WindowsClassic -> {
                val flavor = prefs.getString(KEY_START_BANNER_98, "start_banner_98") ?: "start_banner_98"
                when (flavor) {
                    "start_banner_95", "start_banner_98" -> R.raw.welcome_98
                    else -> R.raw.welcome
                }
            }
            AppTheme.WindowsVista -> R.raw.welcome_vista
            // Windows 7 had no welcome music; this is Kalimba, from the Sample Music it shipped.
            AppTheme.Windows7 -> R.raw.welcome_win7
            AppTheme.WindowsXP -> R.raw.welcome
            AppTheme.Windows31 -> R.raw.welcome_win31
        }
        val welcomeMediaPlayer = MediaPlayer.create(this, soundRes)
        welcomeMediaPlayer.isLooping = true
        welcomeMediaPlayer.start()

        // Create Windows-style dialog with correct theme from start
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.setTitle(when (theme) {
            AppTheme.Windows7 -> "Getting Started"
            AppTheme.Windows31 -> "About Windows"
            else -> "Welcome to Windows"
        })
        windowsDialog.setTaskbarIcon(themeManager.getWindowsIcon())

        // Inflate the welcome content
        val contentView = layoutInflater.inflate(layoutRes, null)
        windowsDialog.setContentView(contentView)

        // Set window size based on layout
        val (width, height) = when (layoutRes) {
            R.layout.program_welcome_xp -> Pair(354, 286)
            R.layout.program_welcome_vista -> Pair(354, 286)
            R.layout.program_welcome_31 -> Pair(395, 440)
            else -> Pair(354, 258)
        }
        windowsDialog.setWindowSize(width, height)

        // Get reference to the welcome text TextView
        val welcomeTextView = contentView.findViewById<TextView>(R.id.welcome_text)
        val closeButton = contentView.findViewById<View>(R.id.close_button)
        val backgroundImageView = contentView.findViewById<ImageView>(R.id.background)
        val welcomeButton = contentView.findViewById<View>(R.id.welcome_button)
        val changeLogButton = contentView.findViewById<View>(R.id.change_log_button)

        // Determine which drawables to use based on theme and flavor
        val (welcomeDrawable, changeLogDrawable) = when (theme) {
            AppTheme.WindowsClassic -> {
                val flavor = prefs.getString(KEY_START_BANNER_98, "start_banner_98") ?: "start_banner_98"
                when (flavor) {
                    "start_banner_95" -> Pair(R.drawable.welcome_95_welcome, R.drawable.welcome_95_change_log)
                    "start_banner_98" -> Pair(R.drawable.welcome_98_welcome, R.drawable.welcome_98_change_log)
                    "start_banner_2000" -> Pair(R.drawable.welcome_2000_welcome, R.drawable.welcome_2000_change_log)
                    "start_banner_me" -> Pair(R.drawable.welcome_me_welcome, R.drawable.welcome_me_change_log)
                    else -> Pair(R.drawable.welcome_98_welcome, R.drawable.welcome_98_change_log)
                }
            }
            AppTheme.WindowsVista -> Pair(R.drawable.welcome_vista_welcome, R.drawable.welcome_vista_change_log)
            AppTheme.Windows7 -> Pair(R.drawable.welcome_win7_welcome, R.drawable.welcome_win7_welcome)
            AppTheme.WindowsXP -> Pair(R.drawable.welcome_xp_welcome, R.drawable.welcome_xp_change_log)
            AppTheme.Windows31 -> Pair(R.drawable.win31_about_logo, R.drawable.win31_about_logo)
        }
        // Windows 7 shares Vista's layout, whose picture is Vista's; set the theme's own
        backgroundImageView?.setImageResource(welcomeDrawable)

        // Get version name
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            "Unknown"
        }

        // Set welcome message based on theme
        val welcomeMessage = "Windows has updated to version $versionName, tap 'Change Log' to see what's new!\n\nIf you like what I'm building, buy me a coffee here: https://buymeacoffee.com/jovanovski.\n\nThis is a passion project from Gorjan Jovanovski, a developer who grew up with these aesthetics and prefers them over new design any day.\n\nIf you're a 80s or 90s kid, you remember these days fondly, and this is a change to relive them on a modern daily driver, in your pocket!\n\nA few tips:\n1) Tap on things that look tappable, chances are they are.\n2) Swipe back to close the active open window.\n3) Swipe up, down and right on the desktop for different actions.\n4) Long press on the desktop to change wallpapers and themes.\n5) There are multiple Windows apps in the start menu, all with their own purpose.\n\nAll the copyrighted information belongs to their respective authors, the aim here is to just recreate nostalgia for fun.\n\nThe music you're listening to from the legendary Stan LePard, rest in peace!\n\nFor any feature requests, drop me an email at hey@gorjan.rocks\n\nThanks for using Windows!"

        // Function to format changelog text
        fun fetchChangeLogFromGitHub(callback: (String) -> Unit) {
            Thread {
                try {
                    val url = URL("https://api.github.com/repos/jovanovski/windowslauncher/releases")
                    val connection = url.openConnection() as HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
                    connection.connectTimeout = 10000
                    connection.readTimeout = 10000

                    val responseCode = connection.responseCode
                    if (responseCode == HttpURLConnection.HTTP_OK) {
                        val response = connection.inputStream.bufferedReader().use { it.readText() }
                        val gson = Gson()
                        val releases = gson.fromJson(response, com.google.gson.JsonArray::class.java)

                        if (releases == null || releases.size() == 0) {
                            callback("No changelog available")
                            return@Thread
                        }

                        val builder = StringBuilder()
                        builder.append("Change Log\n\n")

                        // Releases are already sorted from most recent to oldest by GitHub API
                        for (i in 0 until releases.size()) {
                            val release = releases[i].asJsonObject
                            val name = release.get("name")?.asString ?: release.get("tag_name")?.asString ?: "Unknown Version"
                            val body = release.get("body")?.asString ?: ""

                            builder.append("$name\n")
                            if (body.isNotEmpty()) {
                                builder.append("$body\n")
                            }

                            if (i < releases.size() - 1) {
                                builder.append("\n")
                            }
                        }

                        callback(builder.toString())
                    } else {
                        Log.e("MainActivity", "Failed to fetch changelog: HTTP $responseCode")
                        callback("Failed to load changelog from GitHub")
                    }

                    connection.disconnect()
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error fetching changelog from GitHub", e)
                    callback("Error loading changelog: ${e.message}")
                }
            }.start()
        }

        // Set welcome message with automatic link detection
        val versionTextView = contentView.findViewById<TextView>(R.id.version)

        // Set version text (using the versionName we already retrieved)
        versionTextView?.text = if (theme is AppTheme.Windows31) "Version $versionName" else "Version: $versionName"
        if (theme is AppTheme.Windows31) fillWin31AboutBox(contentView)
        // Vista's header is dark; Windows 7's Getting Started banner is pale
        if (theme is AppTheme.Windows7) versionTextView?.setTextColor(Color.parseColor("#1E395B"))

        // Set welcome text and auto-linkify URLs and email addresses
        welcomeTextView.text = welcomeMessage
        Linkify.addLinks(welcomeTextView, Linkify.WEB_URLS or Linkify.EMAIL_ADDRESSES)
        welcomeTextView.movementMethod = LinkMovementMethod.getInstance()
        welcomeTextView.setLinkTextColor(Color.parseColor("#0000FF")) // Windows blue

        // Now add custom clickable spans on top of auto-linkified text
        val spannableString = SpannableString(welcomeTextView.text)

        // Make "Windows" (first word) clickable to open GitHub repo
        val windowsStart = welcomeMessage.indexOf("Windows")
        val windowsEnd = windowsStart + "Windows".length

        if (windowsStart != -1) {
            val windowsClickableSpan = object : ClickableSpan() {
                override fun onClick(widget: View) {
                    showInternetExplorerDialog("https://github.com/jovanovski/windowslauncher/")
                }

                override fun updateDrawState(ds: TextPaint) {
                    super.updateDrawState(ds)
                    ds.isUnderlineText = true
                    ds.color = Color.BLUE
                }
            }
            spannableString.setSpan(windowsClickableSpan, windowsStart, windowsEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        // Make "Change Log" clickable
        val changeLogStart = welcomeMessage.indexOf("Change Log")
        val changeLogEnd = changeLogStart + "Change Log".length

        if (changeLogStart != -1) {
            val changeLogClickableSpan = object : ClickableSpan() {
                override fun onClick(widget: View) {
                    changeLogButton?.performClick()
                }

                override fun updateDrawState(ds: TextPaint) {
                    super.updateDrawState(ds)
                    ds.isUnderlineText = true
                    ds.color = Color.BLUE
                }
            }
            spannableString.setSpan(changeLogClickableSpan, changeLogStart, changeLogEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        // Make "Gorjan Jovanovski" clickable
        val gorjanStart = welcomeMessage.indexOf("Gorjan Jovanovski")
        val gorjanEnd = gorjanStart + "Gorjan Jovanovski".length

        if (gorjanStart != -1) {
            val gorjanClickableSpan = object : ClickableSpan() {
                override fun onClick(widget: View) {
                    showInternetExplorerDialog("https://gorjan.rocks")
                }

                override fun updateDrawState(ds: TextPaint) {
                    super.updateDrawState(ds)
                    ds.isUnderlineText = true
                    ds.color = Color.BLUE
                }
            }
            spannableString.setSpan(gorjanClickableSpan, gorjanStart, gorjanEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        welcomeTextView.text = spannableString

        // Set up button click listeners to switch between welcome and changelog
        welcomeButton?.setOnClickListener {
            // Switch to welcome image
            backgroundImageView.setImageResource(welcomeDrawable)

            // Restore welcome text with clickable links
            welcomeTextView.text = spannableString
            welcomeTextView.movementMethod = LinkMovementMethod.getInstance()
            welcomeTextView.setLinkTextColor(Color.parseColor("#0000FF")) // Windows blue
        }

        // Windows 3.1's box has one button for both; it flips between them
        var showingChangeLog = false

        changeLogButton?.setOnClickListener {
            if (theme is AppTheme.Windows31 && showingChangeLog) {
                showingChangeLog = false
                (changeLogButton as? TextView)?.text = "Log"
                backgroundImageView.setImageResource(welcomeDrawable)
                welcomeTextView.text = spannableString
                welcomeTextView.movementMethod = LinkMovementMethod.getInstance()
                return@setOnClickListener
            }
            showingChangeLog = true
            (changeLogButton as? TextView)?.takeIf { theme is AppTheme.Windows31 }?.text = "Read Me"

            // Switch to changelog image
            backgroundImageView.setImageResource(changeLogDrawable)

            // Show loading message
            welcomeTextView.text = "Loading changelog..."
            welcomeTextView.movementMethod = null

            // Fetch and display changelog from GitHub
            fetchChangeLogFromGitHub { changeLogText ->
                runOnUiThread {
                    welcomeTextView.text = changeLogText
                    // Make URLs in the changelog clickable with Windows blue color
                    Linkify.addLinks(welcomeTextView, Linkify.WEB_URLS)
                    welcomeTextView.movementMethod = LinkMovementMethod.getInstance()
                    welcomeTextView.setLinkTextColor(Color.parseColor("#0000FF")) // Windows blue
                }
            }
        }

        // Set up close button click handler
        closeButton?.setOnClickListener {
            welcomeMediaPlayer.stop()
            welcomeMediaPlayer.release()
            floatingWindowManager.removeWindow(windowsDialog)
        }

        windowsDialog.setOnCloseListener {
            welcomeMediaPlayer.stop()
            welcomeMediaPlayer.release()
        }

        // Set context menu reference and show as floating window
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // Trigger change log if requested
        if (showChangeLog) {
            changeLogButton?.performClick()
        }
    }

    /**
     * The bundled wallpapers, by name - and by picture only where one is going to be drawn.
     *
     * [previewPx] is the longest edge the caller is going to draw one at; zero decodes
     * nothing at all. This used to decode every asset at full resolution unconditionally.
     * Seventy-two wallpapers between 800x600 and 1290x2796 come to some hundreds of
     * megabytes, and the picker - which draws none of them, it is a list of names - paid it
     * in full every time it opened. It was the largest thing in the heap.
     */
    private fun loadWallpapers(previewPx: Int = 0): List<WallpaperItem> {
        val wallpapers = mutableListOf<WallpaperItem>()

        // Load all wallpapers from assets in alphabetical order
        try {
            val assetManager = assets
            val wallpaperFiles = (assetManager.list("wallpapers") ?: arrayOf()).sorted()

            for (fileName in wallpaperFiles) {
                if (fileName.matches(".*\\.(png|jpg|jpeg|webp)$".toRegex(RegexOption.IGNORE_CASE)) && fileName != "README.txt") {
                    val filePath = "wallpapers/$fileName"
                    wallpapers.add(WallpaperItem(
                        name = fileName.substringBeforeLast("."),
                        drawable = if (previewPx > 0) loadWallpaperPreview(filePath, previewPx) else null,
                        isCurrent = false,
                        filePath = filePath,
                        isBuiltIn = false
                    ))
                }
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to load wallpapers", e)
        }

        return wallpapers
    }

    /**
     * One bundled wallpaper, decoded small enough for a preview and no smaller.
     *
     * Every surface that shows these shows them tiny - the picker's 138x102dp monitor - so
     * they are sampled down on the way in rather than decoded whole and scaled by the draw.
     * A wallpaper at 1290x2796 is 14MB held to fill a thumbnail.
     */
    private fun loadWallpaperPreview(
        path: String,
        maxPx: Int = WALLPAPER_PREVIEW_PX
    ): Drawable? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds, maxPx, maxPx)
        }
        val decoded = assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
        // Sampling only halves, so a tall wallpaper still lands well above the square it is
        // going in - 1344x2992 asked down to 252 comes back 336x748, a megabyte apiece.
        // Scaled the rest of the way and the intermediate dropped, each one costs what it
        // draws.
        decoded?.let { bitmap ->
            val longest = maxOf(bitmap.width, bitmap.height)
            if (longest <= maxPx) return@let bitmap
            val scale = maxPx / longest.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
            if (scaled !== bitmap) bitmap.recycle()
            scaled
        }?.toDrawable(resources)
    } catch (e: Exception) {
        Log.w("MainActivity", "Failed to load wallpaper preview: $path", e)
        null
    }

    private fun applyCustomWallpaper(wallpaperItem: WallpaperItem) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val (pathKey, uriKey) = getCurrentThemeWallpaperKeys()

        // All wallpapers are now from assets
        wallpaperItem.filePath?.let { filePath ->
            prefs.edit {
                putString(pathKey, filePath)
                // Clear URI when setting asset wallpaper
                remove(uriKey)
            }
            applyCustomWallpaperFromAssets(filePath)
        }
    }
    
    /** True if a bundled asset exists at [path] under assets/. */
    private fun assetExists(path: String): Boolean = try {
        assets.open(path).close(); true
    } catch (e: Exception) { false }

    /**
     * The Plus! theme's bundled wallpaper asset path (plus95/<slug>/wall.jpg) if it ships one,
     * else null. Themes without a wall.jpg (e.g. the Plus! 98 set) return null so callers fall
     * back to the default Classic wallpaper.
     */
    private fun plus95WallpaperPath(slug: String): String? {
        if (slug == ThemeManager.PLUS95_DEFAULT) return null
        val path = themeManager.plus95Path(slug, "wall.jpg")
        return if (assetExists(path)) path else null
    }

    private fun applyCustomWallpaperFromAssets(filePath: String) {
        try {
            val inputStream = assets.open(filePath)
            val drawable = Drawable.createFromStream(inputStream, filePath)
            inputStream.close()

            if (drawable != null) {
                applyWallpaperDrawable(drawable)
                Log.d("MainActivity", "Applied custom wallpaper: $filePath")
            } else {
                throw Exception("Failed to create drawable from asset")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to apply custom wallpaper: $filePath", e)
        }
    }

    /**
     * Pans an ImageView's image horizontally using a focusX in [0,1] (0.5 == CENTER_CROP).
     * Uses MATRIX scaleType and clamps so the image always covers the view.
     */
    private fun applyWallpaperFocusXToImageView(imageView: ImageView, focusX: Float) {
        val drawable = imageView.drawable ?: return
        val imgWidth = drawable.intrinsicWidth.toFloat()
        val imgHeight = drawable.intrinsicHeight.toFloat()
        if (imgWidth <= 0f || imgHeight <= 0f) return

        val viewWidth = imageView.width.toFloat()
        val viewHeight = imageView.height.toFloat()
        if (viewWidth <= 0f || viewHeight <= 0f) {
            imageView.post { applyWallpaperFocusXToImageView(imageView, focusX) }
            return
        }

        val scale = maxOf(viewWidth / imgWidth, viewHeight / imgHeight)
        val scaledImgWidth = imgWidth * scale
        val scaledImgHeight = imgHeight * scale

        val clampedFocusX = focusX.coerceIn(0f, 1f)
        var translateX = viewWidth / 2f - clampedFocusX * scaledImgWidth
        val minTranslateX = minOf(viewWidth - scaledImgWidth, 0f)
        translateX = translateX.coerceIn(minTranslateX, 0f)
        val translateY = (viewHeight - scaledImgHeight) / 2f

        val matrix = android.graphics.Matrix()
        matrix.setScale(scale, scale)
        matrix.postTranslate(translateX, translateY)

        imageView.scaleType = ImageView.ScaleType.MATRIX
        imageView.imageMatrix = matrix
    }

    private fun getWallpaperImageView(): ImageView? {
        return findViewById<RelativeLayout>(R.id.main_background)?.findViewWithTag<ImageView>("wallpaper")
    }

    /**
     * Starts (or restarts) the wallpaper slide animation if the setting is enabled.
     * The wallpaper slowly pans from X offset 0 to the max X offset and back, looping.
     * The configured duration covers the whole 0 -> max -> 0 cycle.
     */
    private fun startWallpaperSlideIfEnabled() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_SLIDE_WALLPAPER_ENABLED, false)) return

        val wallpaperImageView = getWallpaperImageView() ?: return
        val drawable = wallpaperImageView.drawable ?: return
        val imgWidth = drawable.intrinsicWidth.toFloat()
        val imgHeight = drawable.intrinsicHeight.toFloat()
        val viewWidth = wallpaperImageView.width.toFloat()
        val viewHeight = wallpaperImageView.height.toFloat()

        // Cancel any running loop (don't restore the manual offset; we're about to drive it).
        wallpaperSlideRunnable?.let { wallpaperImageView.removeCallbacks(it) }
        wallpaperSlideRunnable = null

        // Wait until the view is laid out and the drawable has real dimensions.
        if (imgWidth <= 0f || imgHeight <= 0f || viewWidth <= 0f || viewHeight <= 0f) {
            wallpaperImageView.post { startWallpaperSlideIfEnabled() }
            return
        }

        // The image is scaled to cover the view (center-crop). Work out exactly how many pixels
        // of horizontal slack there are: that's the full distance we can pan.
        val scale = maxOf(viewWidth / imgWidth, viewHeight / imgHeight)
        val scaledImgWidth = imgWidth * scale
        val scaledImgHeight = imgHeight * scale
        val panRangePx = scaledImgWidth - viewWidth // >= 0; total horizontal travel
        val translateY = (viewHeight - scaledImgHeight) / 2f

        Log.d("WPSLIDE", "START img=${imgWidth}x${imgHeight} view=${viewWidth}x${viewHeight} scale=$scale scaledW=$scaledImgWidth panRangePx=$panRangePx")

        // Nothing to slide if the image isn't wider than the view.
        if (panRangePx < 1f) {
            applyWallpaperFocusXToImageView(wallpaperImageView, 0.5f)
            return
        }

        val durationSeconds = prefs.getSafeInt(KEY_SLIDE_WALLPAPER_DURATION, DEFAULT_SLIDE_WALLPAPER_DURATION)
        // durationSeconds is the ONE-WAY time (left edge -> right edge); round trip is 2x.
        val cycleMs = durationSeconds * 2 * 1000L
        // Easing should total ~2s per leg: 1s ramping up + 1s ramping down, with the rest of the
        // leg at constant speed. The ramp covers (1s / leg duration) of each end.
        val rampFraction = (1f / durationSeconds).coerceIn(0.01f, 0.5f)

        // Drive from REAL elapsed time via a per-frame Choreographer callback (postOnAnimation),
        // which ignores the system "Animator duration scale" developer setting, so the configured
        // duration is honored exactly. Translate X goes 0 -> -panRangePx -> 0, eased in/out.
        // Offset the start so we resume from where the slide last stopped (e.g. after backgrounding).
        val startTime = android.os.SystemClock.uptimeMillis() - (wallpaperSlidePositionMs % cycleMs)
        var frameCount = 0
        val runnable = object : Runnable {
            override fun run() {
                if (wallpaperSlideRunnable !== this) return // superseded/stopped
                val elapsed = (android.os.SystemClock.uptimeMillis() - startTime) % cycleMs
                wallpaperSlidePositionMs = elapsed // remember where we are so we can resume later
                val phase = elapsed.toFloat() / cycleMs.toFloat()
                // Linear progress of the current leg: 0->1 going out, 1->0 coming back.
                val legProgress = if (phase < 0.5f) phase * 2f else 2f - phase * 2f
                // Ease in/out so it accelerates from and decelerates to rest at each end (~1s each),
                // with a constant-speed glide through the middle.
                val eased = easeWithRamp(legProgress, rampFraction)
                val translateX = -panRangePx * eased

                val matrix = android.graphics.Matrix()
                matrix.setScale(scale, scale)
                matrix.postTranslate(translateX, translateY)
                wallpaperImageView.scaleType = ImageView.ScaleType.MATRIX
                wallpaperImageView.imageMatrix = matrix

                if (frameCount % 30 == 0) {
                    Log.d("WPSLIDE", "elapsedMs=$elapsed legProgress=$legProgress eased=$eased translateX=$translateX")
                }
                frameCount++
                wallpaperImageView.postOnAnimation(this)
            }
        }
        wallpaperSlideRunnable = runnable
        wallpaperImageView.postOnAnimation(runnable)
    }

    /**
     * Eases progress t in [0,1] -> [0,1] with smooth (cosine) acceleration over the first [ramp]
     * fraction, a constant-speed glide through the middle, and symmetric deceleration over the
     * last [ramp] fraction. Velocity starts and ends at zero. ramp=0.5 eases the whole leg;
     * smaller values make the ease shorter (0.25 = half as long, longer constant-speed middle).
     */
    private fun easeWithRamp(t: Float, ramp: Float): Float {
        val x = t.coerceIn(0f, 1f)
        val r = ramp.coerceIn(0.001f, 0.5f)
        val vMax = 1f / (1f - r) // peak speed so total travel is exactly 1
        val pi = Math.PI.toFloat()
        return when {
            x < r -> vMax / 2f * (x - (r / pi) * kotlin.math.sin(pi * x / r))
            x <= 1f - r -> vMax * r / 2f + vMax * (x - r)
            else -> {
                val s = 1f - x
                1f - vMax / 2f * (s - (r / pi) * kotlin.math.sin(pi * s / r))
            }
        }
    }

    /**
     * Stops the wallpaper slide animation and restores the saved (manual) focus X offset.
     */
    private fun stopWallpaperSlide() {
        val running = wallpaperSlideRunnable
        wallpaperSlideRunnable = null
        val wallpaperImageView = getWallpaperImageView() ?: return
        running?.let { wallpaperImageView.removeCallbacks(it) }
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val focusX = prefs.getSafeFloat(getCurrentThemeWallpaperFocusXKey(), 0.5f)
        applyWallpaperFocusXToImageView(wallpaperImageView, focusX)
    }

    private fun applyWallpaperDrawable(drawable: Drawable, uri: Uri? = null) {
        val mainBackground = findViewById<RelativeLayout>(R.id.main_background)

        // Create or find existing wallpaper ImageView
        var wallpaperImageView = mainBackground.findViewWithTag<ImageView>("wallpaper")

        if (wallpaperImageView == null) {
            // Create new ImageView for wallpaper
            wallpaperImageView = ImageView(this)
            wallpaperImageView.tag = "wallpaper"
            wallpaperImageView.scaleType = ImageView.ScaleType.MATRIX
            wallpaperImageView.adjustViewBounds = false

            // The wallpaper uses a MATRIX scale type whose crop/pan is computed from the view's
            // size. When that size changes (e.g. an orientation change), recompute the matrix so
            // the wallpaper re-fits the new dimensions instead of keeping a stale transform.
            wallpaperImageView.addOnLayoutChangeListener { view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                val sizeChanged = (right - left) != (oldRight - oldLeft) || (bottom - top) != (oldBottom - oldTop)
                if (sizeChanged) {
                    val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    if (prefs.getBoolean(KEY_SLIDE_WALLPAPER_ENABLED, false)) {
                        // Restart the slide so it recomputes its pan range for the new size.
                        startWallpaperSlideIfEnabled()
                    } else {
                        val fx = prefs.getSafeFloat(getCurrentThemeWallpaperFocusXKey(), 0.5f)
                        applyWallpaperFocusXToImageView(view as ImageView, fx)
                    }
                }
            }

            // Add as first child (behind everything else)
            val layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.MATCH_PARENT,
                RelativeLayout.LayoutParams.MATCH_PARENT
            )
            mainBackground.addView(wallpaperImageView, 0, layoutParams)
        }

        // Set the wallpaper image
        wallpaperImageView.setImageDrawable(drawable)

        // Apply the saved horizontal focus offset for the current theme
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val focusX = prefs.getSafeFloat(getCurrentThemeWallpaperFocusXKey(), 0.5f)
        applyWallpaperFocusXToImageView(wallpaperImageView, focusX)

        // Resume sliding the wallpaper if the setting is enabled (new ImageView/drawable).
        startWallpaperSlideIfEnabled()

        // Remove any background from the RelativeLayout
        mainBackground.background = null

        // If URI is provided, save it to SharedPreferences
        if (uri != null) {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            val (pathKey, uriKey) = getCurrentThemeWallpaperKeys()

            // Release any existing persistent URI permission for this theme
            val oldUri = prefs.getString(uriKey, null)
            if (oldUri != null) {
                try {
                    val oldUriParsed = oldUri.toUri()
                    contentResolver.releasePersistableUriPermission(
                        oldUriParsed,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    Log.d("MainActivity", "Released old persistent URI permission for: $oldUri")
                } catch (e: Exception) {
                    Log.w("MainActivity", "Could not release old URI permission for: $oldUri", e)
                }
            }

            // Save the URI as current wallpaper for the current theme
            prefs.edit {
                putString(uriKey, uri.toString())
                // Clear path when setting custom URI
                remove(pathKey)
            }
            Log.d("MainActivity", "Saved custom wallpaper URI: $uri")
        }
    }

    /**
     * Release wallpaper bitmap to save memory when app goes to background
     */
    private fun releaseWallpaperBitmap() {
        try {
            val mainBackground = findViewById<RelativeLayout>(R.id.main_background)
            val wallpaperImageView = mainBackground.findViewWithTag<ImageView>("wallpaper")

            if (wallpaperImageView != null) {
                wallpaperImageView.setImageDrawable(null)
                Log.d("MainActivity", "Released wallpaper bitmap to save memory")
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Error releasing wallpaper bitmap", e)
        }
    }

    /**
     * Reload wallpaper bitmap when app returns to foreground
     */
    private fun reloadWallpaperBitmap() {
        try {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            val (pathKey, uriKey) = getCurrentThemeWallpaperKeys()

            // Check if we have a custom wallpaper URI
            val uriString = prefs.getString(uriKey, null)
            if (uriString != null) {
                val uri = uriString.toUri()

                // Reload with downsampling
                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }

                contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }

                val displayMetrics = resources.displayMetrics
                val targetWidth = minOf(displayMetrics.widthPixels, 1080)
                val targetHeight = minOf(displayMetrics.heightPixels, 1920)

                options.inSampleSize = calculateInSampleSize(options, targetWidth, targetHeight)
                options.inJustDecodeBounds = false
                options.inPreferredConfig = Bitmap.Config.RGB_565

                val bitmap = contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }

                if (bitmap != null) {
                    val drawable = bitmap.toDrawable(resources)
                    applyWallpaperDrawable(drawable)
                    Log.d("MainActivity", "Reloaded wallpaper bitmap: ${bitmap.width}x${bitmap.height}, ${bitmap.byteCount / 1024}KB")
                }
            } else {
                // Check for built-in wallpaper path
                val path = prefs.getString(pathKey, null)
                if (path != null) {
                    try {
                        val drawable = Drawable.createFromStream(assets.open(path), path)
                        if (drawable != null) {
                            applyWallpaperDrawable(drawable)
                            Log.d("MainActivity", "Reloaded built-in wallpaper: $path")
                        }
                    } catch (e: Exception) {
                        Log.w("MainActivity", "Could not reload built-in wallpaper: $path", e)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Error reloading wallpaper bitmap", e)
        }
    }

    /**
     * Calculate sample size for bitmap downsampling to reduce memory usage
     */
    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height: Int, width: Int) = options.run { outHeight to outWidth }
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight: Int = height / 2
            val halfWidth: Int = width / 2

            // Calculate the largest inSampleSize value that is a power of 2 and keeps both
            // height and width larger than the requested height and width
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }

        Log.d("MainActivity", "Image downsampling: ${width}x${height} -> target ${reqWidth}x${reqHeight}, sample size: $inSampleSize")
        return inSampleSize
    }

    private fun handleSelectedImage(uri: Uri) {
        try {
            // First, decode with inJustDecodeBounds=true to check dimensions
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }

            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }

            Log.d("MainActivity", "Original wallpaper size: ${options.outWidth}x${options.outHeight}")

            // Calculate target size based on screen dimensions (limit to 1080p for memory efficiency)
            val displayMetrics = resources.displayMetrics
            val targetWidth = minOf(displayMetrics.widthPixels, 1080)
            val targetHeight = minOf(displayMetrics.heightPixels, 1920)

            // Calculate inSampleSize
            options.inSampleSize = calculateInSampleSize(options, targetWidth, targetHeight)

            // Decode bitmap with inSampleSize set and use RGB_565 for non-transparent images (50% memory savings)
            options.inJustDecodeBounds = false
            options.inPreferredConfig = Bitmap.Config.RGB_565 // 50% memory vs ARGB_8888

            val bitmap = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }

            if (bitmap != null) {
                Log.d("MainActivity", "Downsampled wallpaper size: ${bitmap.width}x${bitmap.height}, memory: ${bitmap.byteCount / 1024}KB")

                val drawable = bitmap.toDrawable(resources)

                // Take persistent URI permission to survive app updates. A solid colour is
                // our own file:// and has none to take.
                if (uri.scheme == android.content.ContentResolver.SCHEME_CONTENT) try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    Log.d("MainActivity", "Took persistent URI permission for: $uri")
                } catch (e: SecurityException) {
                    Log.w("MainActivity", "Could not take persistent URI permission for: $uri", e)
                    // Continue anyway, the URI might still work temporarily
                }

                // Show wallpaper target selection dialog FIRST, before applying anything
                // The dialog will handle applying the wallpaper based on user selection
                showWallpaperTargetDialog(null, uri, drawable)
                Log.d("MainActivity", "Showing wallpaper target dialog for custom wallpaper: $uri")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to load custom wallpaper from device", e)
        }
    }

    private fun applyThemeFontsToDialog(contentView: View) {
        val fontResId = fontManager.getFontFamilyRes(themeManager.getSelectedTheme())

        val typeface = try {
            androidx.core.content.res.ResourcesCompat.getFont(this, fontResId)
        } catch (e: Exception) {
            null
        }

        // Find TextViews by traversing the view hierarchy
        applyFontToAllTextViews(contentView, typeface)
    }

    private fun applyFontToAllTextViews(parent: View, typeface: android.graphics.Typeface?) {
        if (parent is TextView) {
            parent.typeface = typeface
        } else if (parent is ViewGroup) {
            for (i in 0 until parent.childCount) {
                applyFontToAllTextViews(parent.getChildAt(i), typeface)
            }
        }
    }

    // Helper methods for theme-based font management
    fun getThemePrimaryFont(): android.graphics.Typeface? {
        val typedValue = android.util.TypedValue()
        return if (theme.resolveAttribute(R.attr.primaryFontFamily, typedValue, true)) {
            androidx.core.content.res.ResourcesCompat.getFont(this, typedValue.resourceId)
        } else {
            null
        }
    }

    private fun getThemeSecondaryFont(): android.graphics.Typeface? {
        val typedValue = android.util.TypedValue()
        return if (theme.resolveAttribute(R.attr.secondaryFontFamily, typedValue, true)) {
            androidx.core.content.res.ResourcesCompat.getFont(this, typedValue.resourceId)
        } else {
            null
        }
    }

    fun applyThemeFontToTextView(textView: TextView, usePrimary: Boolean = true) {
        val font = if (usePrimary) getThemePrimaryFont() else getThemeSecondaryFont()
        textView.typeface = font
    }

    private fun swapTaskbarLayout(layoutResId: Int) {
        val oldTaskbar = findViewById<View>(R.id.taskbar_container)

        if (oldTaskbar != null) {
            // Store the layout parameters from the old taskbar
            val layoutParams = oldTaskbar.layoutParams
            val oldParent = oldTaskbar.parent as ViewGroup
            val indexInParent = oldParent.indexOfChild(oldTaskbar)

            // Remove the old taskbar
            oldParent.removeView(oldTaskbar)

            // Inflate the new taskbar layout
            val newTaskbar = layoutInflater.inflate(layoutResId, null)
            newTaskbar.id = R.id.taskbar_container

            // The Aero taskbars are taller than their glass, to leave room for the orb
            val taskbarHeight = (themeManager.getTaskbarHeightDp(themeManager.getSelectedTheme()) *
                resources.displayMetrics.density).toInt()

            // Update layout params with new height
            if (layoutParams is RelativeLayout.LayoutParams) {
                layoutParams.height = taskbarHeight
            }
            newTaskbar.layoutParams = layoutParams

            // Add the new taskbar at the same position
            oldParent.addView(newTaskbar, indexInParent)

            // Re-initialize taskbar elements and event handlers
            initializeTaskbarElements()
        }
    }

    private fun initializeTaskbarElements() {
        dateDay = findViewById(R.id.date_day)
        dateOrdinal = findViewById(R.id.date_ordinal)
        clockTime = findViewById(R.id.clock_time)

        // Reinitialize update icon and restore its state
        updateIcon = findViewById(R.id.update_icon)
        Log.d("MainActivity", "initializeTaskbarElements: updateIcon reinitialized")

        // Restore update icon visibility if an update was previously detected
        if (updateDownloadLink != null) {
            updateIcon.visibility = View.VISIBLE
            Log.d("MainActivity", "initializeTaskbarElements: Restored update icon visibility to VISIBLE")
        }

        // Set up update icon click listener
        updateIcon.setOnClickListener {
            updateDownloadLink?.let { link ->
                try {
//                    val intent = Intent(Intent.ACTION_VIEW)
//                    intent.data = link.toUri()
//                    startActivity(intent)
//                    playClickSound()
                    showInternetExplorerDialog(link)
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error opening update link", e)
                }
            }
        }

        // Set up start button click
        val startButton = findViewById<ImageView>(R.id.start_button)
        startButton.setOnClickListener {
            Log.d("MainActivity", "Start button clicked!")
            playClickSound()
            toggleStartMenu()
        }

        // Add long press listener to start button
        startButton.setOnLongClickListener { view ->
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            val x = (location[0] + view.width / 2).toFloat()
            val y = (location[1] + view.height / 2).toFloat()
            showStartMenuContextMenu(x, y)
            true
        }

        // Set up taskbar empty space click
        handler.post {
            try {
                val taskbarContainer = findViewById<View>(R.id.taskbar_container)
                val taskbarEmptySpace = taskbarContainer.findViewById<View>(R.id.taskbar_empty_space)
                taskbarEmptySpace?.setOnClickListener {
                    Log.d("MainActivity", "Taskbar empty space clicked!")
                    if (isTapTaskbarToSearchEnabled()) launchWebSearch()
                }
            } catch (e: Exception) {
                Log.w("MainActivity", "Failed to set up taskbar empty space click handler: ${e.message}")
            }
        }

        // Set up click listeners
        val dateContainer = findViewById<LinearLayout>(R.id.date_container)
        dateContainer.setOnClickListener { openCalendarApp() }

        clockTime.setOnClickListener { openDefaultClockApp() }
        // On 3.1 the clock is a minimized icon, so tapping its picture should open the clock too
        findViewById<View>(R.id.win31_clock_icon)?.setOnClickListener { openDefaultClockApp() }

        // Long press to toggle clock format (24-hour <-> 12-hour)
        clockTime.setOnLongClickListener {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            val is24Hour = prefs.getBoolean(KEY_CLOCK_24_HOUR, true)
            val newFormat = !is24Hour

            // Save new format preference
            prefs.edit { putBoolean(KEY_CLOCK_24_HOUR, newFormat) }

            // Show feedback to user
            val formatName = if (newFormat) "24-hour" else "12-hour"
            playClickSound()

            true // Consume the long press event
        }

        // Set up volume icon click - on the padded wrapper where the taskbar has one, since the
        // speaker alone is too small a target for a finger
        val volumeTarget = findViewById<View>(R.id.volume_icon_wrapper) ?: findViewById<ImageView>(R.id.volume_icon)
        volumeTarget?.setOnClickListener {
            toggleSoundMute()
        }

        // Set up weather temperature click
        val weatherTemp = findViewById<TextView>(R.id.weather_temp)
        weatherTemp?.setOnClickListener {
            handleWeatherTempTap()
        }

        // Long press to toggle temperature unit
        weatherTemp?.setOnLongClickListener {
            toggleWeatherUnit()
            updateWeatherTemperature()
            true
        }

        // Set up AQI click
        val aqiText = findViewById<TextView>(R.id.aqi_text)
        aqiText?.setOnClickListener {
            handleAqiTap()
        }

        // Long press to refresh AQI data
        aqiText?.setOnLongClickListener {
            refreshAqiData()
            true
        }

        // Apply AQI visibility for the (re-inflated) taskbar so a disabled
        // indicator never lingers as "?" after a theme change.
        initializeAqiDisplay()

        // Initialize volume icon state
        updateVolumeIcon()

        // Set up gesture bar toggle functionality
        setupGestureBarToggle()
    }

    private fun playStartupSound() {

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        // Plus! 95 theme overrides the Classic startup sound
        val plus95 = themeManager.getActivePlus95()
        if (plus95 != null && plus95.startupAsset != null) {
            if (playPlus95StartupSound(plus95.slug, plus95.startupAsset)) return
        }

        if(themeManager.getSelectedTheme() is AppTheme.WindowsClassic) {
            val currentBanner = prefs.getString(KEY_START_BANNER_98, "start_banner_98") ?: "start_banner_98"
            when (currentBanner) {
                "start_banner_me", "start_banner_2000" -> {
                    playSound(R.raw.startup_2000)
                }
                "start_banner_95" -> {
                    playSound(R.raw.startup_95)
                }
                else -> {
                    playSound(R.raw.startup_98)
                }
            }
        }
        else if(themeManager.getSelectedTheme() is AppTheme.WindowsVista) {
            playSound(R.raw.startup_vista)
        }
        else if(themeManager.getSelectedTheme() is AppTheme.Windows7) {
            playSound(R.raw.startup_win7)
        }
        else if(themeManager.getSelectedTheme() is AppTheme.Windows31) {
            // WIN.INI's SystemStart in Windows for Workgroups 3.11
            playSound(R.raw.chimes_31)
        }
        else{
            playSound(R.raw.startup)
        }
    }

    /**
     * Strong reference to the currently-playing startup jingle. Required: several Plus! 98
     * themes ship 10–12s startup sounds, and without a field holding the MediaPlayer the GC
     * finalizes the local instance mid-playback and the clip cuts off partway through. (Older
     * themes' ~3s clips finished before a GC ever ran, which is why only the new ones cut off.)
     */
    private var plus95StartupPlayer: android.media.MediaPlayer? = null

    private fun playPlus95StartupSound(slug: String, startupAsset: String): Boolean {
        if (isSoundMuted()) return true
        return try {
            // Stop any startup jingle still playing from a previous apply
            plus95StartupPlayer?.release()
            plus95StartupPlayer = null
            val afd = assets.openFd(themeManager.plus95Path(slug, startupAsset))
            val mp = android.media.MediaPlayer()
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnCompletionListener {
                it.release()
                if (plus95StartupPlayer === it) plus95StartupPlayer = null
            }
            mp.prepare()
            mp.start()
            // Keep a strong reference for the whole clip so the GC can't finalize it early.
            plus95StartupPlayer = mp
            true
        } catch (e: Exception) {
            Log.e("MainActivity", "Plus! startup sound failed for $slug/$startupAsset", e)
            false
        }
    }
    
    private fun handleShutdown(isLogoff: Boolean = false) {
        // Close start menu if it's open
        if (isStartMenuVisible) {
            hideStartMenu()
        }
        
        playShutdownSound()
        // Delay the screen lock to allow sound to play
        Handler(Looper.getMainLooper()).postDelayed({
            // Windows 3.1 dropped back to DOS rather than to a "safe to turn off" screen
            if(themeManager.getSelectedTheme() is AppTheme.WindowsClassic) {
                if(isLogoff){
                    lockScreen()
                }
                else {
                    showSafeToTurnOffScreen()
                    Handler(Looper.getMainLooper()).postDelayed({
                        lockScreen()
                    }, 1500)
                }
            }
            else{
                lockScreen()
            }
        }, 1500) // 1 second delay
    }
    
    private fun playShutdownSound() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if(themeManager.getSelectedTheme() is AppTheme.WindowsClassic) {
            val currentBanner = prefs.getString(KEY_START_BANNER_98, "start_banner_98") ?: "start_banner_98"
            when (currentBanner) {
                "start_banner_me", "start_banner_2000" -> {
                    playSound(R.raw.shutdown_2000)
                }
                "start_banner_95" -> {
                    playSound(R.raw.shutdown_98)
                }
                else -> {
                    playSound(R.raw.shutdown_98)
                }
            }
        }
        else if(themeManager.getSelectedTheme() is AppTheme.WindowsVista) {
            playSound(R.raw.shutdown_vista)
        }
        else if(themeManager.getSelectedTheme() is AppTheme.Windows7) {
            playSound(R.raw.shutdown_win7)
        }
        else if(themeManager.getSelectedTheme() is AppTheme.Windows31) {
            // SystemExit, the same chimes Windows 3.1 started with
            playSound(R.raw.chimes_31)
        }
        else{
            playSound(R.raw.shutdown)
        }
    }

    private fun showSafeToTurnOffScreen() {
        val safeToTurnOffSplash = findViewById<ImageView>(R.id.safe_to_turn_off_splash)
        safeToTurnOffSplash?.visibility = View.VISIBLE
    }

    private fun lockScreen() {
        // Check Android version compatibility

        if (LockScreenAccessibilityService.isServiceEnabled()) {
            // Accessibility service is enabled, use it to lock screen
            if (LockScreenAccessibilityService.lockScreen()) {
                Log.d("MainActivity", "Screen locked using accessibility service")
                return
            } else {
                Log.w("MainActivity", "Failed to lock screen with accessibility service")
            }
        } else {
            // Accessibility service not enabled, request it
            Toast.makeText(this,"Enable the 'Windows Launcher' accessibility service to use screen lock", Toast.LENGTH_LONG).show()
            requestAccessibilityPermission()
            return
        }
        
        // Fallback to home screen
        goToHomeScreen()
    }
    
    private fun goToHomeScreen() {
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN)
            homeIntent.addCategory(Intent.CATEGORY_HOME)
            homeIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(homeIntent)
            moveTaskToBack(true)
        } catch (e: Exception) {
            Log.e("MainActivity", "Unable to go to home screen", e)
        }
    }
    
    private fun requestAccessibilityPermission() {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            
            // Show additional guidance
            Handler(Looper.getMainLooper()).postDelayed({
                showNotification("Enable Service", "Find 'Windows Launcher' in the list and turn it ON")
            }, 1500)
        } catch (e: Exception) {
            Log.e("MainActivity", "Unable to open accessibility settings", e)
            showNotification("Permissions needed", "Please go to Settings > Accessibility and enable Windows Launcher")
        }
    }
    
    private fun loadSavedWallpaper() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val (pathKey, uriKey) = getCurrentThemeWallpaperKeys()

        // A Plus! theme's bundled wallpaper is the source of truth for the Classic desktop.
        // Apply it up front so that switching the base theme to Classic (which recreates the
        // activity and lands here) shows the theme's own wallpaper immediately, instead of the
        // previously-saved Classic wallpaper until the theme is manually re-applied. A user
        // picked custom image (uriKey) still takes precedence if one has been set.
        val plus95 = themeManager.getActivePlus95()
        if (plus95 != null && prefs.getString(uriKey, null) == null) {
            val plusWall = plus95WallpaperPath(plus95.slug)
            if (plusWall != null) {
                prefs.edit { putString(pathKey, plusWall) }
                applyCustomWallpaperFromAssets(plusWall)
                return
            }
        }

        // Check for custom URI first (from image picker)
        val customWallpaperUri = prefs.getString(uriKey, null)
        if (customWallpaperUri != null) {
            try {
                val uri = customWallpaperUri.toUri()
                applyCustomWallpaperFromUri(uri)
                return
            } catch (e: Exception) {
                Log.e("MainActivity", "Failed to load custom wallpaper URI: $customWallpaperUri", e)
                // Remove invalid URI and fall back to default
                prefs.edit { remove(uriKey) }
            }
        }

        // Check for asset path
        val customWallpaperPath = prefs.getString(pathKey, null)
        if (customWallpaperPath != null) {
            applyCustomWallpaperFromAssets(customWallpaperPath)
        } else {
            // Set and apply default wallpaper for theme
            val defaultWallpaper = getDefaultWallpaperForTheme()
            prefs.edit { putString(pathKey, defaultWallpaper) }
            applyCustomWallpaperFromAssets(defaultWallpaper)
        }
    }

    private fun decodeSampledBitmapFromUri(uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= reqWidth &&
               bounds.outHeight / (sampleSize * 2) >= reqHeight) {
            sampleSize *= 2
        }

        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    private fun applyCustomWallpaperFromUri(uri: Uri) {
        try {
            val metrics = resources.displayMetrics
            val targetW = metrics.widthPixels
            val targetH = metrics.heightPixels
            val decoded = decodeSampledBitmapFromUri(uri, targetW, targetH)
            if (decoded != null) {
                // Cap final bitmap to fit within screen bounds (preserve aspect ratio).
                // Sampling alone can leave the bitmap up to 2x the target; this keeps
                // memory well under Canvas's hardware-bitmap limit.
                val scale = minOf(
                    targetW.toFloat() / decoded.width,
                    targetH.toFloat() / decoded.height,
                    1f
                )
                val bitmap = if (scale < 1f) {
                    val scaled = Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).toInt().coerceAtLeast(1),
                        (decoded.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                    if (scaled !== decoded) decoded.recycle()
                    scaled
                } else decoded
                applyWallpaperDrawable(bitmap.toDrawable(resources))
                Log.d("MainActivity", "Applied custom wallpaper from URI: $uri")
            } else {
                throw Exception("Failed to decode bitmap from URI")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to apply custom wallpaper from URI: $uri", e)
            // Remove invalid URI
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            val (_, uriKey) = getCurrentThemeWallpaperKeys()
            prefs.edit { remove(uriKey) }
            // Fall back to default wallpaper
            val defaultWallpaper = getDefaultWallpaperForTheme()
            applyCustomWallpaperFromAssets(defaultWallpaper)
        }
    }
    
    private fun enableEdgeToEdge() {
        try {
            // Extend behind system bars but keep them visible
            WindowCompat.setDecorFitsSystemWindows(window, false)
            // Don't hide the system bars, just allow content to draw behind them.
            // Keep the navigation bar transparent (and disable the system's translucent
            // scrim) so the black backdrop we draw behind it shows cleanly. This matters for
            // button/3-button navigation, where setupNavigationBarInsets() pads the content up
            // to the bar and the space behind the buttons is filled by root_container's black.
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error enabling edge-to-edge", e)
        }
    }

    /**
     * Inset the entire launcher so it stops at the system navigation bar instead of drawing
     * behind it. This matters for button/3-button (and 2-button) navigation, whose bar is
     * either a tall strip at the bottom (portrait) or a strip down one side (landscape).
     *
     * The base layout already reserves a 30dp strip at the bottom (the gesture bar) for the
     * navigation area, so we only pad the root by the *extra* nav bar height beyond that: with
     * gesture navigation the bottom inset is <= 30dp, so nothing changes; with a taller button
     * nav bar the content is lifted to clear it. Left/right insets (a side nav bar in landscape)
     * are applied in full. The space freed up behind the bar is filled by root_container's black
     * background, matching the app's black gesture-bar look.
     */
    private fun setupNavigationBarInsets() {
        val root = findViewById<View>(R.id.root_container)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val navBars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars())

            // 30dp already reserved at the bottom by the gesture bar / taskbar margins.
            val reservedBottomPx = (30 * resources.displayMetrics.density).toInt()
            val padLeft = navBars.left
            val padRight = navBars.right
            val padBottom = maxOf(0, navBars.bottom - reservedBottomPx)

            if (view.paddingLeft != padLeft || view.paddingRight != padRight ||
                view.paddingBottom != padBottom || view.paddingTop != 0) {
                view.setPadding(padLeft, 0, padRight, padBottom)

                // The usable desktop area changed (narrower in landscape, shorter in portrait),
                // so re-place the icons for the new bounds — same reflow used on rotation.
                if (::desktopContainer.isInitialized) {
                    desktopContainer.post {
                        positionIconsFromGridIndices()
                        reflowIconsWithoutPosition()
                        refreshDesktopIcons()
                    }
                }
            }

            insets
        }
        androidx.core.view.ViewCompat.requestApplyInsets(root)
    }

    fun playClickSound() {
        val plus95 = themeManager.getActivePlus95()
        if (plus95 != null && plus95.soundAsset != null) {
            playPlus95ClickSound(plus95.slug, plus95.soundAsset)
            return
        }
        playSound(R.raw.click)
    }

    // MediaPlayer pool for Plus! click sound (kept short, reused across taps)
    private var plus95ClickPlayer: android.media.MediaPlayer? = null
    private var plus95ClickPlayerKey: String? = null

    private fun playPlus95ClickSound(slug: String, soundAsset: String) {
        if (isSoundMuted()) return
        val key = "$slug/$soundAsset"
        try {
            if (plus95ClickPlayerKey != key) {
                plus95ClickPlayer?.release()
                val afd = assets.openFd(themeManager.plus95Path(slug, soundAsset))
                plus95ClickPlayer = android.media.MediaPlayer().apply {
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    prepare()
                }
                afd.close()
                plus95ClickPlayerKey = key
            }
            plus95ClickPlayer?.let {
                if (it.isPlaying) {
                    it.seekTo(0)
                } else {
                    it.start()
                }
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Plus! click sound failed for $key, falling back", e)
            playSound(R.raw.click)
        }
    }

    fun playEmailSound() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val playEmailSound = prefs.getBoolean(KEY_PLAY_EMAIL_SOUND, true)
        if (playEmailSound) {
            playSound(R.raw.youve_got_mail)
        }
    }

    private fun playDingSound() {
        // Bypass mute check since this is specifically for unmute confirmation
        val ding = when (themeManager.getSelectedTheme()) {
            AppTheme.WindowsVista -> R.raw.ding_vista
            AppTheme.Windows7 -> R.raw.ding_win7
            AppTheme.WindowsXP, AppTheme.WindowsClassic -> R.raw.ding
            AppTheme.Windows31 -> R.raw.ding_31
        }
        playSound(ding, bypassMute = true)

    }

    private fun addDesktopIcon(appInfo: AppInfo, x: Float = 100f, y: Float = 100f, iconTypeOverride: IconType? = null, targetUrl: String? = null) {

        // Use custom icon if available, otherwise use app icon
        val iconToUse = getAppIcon(appInfo.packageName) ?: appInfo.icon

        // Convert x/y to grid index for current orientation
        val currentOrientation = getCurrentOrientation()
        val gridIndex = if (desktopContainer.width > 0) {
            convertXYToGridIndex(x, y, currentOrientation)
        } else {
            null // Will be assigned during migration/reflow
        }

        // Determine icon type based on package name
        val iconType = iconTypeOverride ?: when (appInfo.packageName) {
            "recycle.bin" -> IconType.RECYCLE_BIN
            "my.computer" -> IconType.MY_COMPUTER
            "my.briefcase" -> IconType.BRIEFCASE
            else -> IconType.APP
        }

        val desktopIcon = DesktopIcon(
            name = appInfo.name,
            packageName = appInfo.packageName,
            icon = iconToUse,
            x = x,
            y = y,
            type = iconType,
            portraitGridIndex = if (currentOrientation == ScreenOrientation.PORTRAIT) gridIndex else null,
            landscapeGridIndex = if (currentOrientation == ScreenOrientation.LANDSCAPE) gridIndex else null,
            targetUrl = targetUrl,
            portraitPage = currentDesktopPage,
            landscapePage = currentDesktopPage
        )

        desktopIcons.add(desktopIcon)
        Log.d("MainActivity", "Added desktop icon ${appInfo.name} with grid index $gridIndex for $currentOrientation")
        
        // Create appropriate icon view (RecycleBinView for recycle bin, MyComputerView for my computer, DesktopIconView for others)
        val iconView = when (appInfo.packageName) {
            "recycle.bin" -> {
                val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                val selectedTheme = prefs.getString("selected_theme", "Windows XP") ?: "Windows XP"
                Log.d("MainActivity", "OPA: selectedTheme = $selectedTheme")

                RecycleBinView(this).apply {
                    setDesktopIcon(desktopIcon)
                    // Apply current theme for recycle bin
                    Log.d("MainActivity", "OPA: selectedTheme = $selectedTheme")
                    val isClassic = themeManager.isClassicTheme()
                    setThemeFont(isClassic)
                    setThemeIcon(isClassic)
                }
            }
            "my.computer" -> {
                rocks.gorjan.gokixp.apps.explorer.MyComputerView(this).apply {
                    setDesktopIcon(desktopIcon)
                    val isClassic = themeManager.isClassicTheme()
                    setThemeFont(isClassic)
                    setThemeIcon(isClassic)
                }
            }
            "my.briefcase" -> {
                rocks.gorjan.gokixp.apps.briefcase.BriefcaseView(this).apply {
                    setDesktopIcon(desktopIcon)
                    val isClassic = themeManager.isClassicTheme()
                    setThemeFont(isClassic)
                    setThemeIcon(isClassic)
                }
            }
            else -> {
                DesktopIconView(this).apply {
                    setDesktopIcon(desktopIcon)
                    setThemeFont(themeManager.isClassicTheme())
                }
            }
        }
        
        val layoutParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )
        
        desktopContainer.addView(iconView, layoutParams)
        desktopIconViews.add(iconView)
        
        // Set position after adding to container
        iconView.post {
            iconView.x = x
            iconView.y = y
        }
        
        saveDesktopIcons()
    }

    // ===== URL shortcuts (shared via the Android share sheet) =====

    /**
     * Handles an incoming ACTION_SEND intent carrying shared text/URL.
     * Called from onCreate (cold start) and onNewIntent (warm start).
     */
    private fun handleSharedUrlIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        if (intent.type != "text/plain") return

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val url = extractUrl(sharedText)
        if (url == null) {
            Log.w("MainActivity", "Shared text contained no usable URL: $sharedText")
            return
        }

        // Clear the extra so the same URL isn't handled again on rotation / re-entry
        intent.removeExtra(Intent.EXTRA_TEXT)

        // Delay so the UI (window manager + desktop container) is ready, mirroring
        // handlePendingPackageAction() which does the same for cold-start actions.
        Handler(Looper.getMainLooper()).postDelayed({
            promptCreateUrlShortcut(url)
        }, 500)
    }

    /**
     * Pulls the first web URL out of shared text (browsers sometimes prepend a title)
     * and ensures it has a scheme. Returns null if there's nothing usable.
     */
    private fun extractUrl(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null

        val matcher = android.util.Patterns.WEB_URL.matcher(trimmed)
        val candidate = if (matcher.find()) {
            trimmed.substring(matcher.start(), matcher.end())
        } else {
            trimmed
        }

        return if (candidate.startsWith("http://", ignoreCase = true) ||
            candidate.startsWith("https://", ignoreCase = true)) {
            candidate
        } else {
            "https://$candidate"
        }
    }

    /** Suggests a friendly default name (the host) for a URL shortcut. */
    private fun suggestShortcutName(url: String): String {
        return try {
            val host = android.net.Uri.parse(url).host
            if (host.isNullOrEmpty()) url else host.removePrefix("www.")
        } catch (e: Exception) {
            url
        }
    }

    /** Prompts the user for a name (reusing the rename dialog), then creates the shortcut. */
    private fun promptCreateUrlShortcut(url: String) {
        showRenameDialog(
            title = "Add to Desktop",
            initialText = suggestShortcutName(url),
            hint = "Shortcut name"
        ) { name ->
            createUrlShortcutOnDesktop(name, url)
        }
    }

    /** Creates a URL shortcut desktop icon and places it in the first free grid slot. */
    private fun createUrlShortcutOnDesktop(name: String, url: String) {
        val urlIcon = AppCompatResources.getDrawable(this, R.drawable.url_shortcut)!!
        // Unique, stable packageName (like folders) so rename/custom-icon mappings key off it
        val packageName = "url_${System.currentTimeMillis()}"
        val appInfo = AppInfo(name = name, packageName = packageName, icon = urlIcon)

        val firstAvailablePosition = findFirstAvailableGridSlot()
        if (firstAvailablePosition != null) {
            val (newX, newY) = getGridCoordinates(firstAvailablePosition.first, firstAvailablePosition.second)
            addDesktopIcon(appInfo, newX, newY, IconType.URL_SHORTCUT, url)
        } else {
            addDesktopIcon(appInfo, 100f, 100f, IconType.URL_SHORTCUT, url)
        }

        showNotification("Shortcut Added", "\"$name\" was added to your desktop")
    }

    /**
     * Opens a URL shortcut's target. Honors the "open in Internet Explorer" setting:
     * when enabled, opens in the built-in IE window; otherwise (the default) opens in
     * the system default browser.
     */
    fun openUrlShortcut(url: String?) {
        val target = url?.trim()
        if (target.isNullOrEmpty()) {
            Log.w("MainActivity", "URL shortcut has no target URL")
            return
        }

        if (isOpenUrlsInIeEnabled()) {
            showInternetExplorerDialog(target)
            return
        }

        // Default: open in the system default browser
        try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.e("MainActivity", "Error opening URL in default browser: $target", e)
            // Fall back to the built-in browser if no external handler is available
            showInternetExplorerDialog(target)
        }
    }


    fun saveDesktopIconPosition(desktopIcon: DesktopIcon?) {
        desktopIcon?.let {

            // Verify this icon is in the desktopIcons list
            val foundIcon = desktopIcons.find { icon -> icon.id == it.id }
            if (foundIcon == null) {
                Log.e("MainActivity", "ERROR: Icon ${it.name} with ID ${it.id} NOT FOUND in desktopIcons list!")
            } else if (foundIcon !== it) {
                Log.e("MainActivity", "ERROR: Icon ${it.name} is a DIFFERENT OBJECT than the one in desktopIcons list!")
                Log.e("MainActivity", "  View icon position: x=${it.x}, y=${it.y}")
                Log.e("MainActivity", "  List icon position: x=${foundIcon.x}, y=${foundIcon.y}")
            }

            saveDesktopIcons()
        }
    }
    
    private fun saveDesktopIcons() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val gson = Gson()

        // Convert to serializable data
        val serializedIcons = desktopIcons.map { icon ->
            mapOf(
                "name" to icon.name,
                "packageName" to icon.packageName,
                "x" to icon.x,  // Keep for backwards compatibility
                "y" to icon.y,  // Keep for backwards compatibility
                "id" to icon.id,
                "type" to icon.type.name,
                "parentFolderId" to icon.parentFolderId,
                "portraitGridIndex" to icon.portraitGridIndex,
                "landscapeGridIndex" to icon.landscapeGridIndex,
                "targetUrl" to icon.targetUrl,
                "portraitPage" to icon.portraitPage,
                "landscapePage" to icon.landscapePage
            )
        }

        val json = gson.toJson(serializedIcons)
        prefs.edit { putString(KEY_DESKTOP_ICONS, json) }
        // A desktop this change left empty goes
        scheduleDesktopPageCompaction()
        Log.d("MainActivity", "Saved ${desktopIcons.size} desktop icons with grid indices")
    }
    
    private fun loadDesktopIcons() {

        // Clear all existing desktop icons and views
        desktopIconViews.forEach { view ->
            desktopContainer.removeView(view)
        }
        desktopIconViews.clear()
        desktopIcons.clear()

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val json = prefs.getString(KEY_DESKTOP_ICONS, null) ?: return

        // Icons taken out of a folder below or new to this UI size, which need a free slot
        // rather than their old one
        val unfiledIds = mutableSetOf<String>()

        try {
            val gson = Gson()
            val type = object : TypeToken<List<Map<String, Any>>>() {}.type
            val serializedIcons: List<Map<String, Any>> = gson.fromJson(json, type)


            val packageManager = packageManager

            serializedIcons.forEach { iconData ->
                val packageName = iconData["packageName"] as String
                val name = iconData["name"] as String
                val x = (iconData["x"] as Double).toFloat()
                val y = (iconData["y"] as Double).toFloat()
                val id = iconData["id"] as String
                val savedParentFolderId = iconData["parentFolderId"] as? String
                if (iconData[DesktopArrangement.NEEDS_CELL] == true) unfiledIds.add(id)
                val typeStr = iconData["type"] as? String
                val targetUrl = iconData["targetUrl"] as? String

                // Read grid indices (may be null for old data)
                var portraitGridIndex = (iconData["portraitGridIndex"] as? Double)?.toInt()
                var landscapeGridIndex = (iconData["landscapeGridIndex"] as? Double)?.toInt()
                // Saved before there were several desktops: the first one
                val portraitPage = ((iconData["portraitPage"] as? Double)?.toInt() ?: 0).coerceAtLeast(0)
                val landscapePage = ((iconData["landscapePage"] as? Double)?.toInt() ?: 0).coerceAtLeast(0)


                val iconType = if (typeStr != null) {
                    try {
                        IconType.valueOf(typeStr)
                    } catch (e: Exception) {
                        when (packageName) {
                            "recycle.bin" -> IconType.RECYCLE_BIN
                            "my.computer" -> IconType.MY_COMPUTER
                            "my.briefcase" -> IconType.BRIEFCASE
                            else -> IconType.APP
                        }
                    }
                } else {
                    when (packageName) {
                        "recycle.bin" -> IconType.RECYCLE_BIN
                        "my.computer" -> IconType.MY_COMPUTER
                        "my.briefcase" -> IconType.BRIEFCASE
                        else -> IconType.APP
                    }
                }

                // Recycle Bin, My Computer and My Briefcase belong on the desktop: inside a
                // folder their own click and menu do nothing and Settings can neither hide
                // nor show them. One filed away by an older build comes back to the desktop
                // in the first free slot, since its old one may have been taken since.
                var parentFolderId = savedParentFolderId
                if (parentFolderId != null && !canGoInFolder(iconType)) {
                    Log.d("MainActivity", "Taking $name out of folder $parentFolderId")
                    parentFolderId = null
                    portraitGridIndex = null
                    landscapeGridIndex = null
                    unfiledIds.add(id)
                }

                try {
                    // A picture is not what makes a row real. An icon dropped here is gone
                    // for good - the next save writes the list without it - and when the one
                    // that could not be drawn is a folder, everything filed inside it is
                    // stranded behind a parent that no longer exists. So a missing image
                    // falls back to another image, and what is genuinely no longer installed
                    // is decided by tidyDesktopIcons, which says so in the log.
                    val icon = try {
                        when (iconType) {
                            IconType.RECYCLE_BIN -> {
                                // Special case for recycle bin - use recycle drawable
                                AppCompatResources.getDrawable(this, R.drawable.recycle)!!
                            }
                            IconType.MY_COMPUTER -> {
                                // Special case for My Computer - use theme-appropriate icon
                                AppCompatResources.getDrawable(this, themeManager.getMyComputerIcon())!!
                            }
                            IconType.BRIEFCASE -> {
                                getAppIcon(packageName)
                                    ?: AppCompatResources.getDrawable(this, themeManager.getBriefcaseIcon())!!
                            }
                            IconType.FOLDER -> {
                                // Use custom icon if available, otherwise use theme-appropriate folder icon
                                getAppIcon(packageName) ?: AppCompatResources.getDrawable(
                                    this, themeManager.getFolderIconRes(themeManager.getSelectedTheme())
                                )!!
                            }
                            IconType.URL_SHORTCUT -> {
                                // URL shortcut: use custom icon if set, otherwise the URL icon
                                getAppIcon(packageName) ?: AppCompatResources.getDrawable(this, R.drawable.url_shortcut)!!
                            }
                            IconType.APP -> {
                                // Check if this is a system app first
                                if (isSystemApp(packageName)) {
                                    // Use custom icon if available, otherwise load from system app list
                                    getAppIcon(packageName) ?: run {
                                        getSystemAppsList().find { it.packageName == packageName }?.icon
                                            ?: AppCompatResources.getDrawable(this, themeManager.getIEIcon())!! // Fallback to IE icon
                                    }
                                } else {
                                    // Custom icon, the app's own, or - for an app restored
                                    // from a backup and not installed yet - its saved picture
                                    getAppIcon(packageName)
                                        ?: packageManager.getApplicationInfo(packageName, 0).loadIcon(packageManager)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("MainActivity", "No artwork for $packageName; using a stand-in", e)
                        fallbackIconFor(iconType)
                    }

                    val desktopIcon = DesktopIcon(name, packageName, icon, x, y, id, iconType, parentFolderId, portraitGridIndex, landscapeGridIndex, targetUrl, portraitPage, landscapePage)
                    desktopIcons.add(desktopIcon)

                    // Skip icons that are inside folders - they shouldn't be shown on desktop
                    if (parentFolderId != null) {
                        return@forEach
                    }

                    // Create appropriate icon view
                    val iconView = when (iconType) {
                        IconType.RECYCLE_BIN -> {
                            RecycleBinView(this).apply {
                                setDesktopIcon(desktopIcon)
                                // Apply current theme for recycle bin
                                val selectedTheme = prefs.getString("selected_theme", "Windows XP") ?: "Windows XP"
                                Log.d("MainActivity", "LoadDesktopIcons: selectedTheme = $selectedTheme")
                                setThemeFont(themeManager.isClassicTheme())
                                setThemeIcon(themeManager.isClassicTheme())
                            }
                        }
                        IconType.MY_COMPUTER -> {
                            rocks.gorjan.gokixp.apps.explorer.MyComputerView(this).apply {
                                setDesktopIcon(desktopIcon)
                                setThemeFont(themeManager.isClassicTheme())
                                setThemeIcon(themeManager.isClassicTheme())
                            }
                        }
                        IconType.BRIEFCASE -> {
                            rocks.gorjan.gokixp.apps.briefcase.BriefcaseView(this).apply {
                                setDesktopIcon(desktopIcon)
                                setThemeFont(themeManager.isClassicTheme())
                                if (!customIconMappings.containsKey(packageName)) {
                                    setThemeIcon(themeManager.isClassicTheme())
                                }
                            }
                        }
                        IconType.FOLDER -> {
                            FolderView(this).apply {
                                setDesktopIcon(desktopIcon)
                                // Apply current theme for folder
                                Log.d("MainActivity", "LoadDesktopIcons: loading folder = $name")
                                setThemeFont(themeManager.isClassicTheme())
                                // Only set theme icon if there's no custom icon mapping
                                if (!customIconMappings.containsKey(packageName)) {
                                    setThemeIcon(themeManager.getSelectedTheme())
                                }
                            }
                        }
                        IconType.URL_SHORTCUT -> {
                            DesktopIconView(this).apply { setDesktopIcon(desktopIcon) }
                        }
                        IconType.APP -> {
                            DesktopIconView(this).apply { setDesktopIcon(desktopIcon) }
                        }
                    }

                    val layoutParams = RelativeLayout.LayoutParams(
                        RelativeLayout.LayoutParams.WRAP_CONTENT,
                        RelativeLayout.LayoutParams.WRAP_CONTENT
                    )

                    desktopContainer.addView(iconView, layoutParams)
                    desktopIconViews.add(iconView)
                    // Apply current theme font
                    val selectedTheme = prefs.getString("selected_theme", "Windows XP") ?: "Windows XP"
                    iconView.setThemeFont(AppTheme.fromString(selectedTheme).isClassic)

                    // Set position after adding to container
                    // NOTE: Position will be set by positionIconsFromGridIndices() after all icons are loaded
                    iconView.post {
                        iconView.x = x
                        iconView.y = y
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error loading desktop icon: $packageName", e)
                }
            }

            Log.d("MainActivity", "=== LOAD COMPLETE ===")
            Log.d("MainActivity", "Total icons in desktopIcons list: ${desktopIcons.size}")
            Log.d("MainActivity", "Icons in folders: ${desktopIcons.count { it.parentFolderId != null }}")
            Log.d("MainActivity", "Icons on desktop: ${desktopIcons.count { it.parentFolderId == null }}")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error loading desktop icons", e)
        }

        // Ensure recycle bin exists as desktop icon (after loading existing icons)
        ensureRecycleBinExists()

        // Ensure My Computer exists as desktop icon
        ensureMyComputerExists()

        // And My Briefcase, which is a folder rather than a program and so has no other way
        // onto the desktop.
        ensureBriefcaseExists()

        // Whatever is wrong with what was saved is wrong the moment it is read, and every
        // screen is built from this list afterwards - so the one place it is loaded is the
        // place to put it right: nothing filed in a folder that is not there, and nothing
        // left over from an app that is no longer installed.
        tidyDesktopIcons()

        // Post to ensure container has dimensions
        desktopContainer.post {
            // Migrate old x/y positions to grid indices if needed
            migrateIconsToGridSystem(skipIds = unfiledIds)

            // Position icons based on grid indices for current orientation
            positionIconsFromGridIndices()

            // Reflow any icons without position in current orientation
            reflowIconsWithoutPosition()

            // Enough desktops for everything on them, each drawn on its own
            reconcileDesktopPages()

            // Save after migration and reflow
            saveDesktopIcons()
        }
    }

    /**
     * A picture to stand in for one that could not be found.
     *
     * Every kind gets something of its own except an app, which gets the platform's own
     * "some app" icon - the launcher has no generic app art of its own, and a folder icon
     * on a program would say the wrong thing about it.
     */
    private fun fallbackIconFor(type: IconType): Drawable {
        val resource = when (type) {
            IconType.RECYCLE_BIN -> R.drawable.recycle
            IconType.MY_COMPUTER -> themeManager.getMyComputerIcon()
            IconType.BRIEFCASE -> themeManager.getBriefcaseIcon()
            IconType.FOLDER -> themeManager.getFolderIconRes(themeManager.getSelectedTheme())
            IconType.URL_SHORTCUT -> R.drawable.url_shortcut
            IconType.APP -> android.R.drawable.sym_def_app_icon
        }
        return AppCompatResources.getDrawable(this, resource)
            ?: android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
    }

    private fun ensureRecycleBinExists() {
        // Check if recycle bin already exists in desktop icons
        val recycleBinExists = desktopIcons.any { it.packageName == "recycle.bin" }
        
        if (!recycleBinExists) {
            // Create recycle bin as a regular desktop icon with theme-appropriate icon
            val iconResource = themeManager.getRecycleBinIconRes(themeManager.getSelectedTheme(), isEmpty = true)
            val recycleDrawable = AppCompatResources.getDrawable(this, iconResource)!!
            val recycleBinAppInfo = AppInfo(
                name = "Recycle Bin",
                packageName = "recycle.bin",
                icon = recycleDrawable
            )
            
            // Set default position (bottom-right)
            val defaultX = resources.displayMetrics.widthPixels - 150f
            val defaultY = resources.displayMetrics.heightPixels - 350f
            
            addDesktopIcon(recycleBinAppInfo, defaultX, defaultY)
            saveDesktopIcons() // Save immediately
        }
        
        // Update recycleBin reference to point to the RecycleBinView (after all icons are loaded)
        Handler(Looper.getMainLooper()).post { updateRecycleBinReference() }
        
        Log.d("MainActivity", "Recycle bin ensured in desktop icons")
    }
    
    private fun updateRecycleBinReference() {
        // Find the RecycleBinView in desktopIconViews
        recycleBin = desktopIconViews.find {
            it is RecycleBinView
        } as? RecycleBinView ?: throw IllegalStateException("RecycleBinView not found in desktop icons")
        // Restore visibility state - if hidden, remove from desktop
        if (!isRecycleBinVisible()) {
            hideRecycleBin()
        }
    }

    private fun ensureMyComputerExists() {
        // Check if My Computer already exists in desktop icons
        val myComputerExists = desktopIcons.any { it.packageName == "my.computer" }

        if (!myComputerExists) {
            // Create My Computer as a desktop icon with theme-appropriate icon
            val myComputerDrawable = AppCompatResources.getDrawable(this, themeManager.getMyComputerIcon())!!
            val myComputerAppInfo = AppInfo(
                name = "My Computer",
                packageName = "my.computer",
                icon = myComputerDrawable
            )

            // Set default position (top-left, below Recycle Bin)
            val defaultX = 50f
            val defaultY = 200f

            addDesktopIcon(myComputerAppInfo, defaultX, defaultY)
            saveDesktopIcons() // Save immediately
        }

        // Update myComputer reference to point to the MyComputerView (after all icons are loaded)
        Handler(Looper.getMainLooper()).post { updateMyComputerReference() }

        Log.d("MainActivity", "My Computer ensured in desktop icons")
    }

    private fun updateMyComputerReference() {
        // Find the MyComputerView in desktopIconViews
        myComputer = desktopIconViews.find {
            it is rocks.gorjan.gokixp.apps.explorer.MyComputerView
        } as? rocks.gorjan.gokixp.apps.explorer.MyComputerView
        // Restore visibility state - if hidden, remove from desktop
        if (!isMyComputerVisible()) {
            hideMyComputer()
        }
    }

    fun openMyComputer(myComputerView: rocks.gorjan.gokixp.apps.explorer.MyComputerView) {
        val desktopIcon = myComputerView.getDesktopIcon() ?: return
        openMyComputerWindow(desktopIcon.id)
    }

    /**
     * Opens the My Computer window. Keyed by the desktop icon it belongs to; the Windows 7
     * start menu's Computer link opens it whether or not that icon is on the desktop.
     */
    private fun openMyComputerWindow(iconId: String) {
        // Check and request storage permissions
        if (!hasStoragePermission()) {
            requestStoragePermission()
            return
        }

        // Check if window is already open
        val windowId = "mycomputer:$iconId"
        if (floatingWindowManager.findAndFocusWindow(windowId)) {
            // Window already open, reset clipboard
            val existingWindow = floatingWindowManager.findWindowByIdentifier(windowId)
            (existingWindow?.myComputerApp as? rocks.gorjan.gokixp.apps.explorer.MyComputerApp)?.resetClipboard()
            return
        }

        // Create Windows dialog
        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = windowId
        windowsDialog.setTitle(if (themeManager.isWin7Theme()) "Computer" else "My Computer")
        windowsDialog.setTaskbarIcon(themeManager.getMyComputerIcon())

        // Inflate layout based on current theme (reuse Windows Explorer layouts)
        val explorerLayoutRes = themeManager.getWindowsExplorerLayoutRes(themeManager.getSelectedTheme())
        val contentView = layoutInflater.inflate(explorerLayoutRes, null)

        // Create MyComputerApp instance
        val myComputerApp = rocks.gorjan.gokixp.apps.explorer.MyComputerApp(
            context = this,
            theme = themeManager.getSelectedTheme(),
            themeManager = themeManager,
            onSoundPlay = { soundType ->
                when (soundType) {
                    "click" -> playClickSound()
                    else -> playClickSound()
                }
            },
            onUpdateWindowTitle = { title ->
                windowsDialog.setTitle(title)
            },
            onSetCursorBusy = {
                setCursorBusy()
            },
            onSetCursorNormal = {
                setCursorNormal()
            },
            onShowDialog = { dialogType, message ->
                showDialogBox(dialogType, message)
            },
            onShowContextMenu = { items, x, y ->
                if (::contextMenu.isInitialized) {
                    contextMenu.showMenu(items, x, y)
                }
            },
            onShowRenameDialog = { file, onRename ->
                showFileRenameDialog(file, onRename)
            },
            onShowConfirmDialog = { title, message, onConfirm ->
                showConfirmDialog(title, message, onConfirm)
            },
            onLaunchSystemApp = { packageName ->
                launchSystemApp(packageName)
            },
            getSystemAppIcon = { packageName ->
                getSystemAppIconDrawable(packageName)
            },
            getSystemAppsList = {
                getSystemAppsList().map { Pair(it.exeName, it.packageName) }
            },
            getFolderIcon = { dir, loadIfMissing ->
                getExplorerFolderIcon(dir, loadIfMissing)
            },
            onChangeFolderIcon = { dir, onChanged ->
                showExplorerFolderIconDialog(dir, onChanged)
            },
            onFolderMoved = { from, to ->
                moveExplorerFolderIcons(from, to)
            },
            onFolderDeleted = { dir ->
                dropExplorerFolderIcons(dir)
            }
        )

        // Setup the app
        myComputerApp.setupApp(contentView)

        // Setup context menu callback to clear selection when menu is hidden
        if (::contextMenu.isInitialized) {
            myComputerApp.setupContextMenuCallback(contextMenu)
        }

        // Store reference to MyComputerApp instance
        windowsDialog.myComputerApp = myComputerApp

        // Set content and show window
        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSizePercentage(90f, 30f)
        windowsDialog.setMaximizable(true)
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)
    }

    // ===== My Briefcase =====

    private fun ensureBriefcaseExists() {
        val exists = desktopIcons.any { it.packageName == "my.briefcase" }

        if (!exists) {
            val drawable = AppCompatResources.getDrawable(this, themeManager.getBriefcaseIcon())!!
            val appInfo = AppInfo(
                name = "My Briefcase",
                packageName = "my.briefcase",
                icon = drawable
            )

            // Under My Computer, where the desktop puts it
            addDesktopIcon(appInfo, 50f, 350f)
            saveDesktopIcons()
        }

        Handler(Looper.getMainLooper()).post { updateBriefcaseReference() }
    }

    private fun updateBriefcaseReference() {
        briefcaseIcon = desktopIconViews.find {
            it is rocks.gorjan.gokixp.apps.briefcase.BriefcaseView
        } as? rocks.gorjan.gokixp.apps.briefcase.BriefcaseView

        if (!isBriefcaseVisible()) {
            hideBriefcaseIcon()
        }
    }

    fun openBriefcase(briefcaseView: rocks.gorjan.gokixp.apps.briefcase.BriefcaseView) {
        val desktopIcon = briefcaseView.getDesktopIcon() ?: return
        openBriefcaseWindow(desktopIcon.id)
    }

    /**
     * Opens the My Briefcase window.
     *
     * Unlike My Computer this asks for no storage permission: when it cannot have a folder on
     * the phone's own storage the Briefcase keeps its copies in the app's own, and works just
     * the same.
     */
    private fun openBriefcaseWindow(iconId: String) {
        val windowId = "briefcase:$iconId"
        if (floatingWindowManager.findAndFocusWindow(windowId)) return

        val windowsDialog = createThemedWindowsDialog()
        windowsDialog.windowIdentifier = windowId
        windowsDialog.setTitle(rocks.gorjan.gokixp.apps.briefcase.BriefcaseApp.TITLE)
        windowsDialog.setTaskbarIcon(themeManager.getBriefcaseIcon())

        val explorerLayoutRes = themeManager.getWindowsExplorerLayoutRes(themeManager.getSelectedTheme())
        val contentView = layoutInflater.inflate(explorerLayoutRes, null)

        val briefcaseApp = rocks.gorjan.gokixp.apps.briefcase.BriefcaseApp(
            context = this,
            theme = themeManager.getSelectedTheme(),
            themeManager = themeManager,
            onSoundPlay = { playClickSound() },
            onUpdateWindowTitle = { title -> windowsDialog.setTitle(title) },
            onSetCursorBusy = { setCursorBusy() },
            onSetCursorNormal = { setCursorNormal() },
            onShowDialog = { dialogType, message -> showDialogBox(dialogType, message) },
            onShowContextMenu = { items, x, y ->
                if (::contextMenu.isInitialized) {
                    contextMenu.showMenu(items, x, y)
                }
            },
            onShowRenameDialog = { file, onRename -> showFileRenameDialog(file, onRename) },
            onShowConfirmDialog = { title, message, onConfirm -> showConfirmDialog(title, message, onConfirm) },
            onConnect = { rocks.gorjan.gokixp.apps.briefcase.BriefcaseDialogs.showConnect(this) },
            onAddFile = { pickFileForBriefcase() },
            isWindowVisible = { !windowsDialog.isMinimized() }
        )

        briefcaseApp.setupApp(contentView)
        if (::contextMenu.isInitialized) {
            briefcaseApp.setupContextMenuCallback(contextMenu)
        }

        windowsDialog.briefcaseApp = briefcaseApp
        // Closing the folder is what stops the polling: section 2.3 says not to ask anything
        // of a computer nobody is looking at.
        windowsDialog.setOnCloseListener { briefcaseApp.onWindowClosed() }

        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSizePercentage(90f, 30f)
        windowsDialog.setMaximizable(true)
        windowsDialog.setContextMenuView(contextMenu)
        floatingWindowManager.showWindow(windowsDialog)

        // The Briefcase explains itself once, the way the desktop's own does, and then never
        // again - whether or not a computer was connected in the end.
        if (!briefcase.store.hasSeenWelcome) {
            briefcase.store.hasSeenWelcome = true
            Handler(Looper.getMainLooper()).postDelayed({
                rocks.gorjan.gokixp.apps.briefcase.BriefcaseDialogs.showWelcome(this) {
                    rocks.gorjan.gokixp.apps.briefcase.BriefcaseDialogs.showConnect(this)
                }
            }, 400)
        }
    }

    private fun pickFileForBriefcase() {
        try {
            briefcaseFilePickerLauncher.launch(arrayOf("*/*"))
        } catch (e: Exception) {
            Log.e("MainActivity", "No file picker to open", e)
            showDialogBox(
                rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                "This phone has nothing to pick files with."
            )
        }
    }

    /** Copies whatever is behind [uri] into the Briefcase and starts it on its way up. */
    private fun putUriInBriefcase(uri: Uri) {
        val name = displayNameOf(uri)
        briefcase.addStream({ contentResolver.openInputStream(uri) }, name) { result ->
            result.onSuccess { saved ->
                val site = briefcase.store.site
                showNotification(
                    "My Briefcase",
                    if (site.isEmpty()) "'$saved' is in your Briefcase." else "'$saved' is on its way to $site."
                )
            }
            result.onFailure { error ->
                showNotification("My Briefcase", error.message ?: "That file could not be put in the Briefcase.")
            }
        }
    }

    /** The name a shared file goes by, as its own app reports it. */
    private fun displayNameOf(uri: Uri): String {
        try {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
        } catch (e: Exception) {
            Log.w("MainActivity", "Could not read the name of $uri", e)
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "Shared file"
    }

    /**
     * A file shared into the launcher from anywhere else - section 5.5, the thing that makes
     * the Briefcase worth having. Returns whether the intent carried one.
     */
    private fun handleSharedFileIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        val streams = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(streamExtra(intent))
            Intent.ACTION_SEND_MULTIPLE -> streamExtras(intent)
            else -> return false
        }
        if (streams.isEmpty()) return false

        // Cleared so the same file is not put in twice on a rotation or a re-entry.
        intent.removeExtra(Intent.EXTRA_STREAM)

        Handler(Looper.getMainLooper()).postDelayed({
            streams.forEach { putUriInBriefcase(it) }
        }, 500)
        return true
    }

    @Suppress("DEPRECATION")
    private fun streamExtra(intent: Intent): Uri? =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

    @Suppress("DEPRECATION")
    private fun streamExtras(intent: Intent): List<Uri> =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) ?: emptyList()
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM) ?: emptyList()
        }

    /**
     * Says a file has turned up from the computer - but only when the folder is not open, in
     * which case the person is already watching it arrive.
     */
    private fun announceBriefcaseArrivals(names: List<String>) {
        if (names.isEmpty()) return
        val folderIsOpen = floatingWindowManager.getAllActiveWindows().any {
            it.windowIdentifier?.startsWith("briefcase:") == true && !it.isMinimized()
        }
        if (folderIsOpen) return

        val from = briefcase.store.site.ifEmpty { "the computer" }
        val text = if (names.size == 1) {
            "'${names.first()}' arrived from $from."
        } else {
            "${names.size} files arrived from $from."
        }
        showNotification("My Briefcase", text) {
            openBriefcaseWindow(briefcaseIcon?.getDesktopIcon()?.id ?: "my.briefcase")
        }
    }

    /** Said when a phone has just been connected to a computer. */
    fun showBriefcaseConnected(site: String) {
        showNotification("My Briefcase", "Sharing with $site.")
    }

    /** The shell's one context menu, for the windows that put their own menus in it. */
    fun contextMenuView(): ContextMenuView? = if (::contextMenu.isInitialized) contextMenu else null

    /**
     * Show a system dialog box (Information, Warning, or Error)
     */
    fun showDialogBox(dialogType: rocks.gorjan.gokixp.apps.dialogbox.DialogType, message: String) {
        // Create Windows dialog
        val windowsDialog = createThemedWindowsDialog()

        // Inflate layout
        val contentView = layoutInflater.inflate(R.layout.program_dialog_box, null)

        // Create DialogBoxApp instance
        val dialogBoxApp = rocks.gorjan.gokixp.apps.dialogbox.DialogBoxApp(
            context = this,
            theme = themeManager.getSelectedTheme(),
            themeManager = themeManager,
            dialogType = dialogType,
            message = message,
            onClose = {
                floatingWindowManager.removeWindow(windowsDialog)
            },
            onPlaySound = { soundResId ->
                playSound(soundResId)
            }
        )

        // Setup the dialog
        dialogBoxApp.setupDialog(contentView)

        // Set window properties
        windowsDialog.setTitle(dialogBoxApp.getTitle())
        windowsDialog.setTaskbarIcon(dialogBoxApp.getIconResId())
        windowsDialog.setContentView(contentView)
        windowsDialog.setWindowSize(260)
        windowsDialog.setMinimizable(false)
        windowsDialog.setContextMenuView(contextMenu)

        // Show the dialog
        floatingWindowManager.showWindow(windowsDialog)
    }

    fun deleteDesktopIcon(iconView: DesktopIconView) {
        // Play recycle sound
        playRecycleSound()

        // Remove from views list
        desktopIconViews.remove(iconView)

        // Remove from desktop container
        desktopContainer.removeView(iconView)

        // Find and remove from desktopIcons list
        val iconToRemove = iconView.getDesktopIcon()
        iconToRemove?.let { icon ->
            // If it's a folder, delete all contents recursively
            if (icon.type == IconType.FOLDER) {
                deleteFolderAndContents(icon.id)
            } else {
                // Just remove this icon
                desktopIcons.removeAll { it.id == icon.id }
            }
        }

        // Save updated icons
        saveDesktopIcons()

        // Refresh all open folder windows
        refreshAllOpenFolders()
    }

    private fun refreshAllOpenFolders() {
        Log.d("MainActivity", "Refreshing all open folder windows")

        // Get all active windows from the floating window manager
        val activeWindows = floatingWindowManager.getAllActiveWindows()

        Log.d("MainActivity", "Found ${activeWindows.size} active windows")

        // Refresh each window (they might be folder windows)
        activeWindows.forEach { dialog ->
            try {
                refreshFolderGridLayout(dialog)
            } catch (e: Exception) {
                // Window might not be a folder window, ignore
                Log.d("MainActivity", "Could not refresh window (might not be a folder): ${e.message}")
            }
        }
    }

    fun addIconToFolder(iconView: DesktopIconView, folderView: FolderView) {
        val icon = iconView.getDesktopIcon() ?: return
        val folder = folderView.getDesktopIcon() ?: return

        Log.d("MainActivity", "Adding icon ${icon.name} to folder ${folder.name}")

        // Set the parent folder ID
        icon.parentFolderId = folder.id

        // Remove the icon view from desktop
        desktopIconViews.remove(iconView)
        desktopContainer.removeView(iconView)

        // Save updated icons (icon is still in desktopIcons list, just has parentFolderId set)
        saveDesktopIcons()

        // Refresh all open folder windows to show the new icon
        refreshAllOpenFolders()

        Log.d("MainActivity", "Icon successfully moved to folder")
    }

    fun isOverRecycleBin(x: Float, y: Float): Boolean {
        // Return false if recycle bin is not visible
        if (!isRecycleBinVisible() || !::recycleBin.isInitialized || recycleBin.parent == null) {
            return false
        }
        // Only reachable from the desktop it is on
        if ((recycleBin.getDesktopIcon()?.page ?: 0) != currentDesktopPage) return false

        // Get recycle bin bounds
        val recycleBinX = recycleBin.x
        val recycleBinY = recycleBin.y
        val recycleBinWidth = recycleBin.width
        val recycleBinHeight = recycleBin.height

        // Check if coordinates are within recycle bin bounds with some tolerance
        val tolerance = 20 // pixels
        return x >= recycleBinX - tolerance &&
               x <= recycleBinX + recycleBinWidth + tolerance &&
               y >= recycleBinY - tolerance &&
               y <= recycleBinY + recycleBinHeight + tolerance
    }

    /** Whether an icon of this kind may be filed inside a folder. */
    fun canGoInFolder(type: IconType): Boolean = when (type) {
        IconType.RECYCLE_BIN, IconType.MY_COMPUTER, IconType.BRIEFCASE -> false
        IconType.APP, IconType.FOLDER, IconType.URL_SHORTCUT -> true
    }

    fun isOverFolder(x: Float, y: Float): FolderView? {
        // Check all desktop icon views to see if any folders are under the coordinates
        desktopIconViews.forEach { iconView ->
            if (iconView is FolderView && iconView.parent != null && iconView.isVisible &&
                (iconView.getDesktopIcon()?.page ?: 0) == currentDesktopPage) {
                val folderX = iconView.x
                val folderY = iconView.y
                val folderWidth = iconView.width
                val folderHeight = iconView.height

                // Check if coordinates are within folder bounds with some tolerance
                val tolerance = 20 // pixels
                if (x >= folderX - tolerance &&
                    x <= folderX + folderWidth + tolerance &&
                    y >= folderY - tolerance &&
                    y <= folderY + folderHeight + tolerance) {
                    return iconView
                }
            }
        }
        return null
    }

    private fun getPinnedApps(): List<String> {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        
        // First try to get as string (new format)
        try {
            val pinnedAppsString = prefs.getString(KEY_PINNED_APPS, "") ?: ""
            if (pinnedAppsString.isNotEmpty()) {
                return pinnedAppsString.split(",")
            }
        } catch (e: ClassCastException) {
            Log.w("MainActivity", "Found old format pinned apps data, migrating...")
        }

        return emptyList()
    }
    
    private fun togglePinnedApp(packageName: String) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val currentPinned = getPinnedApps().toMutableList()

        if (currentPinned.contains(packageName)) {
            // Unpin the app - no sorting needed
            currentPinned.remove(packageName)
            val pinnedAppsString = currentPinned.joinToString(",")
            prefs.edit { putString(KEY_PINNED_APPS, pinnedAppsString) }
            Log.d("MainActivity", "Unpinned app: $packageName")
        } else {
            // Pin the app - add immediately without sorting for instant UI response
            currentPinned.add(packageName)
            val pinnedAppsString = currentPinned.joinToString(",")
            prefs.edit { putString(KEY_PINNED_APPS, pinnedAppsString) }
            Log.d("MainActivity", "Pinned app: $packageName (will sort in background)")

            // Sort in background thread to avoid UI freeze
            Thread {
                try {
                    val packageManager = packageManager
                    val sortedPinned = currentPinned.sortedBy { pkg ->
                        try {
                            // Check if it's a system app
                            if (pkg.startsWith("system.")) {
                                // Get name from system apps list
                                val systemApps = getSystemAppsList()
                                val systemApp = systemApps.find { it.packageName == pkg }
                                systemApp?.name?.lowercase() ?: pkg.lowercase()
                            } else {
                                // Regular app - get from package manager
                                val appInfo = packageManager.getApplicationInfo(pkg, 0)
                                packageManager.getApplicationLabel(appInfo).toString().lowercase()
                            }
                        } catch (e: Exception) {
                            pkg.lowercase()
                        }
                    }

                    // Update with sorted list
                    runOnUiThread {
                        val sortedAppsString = sortedPinned.joinToString(",")
                        prefs.edit { putString(KEY_PINNED_APPS, sortedAppsString) }

                        // Refresh UI with sorted list
                        val commandsRecyclerView = findViewById<RecyclerView>(R.id.commands_recycler_view)
                        if (commandsRecyclerView != null) {
                            setupCommandsList(commandsRecyclerView)
                        }
                        Log.d("MainActivity", "Sorted pinned apps in background: $sortedPinned")
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error sorting pinned apps in background", e)
                }
            }.start()
        }
    }
    
    private fun isAppPinned(packageName: String): Boolean {
        return getPinnedApps().contains(packageName)
    }

    private fun getHiddenApps(): Set<String> {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return try {
            val hiddenAppsString = prefs.getString(KEY_HIDDEN_APPS, "") ?: ""
            if (hiddenAppsString.isEmpty()) emptySet()
            else hiddenAppsString.split(",").filter { it.isNotEmpty() }.toSet()
        } catch (e: ClassCastException) {
            Log.w("MainActivity", "Unexpected hidden apps format, ignoring", e)
            emptySet()
        }
    }

    private fun toggleHiddenApp(packageName: String) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val hidden = getHiddenApps().toMutableSet()

        if (!hidden.remove(packageName)) {
            hidden.add(packageName)
            Log.d("MainActivity", "Hid app: $packageName")
        } else {
            Log.d("MainActivity", "Unhid app: $packageName")
        }

        prefs.edit { putString(KEY_HIDDEN_APPS, hidden.joinToString(",")) }
    }

    private fun isAppHidden(packageName: String): Boolean {
        return getHiddenApps().contains(packageName)
    }

    private fun refreshDesktopIcons() {
        Log.d("MainActivity", "Refreshing desktop icons to get updated dynamic icons")
        
        // Make all icons and recycle bin disappear first
        desktopIconViews.forEach { iconView ->
            iconView.alpha = 0f
        }

        loadDesktopIcons()
        
        // Wait 200ms, then refresh and make them reappear
        Handler(Looper.getMainLooper()).postDelayed({
            desktopIcons.forEachIndexed { index, icon ->
                val iconView = desktopIconViews.getOrNull(index)
                if (iconView != null) {
                    // Skip recycle bin - it has its own theme handling via recycleBin.setThemeIcon()
                    if (icon.packageName == "recycle.bin") {
                        Log.d("MainActivity", "Skipping recycle bin refresh - handled separately by setThemeIcon()")
                        iconView.alpha = 1f // Make it visible again
                        return@forEachIndexed
                    }

                    // Make the icon reappear
                    iconView.alpha = 1f
                }
            }
            
            // Also refresh start menu apps
            loadInstalledApps()
            Log.d("MainActivity", "Desktop icon refresh complete")
        }, 200)
    }

    // ========== NEW RESPONSIVE GRID SYSTEM ==========

    /**
     * Setup foldable device detection using WindowManager library
     */
    private fun setupFoldableDeviceDetection() {
        lifecycleScope.launch {
            val windowInfoTracker = WindowInfoTracker.getOrCreate(this@MainActivity)
            windowInfoTracker.windowLayoutInfo(this@MainActivity)
                .collectLatest { info ->
                    val foldingFeature = info.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()

                    val previousState = isFoldableUnfolded

                    if (foldingFeature != null) {
                        // Device has a folding feature (hinge)
                        isFoldableUnfolded = when (foldingFeature.state) {
                            FoldingFeature.State.FLAT -> {
                                // Device is fully unfolded → using internal (main) screen
                                Log.d("MainActivity", "Foldable device detected: FLAT (unfolded)")
                                true
                            }
                            FoldingFeature.State.HALF_OPENED -> {
                                // Device is partially folded (like laptop mode)
                                Log.d("MainActivity", "Foldable device detected: HALF_OPENED")
                                true
                            }
                            else -> {
                                Log.d("MainActivity", "Foldable device detected: ${foldingFeature.state}")
                                false
                            }
                        }
                    } else {
                        // No folding feature detected - this is a regular phone or tablet
                        // Don't override orientation for tablets/large phones
                        // Only actual foldables with a hinge should trigger landscape mode in portrait
                        isFoldableUnfolded = false
                        Log.d("MainActivity", "No folding feature detected - using device orientation")
                    }

                    // If state changed, refresh desktop layout
                    if (previousState != isFoldableUnfolded) {
                        Log.d("MainActivity", "Foldable state changed from $previousState to $isFoldableUnfolded - refreshing desktop")
                        runOnUiThread {
                            refreshDesktopIcons()
                        }
                    }
                }
        }
    }

    /**
     * Get current screen orientation
     * Returns LANDSCAPE if:
     * - Device is in landscape orientation, OR
     * - Device is a foldable/tablet with large screen active
     */
    private fun getCurrentOrientation(): ScreenOrientation {
        // Check if in landscape orientation
        if (resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            return ScreenOrientation.LANDSCAPE
        }

        // Check if foldable is unfolded or if it's a large screen device
        return if (isFoldableUnfolded) {
            ScreenOrientation.LANDSCAPE
        } else {
            ScreenOrientation.PORTRAIT
        }
    }

    /**
     * Calculate dynamic number of columns based on screen width and orientation
     */
    private fun calculateGridColumns(orientation: ScreenOrientation? = null): Int {
        val targetOrientation = orientation ?: getCurrentOrientation()
        val containerWidth = desktopContainer.width.toFloat()
        val iconWidthDp = 80f // Icon width in dp
        val iconWidthPx = iconWidthDp * resources.displayMetrics.density

        // Calculate how many icons fit horizontally
        val columns = (containerWidth / iconWidthPx).toInt()

        // Ensure at least 1 column
        val result = maxOf(1, columns)

        Log.d("MainActivity", "calculateGridColumns($targetOrientation): containerWidth=$containerWidth, iconWidthPx=$iconWidthPx, columns=$result")
        return result
    }

    /**
     * Calculate dynamic number of rows based on screen height and orientation
     */
    private fun calculateGridRows(orientation: ScreenOrientation? = null): Int {
        val targetOrientation = orientation ?: getCurrentOrientation()
        val containerHeight = desktopContainer.height.toFloat()
        val iconHeightDp = 90f // Icon height in dp
        val iconHeightPx = iconHeightDp * resources.displayMetrics.density

        // Account for taskbar and top margin
        val taskbarHeightPx = 70 * resources.displayMetrics.density
        val topMarginPx = 60 * resources.displayMetrics.density
        val usableHeight = containerHeight - taskbarHeightPx - topMarginPx

        // Calculate how many icons fit vertically
        val rows = (usableHeight / iconHeightPx).toInt()

        // Ensure at least 1 row
        val result = maxOf(1, rows)

        Log.d("MainActivity", "calculateGridRows($targetOrientation): usableHeight=$usableHeight, iconHeightPx=$iconHeightPx, rows=$result")
        return result
    }

    /**
     * Convert grid index to (row, col) position
     * @param index Linear index (0, 1, 2, 3...)
     * @param orientation Target orientation
     * @return Pair of (row, col)
     */
    private fun convertIndexToPosition(index: Int, orientation: ScreenOrientation? = null): Pair<Int, Int> {
        val columns = calculateGridColumns(orientation)
        val row = index / columns
        val col = index % columns
        Log.d("MainActivity", "convertIndexToPosition: index=$index, columns=$columns -> row=$row, col=$col")
        return Pair(row, col)
    }

    /**
     * Convert old x/y coordinates to grid index
     * Used for migration from old system
     */
    private fun convertXYToGridIndex(x: Float, y: Float, orientation: ScreenOrientation): Int {
        val columns = calculateGridColumns(orientation)
        val containerWidth = desktopContainer.width.toFloat()
        val containerHeight = desktopContainer.height.toFloat()

        val taskbarHeightPx = 70 * resources.displayMetrics.density
        val topMarginPx = 60 * resources.displayMetrics.density
        val usableHeight = containerHeight - taskbarHeightPx - topMarginPx

        val cellWidth = containerWidth / columns
        val cellHeight = usableHeight / calculateGridRows(orientation)

        // Adjust y for top margin
        val adjustedY = y - topMarginPx

        // Calculate which cell the icon center is in
        val iconWidthPx = 90f * resources.displayMetrics.density
        val iconHeightPx = 100f * resources.displayMetrics.density
        val centerX = x + iconWidthPx / 2
        val centerY = adjustedY + iconHeightPx / 2

        val col = (centerX / cellWidth).toInt().coerceIn(0, columns - 1)
        val row = (centerY / cellHeight).toInt().coerceIn(0, calculateGridRows(orientation) - 1)

        val index = row * columns + col
        Log.d("MainActivity", "convertXYToGridIndex: x=$x, y=$y -> row=$row, col=$col -> index=$index")
        return index
    }

    /**
     * Migrate icons from old x/y system to new grid index system
     */
    private fun migrateIconsToGridSystem(skipIds: Set<String> = emptySet()) {
        val currentOrientation = getCurrentOrientation()
        var migrationCount = 0

        desktopIcons.forEach { icon ->
            // Skip icons in folders - they don't need grid positions
            if (icon.parentFolderId != null) return@forEach
            // Left for reflowIconsWithoutPosition to put in a free slot
            if (icon.id in skipIds) return@forEach

            // Check if icon needs migration (has no grid indices)
            if (icon.portraitGridIndex == null && icon.landscapeGridIndex == null) {
                // Convert x/y to grid index for current orientation
                val gridIndex = convertXYToGridIndex(icon.x, icon.y, currentOrientation)

                when (currentOrientation) {
                    ScreenOrientation.PORTRAIT -> {
                        icon.portraitGridIndex = gridIndex
                        Log.d("MainActivity", "Migrated icon ${icon.name} from x/y to portrait grid index $gridIndex")
                    }
                    ScreenOrientation.LANDSCAPE -> {
                        icon.landscapeGridIndex = gridIndex
                        Log.d("MainActivity", "Migrated icon ${icon.name} from x/y to landscape grid index $gridIndex")
                    }
                }
                migrationCount++
            }
        }

        if (migrationCount > 0) {
            Log.d("MainActivity", "Migrated $migrationCount icons from x/y to grid system")
        }
    }

    /**
     * Position all desktop icons based on their grid indices for current orientation
     */
    private fun positionIconsFromGridIndices() {
        val currentOrientation = getCurrentOrientation()

        desktopIcons.forEach { icon ->
            // Skip icons in folders
            if (icon.parentFolderId != null) return@forEach

            // Find the corresponding view by matching the icon
            val iconView = desktopIconViews.find { it.getDesktopIcon() == icon }
            if (iconView == null) {
                Log.w("MainActivity", "No view found for icon ${icon.name}")
                return@forEach
            }

            // Get grid index for current orientation
            val gridIndex = when (currentOrientation) {
                ScreenOrientation.PORTRAIT -> icon.portraitGridIndex
                ScreenOrientation.LANDSCAPE -> icon.landscapeGridIndex
            }

            if (gridIndex != null) {
                // Convert grid index to screen position
                val (row, col) = convertIndexToPosition(gridIndex, currentOrientation)
                val (x, y) = getGridCoordinatesFromIndex(row, col)

                // Update icon position
                icon.x = x
                icon.y = y
                iconView.x = x
                iconView.y = y

                Log.d("MainActivity", "Positioned ${icon.name} at grid index $gridIndex (row=$row, col=$col) -> x=$x, y=$y")
            }
        }
    }

    /**
     * Auto-assign grid indices to icons that don't have position in current orientation, or
     * whose cell is past the end of this orientation's grid - a desktop filled in portrait has
     * more cells than the same desktop sideways. Each goes in the first free cell of its own
     * desktop or, when that one is full in this orientation, of the first desktop after it
     * with room. Only this orientation's page changes, so turning back finds the other as left.
     */
    private fun reflowIconsWithoutPosition() {
        val currentOrientation = getCurrentOrientation()
        val capacity = calculateGridColumns(currentOrientation) * calculateGridRows(currentOrientation)
        // Straight after a rotation the container can still have its old shape, and a grid
        // measured on that would send icons to other desktops for good: only then is the end
        // of the grid taken on trust.
        val gridIsCurrent = desktopContainer.width > 0 && desktopContainer.height > 0 &&
            (desktopContainer.width > desktopContainer.height) ==
            (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)

        val onDesktop = desktopIcons.filter { it.parentFolderId == null }

        // Get icons that need reflow (no grid index for current orientation, or off its grid)
        val iconsToReflow = onDesktop.filter { icon ->
            val gridIndex = gridIndexOf(icon)
            gridIndex == null || (gridIsCurrent && gridIndex >= capacity)
        }

        if (iconsToReflow.isEmpty()) {
            Log.d("MainActivity", "No icons need reflow for $currentOrientation orientation")
            return
        }

        // Build set of occupied grid indices, per desktop
        val occupiedIndices = mutableMapOf<Int, MutableSet<Int>>()
        onDesktop.forEach { icon ->
            if (iconsToReflow.any { it === icon }) return@forEach
            val gridIndex = gridIndexOf(icon) ?: return@forEach
            occupiedIndices.getOrPut(icon.page) { mutableSetOf() }.add(gridIndex)
        }

        iconsToReflow.forEach { icon ->
            // Find the first free index, on this icon's desktop or the next one with room
            var page = icon.page
            var nextIndex = 0
            while (true) {
                val taken = occupiedIndices.getOrPut(page) { mutableSetOf() }
                nextIndex = 0
                while (taken.contains(nextIndex)) nextIndex++
                if (!gridIsCurrent || nextIndex < capacity) break
                page++
            }
            if (page != icon.page) {
                Log.d("MainActivity", "Desktop ${icon.page + 1} is full in $currentOrientation, moving ${icon.name} to desktop ${page + 1}")
                icon.page = page
            }

            // Assign this index
            when (currentOrientation) {
                ScreenOrientation.PORTRAIT -> icon.portraitGridIndex = nextIndex
                ScreenOrientation.LANDSCAPE -> icon.landscapeGridIndex = nextIndex
            }
            Log.d("MainActivity", "Auto-assigned $currentOrientation grid index $nextIndex on desktop ${page + 1} to ${icon.name}")

            // Convert to screen position
            val (row, col) = convertIndexToPosition(nextIndex, currentOrientation)
            val (x, y) = getGridCoordinatesFromIndex(row, col)

            icon.x = x
            icon.y = y

            // Update view position if it exists (find by matching icon, not by index)
            val iconView = desktopIconViews.find { it.getDesktopIcon() === icon }
            if (iconView != null) {
                iconView.x = x
                iconView.y = y
            } else {
                Log.w("MainActivity", "No view found for reflowed icon ${icon.name}")
            }

            occupiedIndices.getValue(page).add(nextIndex)
        }

        Log.d("MainActivity", "Reflowed ${iconsToReflow.size} icons for $currentOrientation orientation")

        // A desktop may have been needed past the last one
        applyDesktopPageShifts()
        updateDesktopPageIndicator()
    }

    /** The icon's grid cell in the current orientation, if it has one. */
    private fun gridIndexOf(icon: DesktopIcon): Int? = when (getCurrentOrientation()) {
        ScreenOrientation.PORTRAIT -> icon.portraitGridIndex
        ScreenOrientation.LANDSCAPE -> icon.landscapeGridIndex
    }

    // ========== DESKTOPS (HOME SCREENS) ==========
    //
    // Several desktops side by side, swiped between like any other launcher's home screens.
    // They all live in the one desktop container: each icon and widget knows its page, and
    // is drawn a screen width per page away from the one being shown (pageShift on the view),
    // so everything else - the grid, dragging, saving - keeps working in page coordinates.
    // Clippy and Quick Glance aren't on a page and stay put.

    /** The desktop an icon is on in the current orientation. */
    private var DesktopIcon.page: Int
        get() = when (getCurrentOrientation()) {
            ScreenOrientation.PORTRAIT -> portraitPage
            ScreenOrientation.LANDSCAPE -> landscapePage
        }
        set(value) {
            when (getCurrentOrientation()) {
                ScreenOrientation.PORTRAIT -> portraitPage = value
                ScreenOrientation.LANDSCAPE -> landscapePage = value
            }
        }

    private fun setupDesktopPages() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        // Clamped to the desktops there are once the icons are loaded
        currentDesktopPage = prefs.getInt(KEY_DESKTOP_CURRENT_PAGE, 0).coerceAtLeast(0)
        desktopPagePosition = currentDesktopPage.toFloat()

        // Every icon and widget is drawn on its own page the moment it is put on the desktop,
        // whichever of the many places that do it
        desktopContainer.setOnHierarchyChangeListener(object : ViewGroup.OnHierarchyChangeListener {
            override fun onChildViewAdded(parent: View?, child: View?) {
                child?.let { applyPageShift(it, desktopPagePosition) }
            }

            override fun onChildViewRemoved(parent: View?, child: View?) {
                when (child) {
                    is DesktopIconView -> child.pageShift = 0f
                    is DesktopWidgetView -> child.pageShift = 0f
                    is WidgetPlaceholderView -> child.pageShift = 0f
                }
            }
        })
        // A page is a screen width, which a rotation changes
        desktopContainer.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) applyDesktopPageShifts()
        }

        setupDesktopPageIndicator()
    }

    /**
     * How many desktops there are to swipe through in this orientation: as many as reach the
     * last one with something on it. There is no adding or removing them by hand - one is made
     * by carrying an icon past the last, and goes when nothing is left on it (see
     * compactDesktopPages).
     */
    private fun visibleDesktopPageCount(): Int {
        val lastIconPage = desktopIcons.filter { it.parentFolderId == null }.maxOfOrNull { it.page } ?: 0
        val lastWidgetPage = if (::desktopWidgetManager.isInitialized) desktopWidgetManager.lastUsedPage() else -1
        return maxOf(1, lastIconPage + 1, lastWidgetPage + 1)
    }

    private fun desktopPageOf(view: View): Int? = when (view) {
        is DesktopIconView -> view.getDesktopIcon()?.page ?: 0
        is DesktopWidgetView -> view.page
        is WidgetPlaceholderView -> view.page
        else -> null
    }

    private fun applyPageShift(view: View, position: Float) {
        val page = desktopPageOf(view) ?: return
        val shift = (page - position) * desktopContainer.width
        when (view) {
            is DesktopIconView -> view.pageShift = shift
            is DesktopWidgetView -> view.pageShift = shift
            is WidgetPlaceholderView -> view.pageShift = shift
        }
    }

    /** Draws everything on the desktop at its own page, the desktop scrolled to [position]. */
    private fun applyDesktopPageShifts(position: Float = desktopPagePosition) {
        for (i in 0 until desktopContainer.childCount) {
            val child = desktopContainer.getChildAt(i)
            // Stays under the finger while the desktops slide past it
            if (child === iconCarriedAcrossPages) continue
            applyPageShift(child, position)
        }
    }

    /** After loading: a desktop for everything that is on one, and the one shown still there. */
    private fun reconcileDesktopPages() {
        val count = visibleDesktopPageCount()
        if (currentDesktopPage >= count) {
            currentDesktopPage = count - 1
            desktopPagePosition = currentDesktopPage.toFloat()
            saveDesktopPageState()
        }
        applyDesktopPageShifts()
        updateDesktopPageIndicator()
    }

    private fun saveDesktopPageState() {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit {
            putInt(KEY_DESKTOP_CURRENT_PAGE, currentDesktopPage)
        }
    }

    /**
     * Drops desktops nothing is on any more, after whatever change is in hand has settled
     * (a delete, a drop into a folder or the Recycle Bin, a widget removed).
     */
    private fun scheduleDesktopPageCompaction() {
        if (!::desktopContainer.isInitialized || desktopPageCompactionPosted) return
        desktopPageCompactionPosted = true
        desktopContainer.post {
            desktopPageCompactionPosted = false
            compactDesktopPages()
        }
    }

    /**
     * A desktop lasts as long as an icon or widget is on it, in either orientation. Empty ones
     * are closed up: everything after moves back, and the one shown stays shown, or if it was
     * the one that went, the desktop taking its place.
     */
    private fun compactDesktopPages() {
        // Mid-carry the desktop just left can be empty for a moment; the drop settles it
        if (iconCarriedAcrossPages != null) return

        val onDesktop = desktopIcons.filter { it.parentFolderId == null }
        val used = sortedSetOf<Int>()
        onDesktop.forEach {
            used.add(it.portraitPage)
            used.add(it.landscapePage)
        }
        if (::desktopWidgetManager.isInitialized) used.addAll(desktopWidgetManager.usedPages())

        // A page's new number is how many used pages come before it
        val renumber = { page: Int -> used.headSet(page).size }
        val closedUp = used.withIndex().any { (index, page) -> index != page }
        if (closedUp) {
            Log.d("MainActivity", "Closing up empty desktops; in use: $used")
            onDesktop.forEach {
                it.portraitPage = renumber(it.portraitPage)
                it.landscapePage = renumber(it.landscapePage)
            }
            if (::desktopWidgetManager.isInitialized) desktopWidgetManager.renumberPages(renumber)
            currentDesktopPage = renumber(currentDesktopPage)
            saveDesktopIcons()
        }

        val count = visibleDesktopPageCount()
        val shown = currentDesktopPage.coerceIn(0, count - 1)
        // Not when nothing moved: a slide in progress is left to finish
        if (closedUp || shown != currentDesktopPage) {
            desktopPageAnimator?.cancel()
            desktopPageAnimator = null
            currentDesktopPage = shown
            desktopPagePosition = shown.toFloat()
        }
        saveDesktopPageState()
        applyDesktopPageShifts()
        updateDesktopPageIndicator()
    }

    /** Slides to desktop [target] (clamped to the ones there are). */
    fun goToDesktopPage(target: Int, animate: Boolean = true) {
        val page = target.coerceIn(0, visibleDesktopPageCount() - 1)
        desktopPageAnimator?.cancel()
        desktopPageAnimator = null
        if (page != currentDesktopPage) {
            hideContextMenu()
            if (::desktopWidgetManager.isInitialized) desktopWidgetManager.exitEditMode()
        }
        currentDesktopPage = page
        saveDesktopPageState()
        updateDesktopPageIndicator()

        if (!animate || desktopContainer.width == 0 || desktopPagePosition == page.toFloat()) {
            desktopPagePosition = page.toFloat()
            applyDesktopPageShifts()
            return
        }
        desktopPageAnimator = android.animation.ValueAnimator.ofFloat(desktopPagePosition, page.toFloat()).apply {
            duration = 250L
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener {
                desktopPagePosition = it.animatedValue as Float
                applyDesktopPageShifts()
            }
            start()
        }
    }

    /**
     * A horizontal swipe on the desktop. Left goes to the next desktop; right to the one
     * before, and from the first one opens the swipe right app as it always has.
     */
    fun onDesktopSwipe(rightward: Boolean) {
        if (rightward) {
            if (currentDesktopPage > 0) goToDesktopPage(currentDesktopPage - 1) else launchSwipeRightApp()
        } else if (currentDesktopPage < visibleDesktopPageCount() - 1) {
            goToDesktopPage(currentDesktopPage + 1)
        }
    }

    /** True when nothing but [except] (if given) is on desktop [page]. */
    private fun isDesktopPageEmpty(page: Int, except: DesktopIcon? = null): Boolean {
        val hasIcons = desktopIcons.any { it.parentFolderId == null && it !== except && it.page == page }
        val hasWidgets = ::desktopWidgetManager.isInitialized && desktopWidgetManager.hasWidgetsOn(page)
        return !hasIcons && !hasWidgets
    }

    /**
     * Puts [icon] on desktop [page] in both orientations, in the first free cell for this one;
     * the other orientation finds it a cell when the phone is turned.
     */
    private fun placeOnDesktopPage(icon: DesktopIcon, page: Int) {
        icon.portraitPage = page
        icon.landscapePage = page
        icon.portraitGridIndex = null
        icon.landscapeGridIndex = null
        val taken = desktopIcons
            .filter { it !== icon && it.parentFolderId == null && it.page == page }
            .mapNotNull { gridIndexOf(it) }
            .toSet()
        var index = 0
        while (index in taken) index++
        when (getCurrentOrientation()) {
            ScreenOrientation.PORTRAIT -> icon.portraitGridIndex = index
            ScreenOrientation.LANDSCAPE -> icon.landscapeGridIndex = index
        }
    }

    /**
     * An icon in Move mode was dragged to ([rawX] on screen). Held at the left or right edge
     * it carries over to the desktop that way, one desktop at a time and back again as often
     * as wanted, past the last one into a new one as long as it isn't leaving an empty one
     * behind.
     *
     * "At the edge" is the finger near it, or the icon itself pushed part way off the screen:
     * the finger is usually in the middle of an icon that is wider than any edge zone, so on
     * its own it would have to go further than the icon visibly can.
     */
    fun onDesktopIconDragged(iconView: DesktopIconView, rawX: Float) {
        val width = desktopContainer.width
        if (width == 0) return
        val location = IntArray(2)
        desktopContainer.getLocationOnScreen(location)
        val edge = 40 * resources.displayMetrics.density
        // A first or last column icon already pokes a little past the edge; a quarter is a push
        val overhang = iconView.width * 0.25f
        val direction = when {
            rawX < location[0] + edge || iconView.x < -overhang -> -1
            rawX > location[0] + width - edge || iconView.x + iconView.width > width + overhang -> 1
            else -> 0
        }
        if (direction == edgeFlipDirection) return
        cancelEdgeFlip()
        if (direction == 0) return
        edgeFlipDirection = direction
        scheduleEdgeFlip(iconView, direction, 600L)
    }

    private fun scheduleEdgeFlip(iconView: DesktopIconView, direction: Int, delayMs: Long) {
        val flip = Runnable {
            edgeFlipRunnable = null
            if (carryIconToPage(iconView, currentDesktopPage + direction)) {
                // Still held there: on to the next one
                scheduleEdgeFlip(iconView, direction, 900L)
            }
        }
        edgeFlipRunnable = flip
        desktopContainer.postDelayed(flip, delayMs)
    }

    private fun carryIconToPage(iconView: DesktopIconView, target: Int): Boolean {
        val icon = iconView.getDesktopIcon() ?: return false
        if (target < 0) return false
        // Past the last desktop makes a new one, unless that leaves an empty one behind
        if (target >= visibleDesktopPageCount() && isDesktopPageEmpty(currentDesktopPage, except = icon)) return false
        Helpers.performHapticFeedback(this)
        icon.portraitPage = target
        icon.landscapePage = target
        // Its cells were on the desktop it left; the drop picks one here, and the other
        // orientation finds one when the phone is turned
        icon.portraitGridIndex = null
        icon.landscapeGridIndex = null
        iconCarriedAcrossPages = iconView
        goToDesktopPage(target)
        return true
    }

    private fun cancelEdgeFlip() {
        edgeFlipRunnable?.let { desktopContainer.removeCallbacks(it) }
        edgeFlipRunnable = null
        edgeFlipDirection = 0
    }

    /** The icon being dragged was let go (or the drag was cancelled). */
    fun onDesktopIconDragEnded() {
        cancelEdgeFlip()
        if (iconCarriedAcrossPages != null) {
            // Land the slide now, so the icon isn't moved under the finger as it finishes
            desktopPageAnimator?.end()
            iconCarriedAcrossPages = null
            applyDesktopPageShifts()
        }
    }

    /** Little squares above the taskbar, one per desktop, shown when there is more than one. */
    private fun setupDesktopPageIndicator() {
        val density = resources.displayMetrics.density
        val indicator = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
            isClickable = false
            isFocusable = false
            visibility = View.GONE
            elevation = 1f * density
        }
        val params = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
            addRule(RelativeLayout.CENTER_HORIZONTAL)
            // Clear of the taskbar (40dp, 30dp up from the bottom)
            bottomMargin = (76 * density).toInt()
        }
        findViewById<RelativeLayout>(R.id.main_background).addView(indicator, params)
        desktopPageIndicator = indicator
    }

    private fun updateDesktopPageIndicator() {
        val indicator = desktopPageIndicator ?: return
        val count = visibleDesktopPageCount()
        if (count <= 1) {
            indicator.visibility = View.GONE
            return
        }
        indicator.visibility = View.VISIBLE
        val density = resources.displayMetrics.density
        val size = (7 * density).toInt()
        val gap = (4 * density).toInt()
        while (indicator.childCount < count) {
            indicator.addView(View(this), LinearLayout.LayoutParams(size, size).apply {
                marginStart = gap
                marginEnd = gap
            })
        }
        while (indicator.childCount > count) indicator.removeViewAt(indicator.childCount - 1)
        for (i in 0 until count) {
            val selected = i == currentDesktopPage
            indicator.getChildAt(i).background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(if (selected) Color.WHITE else Color.argb(110, 255, 255, 255))
                setStroke(maxOf(1, density.toInt()), Color.argb(160, 0, 0, 0))
            }
        }
    }

    // ========== END DESKTOPS ==========

    /**
     * Get screen coordinates from grid row/col
     * Helper function that uses dynamic grid calculation
     */
    private fun getGridCoordinatesFromIndex(row: Int, col: Int): Pair<Float, Float> {
        val columns = calculateGridColumns()
        val rows = calculateGridRows()

        val containerWidth = desktopContainer.width.toFloat()
        val containerHeight = desktopContainer.height.toFloat()

        val taskbarHeightPx = 70 * resources.displayMetrics.density
        val topMarginPx = 60 * resources.displayMetrics.density
        val usableHeight = containerHeight - taskbarHeightPx - topMarginPx

        val cellWidth = containerWidth / columns
        val cellHeight = usableHeight / rows

        val iconWidthDp = 90f
        val iconHeightDp = 100f
        val iconWidthPx = iconWidthDp * resources.displayMetrics.density
        val iconHeightPx = iconHeightDp * resources.displayMetrics.density

        // Calculate center of the grid cell
        val cellCenterX = (col * cellWidth) + (cellWidth / 2)
        val cellCenterY = topMarginPx + (row * cellHeight) + (cellHeight / 2)

        // Position icon so its center aligns with cell center
        val x = cellCenterX - (iconWidthPx / 2)
        val y = cellCenterY - (iconHeightPx / 2)

        return Pair(x, y)
    }

    // ========== END NEW RESPONSIVE GRID SYSTEM ==========

    private fun getGridDimensions(): Pair<Float, Float> {
        // Use the desktop container dimensions (where icons are placed)
        val containerWidth = desktopContainer.width.toFloat()
        val containerHeight = desktopContainer.height.toFloat()
        
        // Account for taskbar (40dp + 30dp margin = 70dp) and top margin (60dp)
        val taskbarHeightPx = 70 * resources.displayMetrics.density
        val topMarginPx = 60 * resources.displayMetrics.density
        val usableHeight = containerHeight - taskbarHeightPx - topMarginPx
        
        val cellWidth = containerWidth / GRID_COLUMNS
        val cellHeight = usableHeight / GRID_ROWS
        
        Log.d("MainActivity", "Grid dimensions: cellWidth=$cellWidth, cellHeight=$cellHeight, container=${containerWidth}x${containerHeight}, usableHeight=$usableHeight")
        
        return Pair(cellWidth, cellHeight)
    }
    
    private fun getGridCoordinates(row: Int, col: Int): Pair<Float, Float> {
        val (cellWidth, cellHeight) = getGridDimensions()
        
        // Get actual icon dimensions in pixels
        val iconWidthDp = 90f // Icon width in dp
        val iconHeightDp = 100f // Icon height in dp
        val iconWidthPx = iconWidthDp * resources.displayMetrics.density
        val iconHeightPx = iconHeightDp * resources.displayMetrics.density
        
        // Account for top margin
        val topMarginPx = 60 * resources.displayMetrics.density
        
        // Calculate center of the grid cell (with top margin offset)
        val cellCenterX = (col * cellWidth) + (cellWidth / 2)
        val cellCenterY = topMarginPx + (row * cellHeight) + (cellHeight / 2)
        
        // Position icon so its center aligns with cell center
        val x = cellCenterX - (iconWidthPx / 2)
        val y = cellCenterY - (iconHeightPx / 2)
        
        Log.d("MainActivity", "Grid coordinates for ($row, $col): icon position ($x, $y)")
        
        return Pair(x, y)
    }
    
    fun snapSingleIconToGrid(iconView: DesktopIconView) {
        val currentOrientation = getCurrentOrientation()
        val columns = calculateGridColumns()
        val rows = calculateGridRows()

        val occupiedIndices = mutableSetOf<Int>()

        // Get all current occupied grid indices (excluding the icon being snapped)
        val page = iconView.getDesktopIcon()?.page ?: currentDesktopPage
        desktopIcons.forEach { icon ->
            // Skip icons in folders
            if (icon.parentFolderId != null) return@forEach
            // and those on other desktops
            if (icon.page != page) return@forEach

            // Find the view by matching the icon
            val view = desktopIconViews.find { it.getDesktopIcon() == icon }
            if (view != null && view != iconView && view.parent != null && view.isVisible) {
                // Get grid index for current orientation
                val gridIndex = when (currentOrientation) {
                    ScreenOrientation.PORTRAIT -> icon.portraitGridIndex
                    ScreenOrientation.LANDSCAPE -> icon.landscapeGridIndex
                }

                if (gridIndex != null) {
                    occupiedIndices.add(gridIndex)
                }
            }
        }

        // Convert current position to grid index
        val currentGridIndex = convertXYToGridIndex(iconView.x, iconView.y, currentOrientation)

        // Find nearest available index
        var nearestIndex = currentGridIndex
        if (occupiedIndices.contains(nearestIndex)) {
            // Current position is occupied, find nearest available
            nearestIndex = findNearestAvailableIndex(currentGridIndex, occupiedIndices, columns, rows)
        }

        // Convert grid index to position
        val (row, col) = convertIndexToPosition(nearestIndex, currentOrientation)
        val (newX, newY) = getGridCoordinatesFromIndex(row, col)

        // Update view position
        iconView.x = newX
        iconView.y = newY

        // Update the desktop icon's position and grid index
        iconView.getDesktopIcon()?.let { icon ->
            icon.x = newX
            icon.y = newY

            // Save grid index for current orientation
            when (currentOrientation) {
                ScreenOrientation.PORTRAIT -> {
                    icon.portraitGridIndex = nearestIndex
                    Log.d("MainActivity", "Snapped ${icon.name} to portrait grid index $nearestIndex (row=$row, col=$col)")
                }
                ScreenOrientation.LANDSCAPE -> {
                    icon.landscapeGridIndex = nearestIndex
                    Log.d("MainActivity", "Snapped ${icon.name} to landscape grid index $nearestIndex (row=$row, col=$col)")
                }
            }
        }
    }

    /**
     * Find nearest available grid index (spiral search from target index)
     */
    private fun findNearestAvailableIndex(targetIndex: Int, occupiedIndices: Set<Int>, columns: Int, rows: Int): Int {
        // If target is available, use it
        if (!occupiedIndices.contains(targetIndex)) {
            return targetIndex
        }

        val maxGridSize = columns * rows
        val targetRow = targetIndex / columns
        val targetCol = targetIndex % columns

        // Spiral search outward from target position
        for (radius in 1..maxOf(columns, rows)) {
            for (dr in -radius..radius) {
                for (dc in -radius..radius) {
                    // Only check cells at current radius (not interior)
                    if (Math.abs(dr) != radius && Math.abs(dc) != radius) continue

                    val row = targetRow + dr
                    val col = targetCol + dc

                    // Check bounds
                    if (row < 0 || row >= rows || col < 0 || col >= columns) continue

                    val index = row * columns + col
                    if (index >= 0 && index < maxGridSize && !occupiedIndices.contains(index)) {
                        return index
                    }
                }
            }
        }

        // Fallback: find first available index
        for (i in 0 until maxGridSize) {
            if (!occupiedIndices.contains(i)) {
                return i
            }
        }

        // No available positions (should never happen)
        return targetIndex
    }
    
    
    private fun isSoundMuted(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_SOUND_MUTED, false)
    }
    
    // Grid system is now always enabled - no toggle needed


    private fun toggleSoundMute() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val currentlyMuted = isSoundMuted()
        prefs.edit {putBoolean(KEY_SOUND_MUTED, !currentlyMuted) }
        updateVolumeIcon()

        // Play a brief sound to indicate the toggle (only if unmuting)
        if (currentlyMuted) {
            // Only play ding sound when unmuting
            playDingSound()
        }
        
        Log.d("MainActivity", "Sound ${if (!currentlyMuted) "muted" else "unmuted"}")
    }
    
    private fun updateVolumeIcon() {
        val volumeIcon = findViewById<ImageView>(R.id.volume_icon)
        val isMuted = isSoundMuted()
        val iconResource = getVolumeIconForCurrentTheme(isMuted)

        volumeIcon?.setImageResource(iconResource)
    }
    
    // "statusbar" is not in getSystemService's @ServiceName allow-list because it is not
    // reachable by normal apps; every call below is best-effort and guarded by try/catch.
    @SuppressLint("WrongConstant")
    fun expandNotificationShade() {
        Log.d("MainActivity", "🔥 expandNotificationShade() called")
        
        try {
            // Method 1: Try the standard StatusBarManager approach
            Log.d("MainActivity", "Trying StatusBarManager approach...")
            val statusContext =
                attributionContext("system")
            val statusBarManager = statusContext.getSystemService(Context.STATUS_BAR_SERVICE)
            val expandMethod = statusBarManager?.javaClass?.getMethod("expandNotificationsPanel")
            expandMethod?.invoke(statusBarManager)
            Log.d("MainActivity", "✅ StatusBarManager method succeeded")
            return
            
        } catch (e: Exception) {
            Log.w("MainActivity", "StatusBarManager method failed: ${e.message}")
        }
        
        try {
            // Method 2: Try legacy approach with different service name
            Log.d("MainActivity", "Trying legacy statusbar service approach...")
            val statusContext2 =
                attributionContext("system")
            val statusBarService = statusContext2.getSystemService(Context.STATUS_BAR_SERVICE)
            val expandMethod = statusBarService?.javaClass?.getMethod("expandNotificationsPanel")
            expandMethod?.invoke(statusBarService)
            Log.d("MainActivity", "✅ Legacy statusbar method succeeded")
            return
            
        } catch (e: Exception) {
            Log.w("MainActivity", "Legacy statusbar method failed: ${e.message}")
        }
        
        try {
            // Method 3: Try expanding settings panel instead
            Log.d("MainActivity", "Trying settings panel approach...")
            val statusContext3 =
                attributionContext("system")
            val statusBarManager = statusContext3.getSystemService(Context.STATUS_BAR_SERVICE)
            val expandMethod = statusBarManager?.javaClass?.getMethod("expandSettingsPanel")
            expandMethod?.invoke(statusBarManager)
            Log.d("MainActivity", "✅ Settings panel method succeeded")
            return
            
        } catch (e: Exception) {
            Log.w("MainActivity", "Settings panel method failed: ${e.message}")
        }
        
        try {
            // Method 4: Try to trigger via broadcast
            Log.d("MainActivity", "Trying broadcast approach...")
            val intent = Intent("android.intent.action.EXPAND_NOTIFICATIONS")
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            sendBroadcast(intent)
            Log.d("MainActivity", "✅ Broadcast sent")
            return
            
        } catch (e: Exception) {
            Log.w("MainActivity", "Broadcast approach failed: ${e.message}")
        }
        
        // Final fallback: Show a message
        Log.e("MainActivity", "❌ All notification shade expansion methods failed")
    }
    
    private fun launchWebSearch() {
        Log.d("MainActivity", "🔍 launchWebSearch() called")
        try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, "") // leave empty so the box is focused
                // Launch as separate task that can be dismissed with home gesture
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            }
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
                Log.d("MainActivity", "✅ Launched web search with focused search box")
                return
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to launch focused web search: ${e.message}")
        }
        
        // Fallback: try the existing Google Search method
        launchGoogleSearch()
    }

    fun launchSwipeRightApp() {
        if (launchDefaultApp(DefaultAppRole.SWIPE_RIGHT)) return
        Log.d("MainActivity", "No swipe right app to open")
        showNoDefaultAppNotification(DefaultAppRole.SWIPE_RIGHT)
    }

    private fun launchGoogleSearch() {
        Log.d("MainActivity", "🔍 launchGoogleSearch() called")
        try {
            // Method 1: Try to launch Google Search with focused search box
            val searchIntent = Intent(Intent.ACTION_SEARCH)
            searchIntent.setPackage("com.google.android.googlequicksearchbox")
            // Launch as separate task that can be properly dismissed
            searchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            startActivity(searchIntent)
            Log.d("MainActivity", "✅ Launched Google Search with focused search box")
            return
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to launch focused Google Search: ${e.message}")
        }

        try {
            // Method 1b: Try to launch Google Search app directly as fallback
            val googleSearchIntent = packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
            if (googleSearchIntent != null) {
                Log.d("MainActivity", "✅ Launching Google Search app")
                startActivity(googleSearchIntent)
                return
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to launch Google Search app: ${e.message}")
        }

        try {
            // Method 2: Try to launch search via intent
            val searchIntent = Intent(Intent.ACTION_SEARCH)
            searchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(searchIntent)
            Log.d("MainActivity", "✅ Launched search via ACTION_SEARCH")
            return
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to launch search via ACTION_SEARCH: ${e.message}")
        }
        
        try {
            // Method 3: Try to launch Google app (fallback)
            val googleAppIntent = packageManager.getLaunchIntentForPackage("com.google.android.gms")
            if (googleAppIntent != null) {
                Log.d("MainActivity", "✅ Launching Google app as fallback")
                startActivity(googleAppIntent)
                return
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to launch Google app: ${e.message}")
        }
        
        try {
            // Method 4: Launch web search as final fallback
            val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH)
            webSearchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(webSearchIntent)
            Log.d("MainActivity", "✅ Launched web search")
            return
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to launch web search: ${e.message}")
        }
        
        // Final fallback: Show a message
        Log.e("MainActivity", "❌ All Google Search launch methods failed")
        showNotification("Error", "Google Search app not available")
    }

    @Deprecated("Deprecated in Java")
    @Suppress("MissingSuperCall", "GestureBackNavigation")
    override fun onBackPressed() {
        // Custom back button behavior for home screen launcher
        when {
            // The default-apps wall owns back before anything else does, as above.
            defaultAppsGate != null -> {
                Log.d("MainActivity", "Back pressed (legacy): held by the default-apps wall")
            }
            desktopDestroyer?.onBackPressed() == true -> {
                Log.d("MainActivity", "Back pressed (legacy): handled by Desktop Destroyer")
            }
            wmpAppInstance?.onBackPressed() == true -> {
                Log.d("MainActivity", "Back pressed: Media Player left the full screen")
            }
            isStartMenuVisible -> {
                // If start menu is open, close it
                Log.d("MainActivity", "Back pressed: closing start menu")
                hideStartMenu()
            }
            floatingWindowManager.getFrontWindow() != null -> {
                val frontWindow = floatingWindowManager.getFrontWindow()

                // Check if front window is Internet Explorer with navigation history
                val ieApp = frontWindow?.internetExplorerApp as? InternetExplorerApp
                if (ieApp != null && ieApp.canNavigateBack()) {
                    // Navigate back in browser history
                    Log.d("MainActivity", "Back pressed: navigating back in IE")
                    ieApp.navigateBack()
                } else {
                    // Check if front window is My Computer with navigation history
                    val mcApp = frontWindow?.myComputerApp as? rocks.gorjan.gokixp.apps.explorer.MyComputerApp
                    if (mcApp != null && mcApp.canNavigateBack()) {
                        // Navigate back in folder history
                        Log.d("MainActivity", "Back pressed: navigating back in My Computer")
                        mcApp.navigateBackPublic()
                    } else {
                        // Close the front-most window
                        Log.d("MainActivity", "Back pressed: closing front window")
                        floatingWindowManager.closeFrontWindow()
                    }
                }
            }
            else -> {
                // If start menu is closed, do nothing (don't call super.onBackPressed())
                // This prevents the home screen from closing/restarting
                Log.d("MainActivity", "Back pressed: ignored (home screen)")
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Stop periodic app checking when paused
        stopPeriodicAppChecking()

        // Stop screensaver timer when app loses focus
        if (::screensaverManager.isInitialized) {
            screensaverManager.stopInactivityTimer()
        }

        // Stop jingle bells music when app loses focus
        stopJingleBellsMusic()

        // Pause snowfall and save state
        snowfallManager?.pause()
        taskbarCarsManager?.pause()

        // Desktop Destroyer stops its timer and its sounds while we're away
        desktopDestroyer?.pause()

        // Stop sliding the wallpaper while backgrounded (restarts on return via reloadWallpaperBitmap)
        wallpaperSlideRunnable?.let { getWallpaperImageView()?.removeCallbacks(it) }
        wallpaperSlideRunnable = null

        // Hide safe to turn off splash if visible
        val safeToTurnOffSplash = findViewById<ImageView>(R.id.safe_to_turn_off_splash)
        safeToTurnOffSplash?.visibility = View.GONE

        // Clear non-essential caches to free memory when app goes to background
        clearNonEssentialCaches()
    }

    override fun onResume() {
        super.onResume()
        refreshWeatherIfNeeded()
        desktopDestroyer?.resume()

        // Section 2.3, last row: with the folder closed, the Briefcase catches up when the
        // launcher comes back, and no more often than that. Storage permission may also have
        // been granted while we were away, which is what decides where the folder lives.
        briefcase.store.forgetFolder()
        briefcase.syncOnResume()

        // Check for new apps when resuming and start periodic checking
        checkForNewApps()
        // Apps a restore was waiting on that were installed while we were away
        AppRestore.reconcilePending(this).takeIf { it.isNotEmpty() }?.let { onRestoredAppsArrived(it) }
        // And for what the check above cannot see: an uninstall and an install between two
        // resumes leave the app count exactly as it was.
        tidyDesktopIcons()
        startPeriodicAppChecking()

        // Pick up the saved screensaver again, in case it was changed while we were away (by
        // another launcher instance, or a restored backup), then restart the timer with it
        if (::screensaverManager.isInitialized) {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            screensaverManager.setCustomVideoUri(savedScreensaverVideoUri())
            screensaverManager.setSelectedScreensaver(savedScreensaverId())
            screensaverManager.setInactivityTimeout(
                prefs.safeGetInt(KEY_SCREENSAVER_TIMEOUT, DEFAULT_SCREENSAVER_TIMEOUT)
                    .coerceIn(SCREENSAVER_TIMEOUT_RANGE)
            )
            screensaverManager.resetInactivityTimer()
        }

        // Resume snowfall animation
        snowfallManager?.resume()
        taskbarCarsManager?.resume()

        // Resume the wallpaper slide from where it stopped. Covered here (not just onStart) so it
        // also restarts when the activity stays visible (e.g. tapping Home while already on the
        // launcher), where onStop/onStart don't fire.
        startWallpaperSlideIfEnabled()

        // Update permission error visibility when returning from settings
        updateEmailPermissionError?.invoke()
        updateNotificationDotsPermissionError?.invoke()
        wmpAppInstance?.loadVideosIfPermitted()

        // Last, because it covers everything above it: the launcher cannot be used while
        // it is the phone's phone or messaging app, which no program here can answer. Here
        // rather than in onCreate so that coming back from Android's default-apps screen
        // takes the wall down again, however the user left it.
        enforceDefaultAppRoles()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)

        val newOrientation = getCurrentOrientation()
        Log.d("MainActivity", "Configuration changed to: $newOrientation")

        // The wallpaper and any open floating windows re-fit themselves via OnLayoutChangeListeners
        // (see applyWallpaperDrawable and WindowsDialog.setupDialogLayout) once their views are
        // re-laid-out for the new size, so neither needs handling here.

        // Post to ensure container has updated dimensions
        desktopContainer.post {
            // Position icons based on grid indices for new orientation
            positionIconsFromGridIndices()

            // Reflow any icons without position in new orientation
            reflowIconsWithoutPosition()

            // Save after reflow
            saveDesktopIcons()

            // Force refresh to show new positions
            desktopContainer.postDelayed({
                refreshDesktopIcons()
            }, 100)
        }
    }

    override fun onStop() {
        super.onStop()
        // Nothing on screen to put a dot on. The refresh walks every desktop icon twice a
        // second, which is work done behind whatever the user actually opened. It is
        // started again in onStart, and its first run is immediate, so coming back finds
        // the dots current.
        stopNotificationMonitoring()

        // With singleTask launch mode and proper manifest settings,
        // the system should handle home screen behavior correctly

        // Stop screensaver timer when app is fully stopped
        if (::screensaverManager.isInitialized) {
            screensaverManager.stopInactivityTimer()
        }

        // Release wallpaper bitmap to save memory when fully backgrounded
        releaseWallpaperBitmap()

        // Widgets don't need updating while nobody can see them
        if (::desktopWidgetManager.isInitialized) {
            desktopWidgetManager.stopListening()
            desktopWidgetManager.exitEditMode()
        }
    }

    override fun onRestart() {
        super.onRestart()
    }

    override fun onStart() {
        super.onStart()
        Log.d("MainActivity", "onStart called")

        // Reload wallpaper when app comes back to foreground
        reloadWallpaperBitmap()

        // And pick the dots back up - see onStop, which puts them down.
        startNotificationMonitoring()

        // Widgets catch up on whatever their apps sent while we were away
        if (::desktopWidgetManager.isInitialized) desktopWidgetManager.startListening()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        Log.d("MainActivity", "onNewIntent called with action: ${intent?.action}, categories: ${intent?.categories}")
        
        // Handle home intent when we're already the active launcher
        if (intent?.action == Intent.ACTION_MAIN &&
            intent.hasCategory(Intent.CATEGORY_HOME)) {
            Log.d("MainActivity", "Home intent received - ensuring we stay visible")
            // We're already the home screen, just ensure we're in the right state
            if (isStartMenuVisible) {
                hideStartMenu()
            } else if (hasWindowFocus() && currentDesktopPage != 0) {
                // Home while already home: back to the first desktop, as other launchers do
                goToDesktopPage(0)
            }
        }
        
        // Update intent for activity
        setIntent(intent)

        // Handle what was shared into the launcher while it's already running (the common path)
        if (!handleSharedFileIntent(intent)) handleSharedUrlIntent(intent)
        handleWinampSkinIntent(intent)

    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(clockRunnable)
        stopNotificationMonitoring()
        // An hour-long timer that nothing cancelled: it held the activity for as long as it
        // had left to run.
        stopAutoSync()

        // Release Plus! 95 click sound MediaPlayer
        plus95ClickPlayer?.release()
        plus95ClickPlayer = null
        plus95ClickPlayerKey = null

        // Stop update checker
        stopUpdateChecker()

        privateSpaceReceiver?.let { receiver ->
            try {
                unregisterReceiver(receiver)
            } catch (e: IllegalArgumentException) {
                Log.w("MainActivity", "Private space receiver was not registered")
            }
        }
        privateSpaceReceiver = null

        // Unregister charging receiver
        chargingReceiver?.let { receiver ->
            try {
                unregisterReceiver(receiver)
                Log.d("MainActivity", "Charging receiver unregistered")
            } catch (e: IllegalArgumentException) {
                Log.w("MainActivity", "Charging receiver was not registered")
            }
        }

        // Clean up floating windows
        if (::floatingWindowManager.isInitialized) {
            floatingWindowManager.removeAllWindows()
        }

        // Clean up weather updates
        weatherUpdateRunnable?.let { runnable ->
            handler.removeCallbacks(runnable)
        }

        // Clean up screensaver
        if (::screensaverManager.isInitialized) {
            screensaverManager.onDestroy()
            Log.d("MainActivity", "Screensaver cleaned up")
        }

        // Clean up Clippy and speech bubble
        if (::agentView.isInitialized) {
            agentView.destroy()
            Log.d("MainActivity", "Clippy cleaned up")
        }

        // Clean up Quick Glance widget
        if (::quickGlanceWidget.isInitialized) {
            quickGlanceWidget.destroy()
            Log.d("MainActivity", "Quick Glance widget cleaned up")
        }

        // Clean up Christmas lights
        cleanupChristmasLights()
        cleanupTaskbarCars()

        // Clean up SoundPool
        if (::soundPool.isInitialized) {
            soundPool.release()
            Log.d("MainActivity", "SoundPool released")
        }

        // Clean up app install receiver listener - ours only, so a recreate that has
        // already registered the incoming activity is not unregistered by the outgoing one.
        AppInstallReceiver.clearListener(this)

        // Stop app checking
        stopPeriodicAppChecking()

        // Only if it is still ours. A theme switch recreates the activity, and the order
        // is not guaranteed to be the tidy one: where the incoming activity has already
        // announced itself, the outgoing one clearing this unconditionally left it null,
        // and NotificationListenerService.notifyMainActivity found nothing to notify - so
        // notification dots stopped updating until the next recreate.
        if (instance === this) instance = null

        // The app list goes; the icons stay. This runs on every theme switch, and throwing
        // away a cache the very next activity is about to rebuild is the work it was put
        // there to avoid. Actual memory pressure still empties it - see onLowMemory.
        cachedAppList = null
    }

    /**
     * Called when the system is running low on memory
     */
    @Deprecated("Deprecated in Java")
    override fun onLowMemory() {
        super.onLowMemory()
        Log.w("MainActivity", "onLowMemory called - clearing caches aggressively")
        clearAllBitmapCaches()
    }

    /**
     * Called when the system wants the application to trim memory
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        Log.d("MainActivity", "onTrimMemory called with level: $level")

        when (level) {
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                // App is running but system is critically low on memory
                clearAllBitmapCaches()
            }
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                // App is running but system is low on memory
                clearNonEssentialCaches()
            }
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> {
                // App is running but system wants to reclaim memory
                iconBitmapCache.trimToSize(iconBitmapCache.maxSize() / 2)
            }
            ComponentCallbacks2.TRIM_MEMORY_BACKGROUND,
            ComponentCallbacks2.TRIM_MEMORY_MODERATE,
            ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                // App is in background - can be more aggressive
                clearAllBitmapCaches()
            }
            ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                // UI is hidden - good time to release memory
                clearNonEssentialCaches()
            }
        }
    }

    /**
     * Clear all bitmap caches aggressively
     */
    private fun clearAllBitmapCaches() {
        val initialSize = iconBitmapCache.size()
        iconBitmapCache.evictAll()
        Log.d("MainActivity", "Cleared icon bitmap cache (was $initialSize items)")

        // Clear cached app list
        cachedAppList = null
        Log.d("MainActivity", "Cleared cached app list")
    }

    /**
     * Clear non-essential caches while keeping visible items
     */
    private fun clearNonEssentialCaches() {
        // Trim icon cache to 25% of max size
        val targetSize = iconBitmapCache.maxSize() / 4
        iconBitmapCache.trimToSize(targetSize)

        // Clear cached app list (will reload when needed)
        cachedAppList = null
    }

    // Weather-related functions
    private var weatherUpdateRunnable: Runnable? = null
    
    private fun setupWeatherUpdates() {
        // Set up weather temperature text interactions
        val weatherTemp = findViewById<TextView>(R.id.weather_temp)

        // Tap to handle weather permissions or open weather app
        weatherTemp?.setOnClickListener {
            handleWeatherTempTap()
        }

        // Long press to toggle temperature unit
        weatherTemp?.setOnLongClickListener {
            toggleWeatherUnit()
            updateWeatherTemperature()
            true
        }

        // Initialize weather updates
        updateWeatherTemperature()


        // Schedule hourly weather updates
        scheduleWeatherUpdates()
    }

    private fun initializeAqiDisplay() {
        // The taskbar AQI indicator is opt-in (Settings > "Show air quality").
        val aqiContainer = findViewById<LinearLayout>(R.id.aqi_container)
        if (!isShowAqiEnabled()) {
            aqiContainer?.visibility = View.GONE
            return
        }
        aqiContainer?.visibility = View.VISIBLE

        // Display cached AQI if available (click handlers are in initializeTaskbarElements)
        val cachedAqi = getCachedAqi()
        if (cachedAqi != null && isAqiDataFresh(90)) {
            updateAqiDisplay(cachedAqi)
        } else {
            // Nothing recent to show (a new phone, or no location yet): say so, as the
            // weather does, rather than leave an empty box. A fetch fills it in.
            findViewById<TextView>(R.id.aqi_text)?.apply {
                text = "?"
                background = null
                setTextColor(if (themeManager.isClassicTheme()) Color.BLACK else Color.WHITE)
            }
            if (hasLocationPermission()) refreshAqiData()
        }
    }

    private fun handleAqiTap() {
        if (!hasLocationPermission()) {
            requestLocationPermission()
            return
        }
        val aqiAppPackage = "com.gorjan.airquality"
        try {
            val intent = packageManager.getLaunchIntentForPackage(aqiAppPackage)
            if (intent != null) {
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                startActivity(intent)
                Log.d("MainActivity", "Launched AQI app: $aqiAppPackage")
            } else {
                // App not installed, open Play Store
                openPlayStoreForAqiApp(aqiAppPackage)
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error launching AQI app", e)
            openPlayStoreForAqiApp(aqiAppPackage)
        }
    }

    private fun openPlayStoreForAqiApp(packageName: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$packageName"))
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
        } catch (e: Exception) {
            // Play Store not available, open in browser
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
        }
    }

    private fun refreshAqiData() {
        Log.d("MainActivity", "Refreshing AQI data with fresh GPS location...")
        val locationContext = attributionContext("aqi")
        val locationManager = locationContext.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager

        try {
            if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {

                val locationListener = object : android.location.LocationListener {
                    override fun onLocationChanged(location: android.location.Location) {
                        Log.d("MainActivity", "Got fresh location for AQI: ${location.latitude}, ${location.longitude}")
                        fetchAqiData(location.latitude, location.longitude)
                        locationManager.removeUpdates(this)
                    }
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }

                // Request fresh GPS location first, fall back to network
                if (locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                    Log.d("MainActivity", "Requesting fresh GPS location for AQI...")
                    locationManager.requestLocationUpdates(
                        android.location.LocationManager.GPS_PROVIDER,
                        0, 0f, locationListener)
                } else if (locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
                    Log.d("MainActivity", "GPS not available, using network location for AQI...")
                    locationManager.requestLocationUpdates(
                        android.location.LocationManager.NETWORK_PROVIDER,
                        0, 0f, locationListener)
                } else {
                    Log.w("MainActivity", "No location provider available for AQI refresh")
                }

                // Timeout after 15 seconds - fall back to cached location
                handler.postDelayed({
                    locationManager.removeUpdates(locationListener)
                    // Try cached location as fallback
                    var cachedLocation: android.location.Location? = null
                    if (locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                        cachedLocation = locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                    }
                    if (cachedLocation == null && locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
                        cachedLocation = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                    }
                    if (cachedLocation != null) {
                        Log.d("MainActivity", "GPS timeout, using cached location for AQI")
                        fetchAqiData(cachedLocation.latitude, cachedLocation.longitude)
                    }
                }, 15000)
            }
        } catch (e: SecurityException) {
            Log.e("MainActivity", "Location permission denied for AQI refresh", e)
        }
    }
    
    private fun scheduleWeatherUpdates() {
        weatherUpdateRunnable = object : Runnable {
            override fun run() {
                // Update weather every hour (3600000 ms)
                updateWeatherTemperature()
                handler.postDelayed(this, 3600000) // 1 hour
            }
        }
        weatherUpdateRunnable?.let { runnable ->
            handler.postDelayed(runnable, 3600000) // First update after 1 hour
        }
    }
    
    private fun handleWeatherTempTap() {
        // A "?" because there is no location yet: the tap is how to give it
        if (!hasLocationPermission()) {
            requestLocationPermission()
            return
        }
        Log.d("MainActivity", "🌤️ Weather temp tapped - checking for a default weather app")
        if (launchDefaultApp(DefaultAppRole.WEATHER)) return
        // None chosen, or the one that was is gone: Google's, if this phone has it. Asked
        // first, so a phone without it isn't put through a location prompt for nothing
        if (packageManager.getLaunchIntentForPackage("com.google.android.apps.weather") == null) {
            showNoDefaultAppNotification(DefaultAppRole.WEATHER)
            return
        }
        launchDefaultWeatherApp()
    }

    private fun launchDefaultWeatherApp() {
        Log.d("MainActivity", "🌤️ Launching default weather app - checking permissions")

        // Check if location permissions are granted
        val hasFineLocation = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (hasFineLocation || hasCoarseLocation) {
            // Permission granted - open weather app
            Log.d("MainActivity", "✅ Location permission granted - launching Google weather app")
            launchGoogleWeatherApp()
        } else {
            // No permission - check if we should show rationale or request permission
            val shouldShowRationaleFine = shouldShowRequestPermissionRationale(android.Manifest.permission.ACCESS_FINE_LOCATION)
            val shouldShowRationaleCoarse = shouldShowRequestPermissionRationale(android.Manifest.permission.ACCESS_COARSE_LOCATION)
            
            if (shouldShowRationaleFine || shouldShowRationaleCoarse) {
                // User previously denied permission - open app settings
                Log.d("MainActivity", "❌ Permission previously denied - opening app settings")
                openAppSettings()
            } else {
                // First time asking for permission - request it
                Log.d("MainActivity", "❓ First time requesting location permission")
                requestPermissions(
                    arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION),
                    LOCATION_PERMISSION_REQUEST_CODE
                )
            }
        }
    }
    
    private fun openAppSettings() {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            intent.data = "package:$packageName".toUri()
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            Log.d("MainActivity", "✅ Opened app settings")
        } catch (e: Exception) {
            Log.e("MainActivity", "❌ Failed to open app settings: ${e.message}")
            // Fallback: show a toast message
            showNotification("Permission Missing", "Please enable location permission in Settings")
        }
    }
    
    private fun launchGoogleWeatherApp() {
        Log.d("MainActivity", "🌤️ launchGoogleWeatherApp() called")
        val weatherIntent = packageManager.getLaunchIntentForPackage("com.google.android.apps.weather")
        if (weatherIntent != null && startIfResolvable(weatherIntent)) return

        // Not a Play Store page for it: a phone without Google's apps may not have the
        // Play Store either, and the user may well want some other weather app anyway
        Log.w("MainActivity", "Google weather app not found")
        showNoDefaultAppNotification(DefaultAppRole.WEATHER)
    }

    private fun handleWeatherTempRefresh() {
        Log.d("MainActivity", "🔄 Weather refresh requested via long press")
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) 
            != PackageManager.PERMISSION_GRANTED) {
            // Request permission
            requestPermissions(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION), 
                LOCATION_PERMISSION_REQUEST_CODE)
        } else if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) 
            != PackageManager.PERMISSION_GRANTED) {
            // Request coarse location as backup
            requestPermissions(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION), 
                LOCATION_PERMISSION_REQUEST_CODE)
        } else {
            // Permission already granted, fetch weather
            fetchLocationAndWeather()
        }
    }
    
    private fun updateWeatherTemperature() {
        val weatherTemp = findViewById<TextView>(R.id.weather_temp)
        
        // Check for location permissions
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) 
            != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) 
            != PackageManager.PERMISSION_GRANTED) {
            Log.d("MainActivity", "No location permission - showing '?'")
            weatherTemp?.text = "?"
            return
        }
        
        // Check network availability
        if (!isNetworkAvailable()) {
            Log.d("MainActivity", "No network connection - trying to use cached data")
            // Try to use cached data
            val cachedData = getCachedWeatherJson()
            if (cachedData != null) {
                try {
                    val currentWeather = cachedData.getJSONObject("current")
                    val temperature = currentWeather.getDouble("temperature_2m")
                    val roundedTemp = kotlin.math.round(temperature).toInt()
                    val unitTemp = getWeatherUnit()
                    weatherTemp?.text = "$roundedTemp°$unitTemp"
                    Log.d("MainActivity", "Using cached weather data: $roundedTemp°")
                    return
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error parsing cached weather data", e)
                }
            }
            weatherTemp?.text = "?"
            return
        }
        
        // Permission granted and network available, fetch weather
        fetchLocationAndWeather()
    }
    
    private fun fetchLocationAndWeather() {
        val weatherTemp = findViewById<TextView>(R.id.weather_temp)
        weatherTemp?.text = "..."
        
        val locationContext =
            attributionContext("weather")
        val locationManager = locationContext.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        
        try {
            if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) 
                == PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) 
                == PackageManager.PERMISSION_GRANTED) {
                
                // First try to get last known location (fast, no GPS ping)
                var lastKnownLocation: android.location.Location? = null
                
                // Check GPS provider first
                if (locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                    lastKnownLocation = locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                }
                
                // Fallback to network provider
                if (lastKnownLocation == null && locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
                    lastKnownLocation = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                }
                
                // If we have a cached location, use it immediately
                if (lastKnownLocation != null) {
                    fetchWeatherData(lastKnownLocation.latitude, lastKnownLocation.longitude)
                    return
                }
                
                // Only if no cached location is available, request fresh location
                val locationListener = object : android.location.LocationListener {
                    override fun onLocationChanged(location: android.location.Location) {
                        fetchWeatherData(location.latitude, location.longitude)
                        locationManager.removeUpdates(this)
                    }
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                
                // Request fresh location as fallback
                if (locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
                    // Prefer network provider for speed
                    locationManager.requestLocationUpdates(
                        android.location.LocationManager.NETWORK_PROVIDER, 
                        0, 0f, locationListener)
                } else if (locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        android.location.LocationManager.GPS_PROVIDER, 
                        0, 0f, locationListener)
                }
                
                // Shorter timeout since we're only using this as fallback
                handler.postDelayed({
                    locationManager.removeUpdates(locationListener)
                    weatherTemp?.text = "?"
                }, 10000) // Reduced to 10 seconds
            }
        } catch (e: SecurityException) {
            weatherTemp?.text = "?"
        }
    }
    
    private fun fetchWeatherData(latitude: Double, longitude: Double) {
        Thread {
            val maxRetries = 3
            var lastError: Exception? = null
            
            for (attempt in 0 until maxRetries) {
                try {
                    Log.d("MainActivity", "Weather fetch attempt ${attempt + 1}/$maxRetries")
                    
                    val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code&timezone=auto"
                    val connection = URL(url).openConnection() as HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 10000 + (attempt * 2000) // Increase timeout with retries
                    connection.readTimeout = 10000 + (attempt * 2000)
                    
                    val responseCode = connection.responseCode
                    Log.d("MainActivity", "Weather API response code: $responseCode")
                    
                    if (responseCode == 200) {
                        val response = connection.inputStream.bufferedReader().use { it.readText() }
                        
                        // Parse JSON response properly
                        try {
                            val jsonObject = org.json.JSONObject(response)
                            val currentWeather = jsonObject.getJSONObject("current")
                            val temperature = currentWeather.getDouble("temperature_2m")

                            // Save weather data to SharedPreferences for other components
                            saveWeatherData(response)

                            runOnUiThread {
                                val weatherTemp = findViewById<TextView>(R.id.weather_temp)
                                val formattedTemp = formatTemperature(temperature)
                                weatherTemp?.text = formattedTemp
                                Log.d("MainActivity", "Weather updated successfully: $formattedTemp")

                                // Notify QuickGlanceWidget to refresh its weather display
                                if (::quickGlanceWidget.isInitialized) {
                                    quickGlanceWidget.refreshData()
                                }
                            }
                            // Also fetch AQI data
                            fetchAqiData(latitude, longitude)
                            return@Thread // Success - exit retry loop
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Error parsing weather JSON on attempt ${attempt + 1}", e)
                            lastError = e
                        }
                    } else {
                        val errorMessage = "HTTP error $responseCode on attempt ${attempt + 1}"
                        Log.e("MainActivity", errorMessage)
                        lastError = Exception(errorMessage)
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "Network error on attempt ${attempt + 1}: ${e.message}", e)
                    lastError = e
                }
                
                // Wait before retrying (exponential backoff)
                if (attempt < maxRetries - 1) {
                    val delayMs = (1000 * (attempt + 1) * (attempt + 1)).toLong() // 1s, 4s, 9s
                    Log.d("MainActivity", "Waiting ${delayMs}ms before retry...")
                    try {
                        Thread.sleep(delayMs)
                    } catch (e: InterruptedException) {
                        Log.d("MainActivity", "Retry sleep interrupted")
                        break
                    }
                }
            }
            
            // All retries failed - try to use cached data or show error
            Log.e("MainActivity", "All weather fetch attempts failed. Last error: ${lastError?.message}")
            runOnUiThread {
                handleWeatherFetchFailure()
            }
        }.start()
    }
    
    private fun handleWeatherFetchFailure() {
        val weatherTemp = findViewById<TextView>(R.id.weather_temp)
        
        // Try to use cached data as fallback
        val cachedData = getCachedWeatherJson()
        if (cachedData != null) {
            try {
                val currentWeather = cachedData.getJSONObject("current")
                val temperature = currentWeather.getDouble("temperature_2m")
                val formattedTemp = formatTemperature(temperature)
                weatherTemp?.text = formattedTemp
                Log.d("MainActivity", "Using cached weather as fallback: $formattedTemp")
                return
            } catch (e: Exception) {
                Log.e("MainActivity", "Error parsing cached weather fallback", e)
            }
        }
        
        // No cached data available - show error
        weatherTemp?.text = "?"
        Log.d("MainActivity", "No cached weather available - showing '?'")
    }
    
    // Weather data caching methods
    private fun saveWeatherData(weatherResponse: String) {
        try {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            prefs.edit().apply {
                putString(KEY_WEATHER_DATA, weatherResponse)
                putLong(KEY_WEATHER_TIMESTAMP, System.currentTimeMillis())
                apply()
            }
            Log.d("MainActivity", "Weather data saved to SharedPreferences")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error saving weather data", e)
        }
    }
    
    private fun getCachedWeatherData(): String? {
        return try {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            prefs.getString(KEY_WEATHER_DATA, null)
        } catch (e: Exception) {
            Log.e("MainActivity", "Error retrieving cached weather data", e)
            null
        }
    }
    
    private fun getCachedWeatherTimestamp(): Long {
        return try {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            prefs.getSafeLong(KEY_WEATHER_TIMESTAMP, 0L)
        } catch (e: Exception) {
            Log.e("MainActivity", "Error retrieving weather timestamp", e)
            0L
        }
    }
    
    fun isWeatherDataFresh(maxAgeMinutes: Int = 30): Boolean {
        val timestamp = getCachedWeatherTimestamp()
        if (timestamp == 0L) return false

        val ageMinutes = (System.currentTimeMillis() - timestamp) / (1000 * 60)
        return ageMinutes < maxAgeMinutes
    }

    // Temperature unit preference methods
    private fun getWeatherUnit(): String {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getString(KEY_WEATHER_UNIT, "C") ?: "C"
    }

    private fun setWeatherUnit(unit: String) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit { putString(KEY_WEATHER_UNIT, unit) }
        Log.d("MainActivity", "Weather unit changed to: $unit")
    }

    private fun toggleWeatherUnit() {
        val currentUnit = getWeatherUnit()
        val newUnit = if (currentUnit == "C") "F" else "C"
        setWeatherUnit(newUnit)
    }

    private fun convertTemperature(tempCelsius: Double): Int {
        return when (getWeatherUnit()) {
            "F" -> kotlin.math.round((tempCelsius * 9.0 / 5.0) + 32.0).toInt()
            else -> kotlin.math.round(tempCelsius).toInt()
        }
    }

    private fun formatTemperature(tempCelsius: Double): String {
        val temp = convertTemperature(tempCelsius)
        var unit = getWeatherUnit()
        return "$temp°$unit"
    }

    // Public method for QuickGlance widget to format temperature with unit
    fun formatTemperatureForWidget(tempCelsius: Double): String {
        return formatTemperature(tempCelsius)
    }

    private fun refreshWeatherIfNeeded() {
        val weatherTemp = findViewById<TextView>(R.id.weather_temp)
        val currentText = weatherTemp?.text?.toString() ?: "?"
        
        // Always try to refresh if showing "?" or cached data is old
        if (currentText == "?" || currentText == "..." || isCachedWeatherDataOld()) {
            Log.d("MainActivity", "Weather refresh needed - current: $currentText")
            updateWeatherTemperature()
        } else {
            Log.d("MainActivity", "Weather refresh not needed - current: $currentText")
        }
    }
    
    private fun isCachedWeatherDataOld(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val timestamp = prefs.getSafeLong(KEY_WEATHER_TIMESTAMP, 0L)
        val currentTime = System.currentTimeMillis()
        val thirtyMinutesAgo = currentTime - (30 * 60 * 1000) // 30 minutes
        return timestamp < thirtyMinutesAgo
    }
    
    // Helper method to get parsed weather data
    fun getCachedWeatherJson(): org.json.JSONObject? {
        return try {
            val weatherData = getCachedWeatherData()
            if (weatherData != null) {
                org.json.JSONObject(weatherData)
            } else null
        } catch (e: Exception) {
            Log.e("MainActivity", "Error parsing cached weather JSON", e)
            null
        }
    }

    // AQI (Air Quality Index) methods
    private fun fetchAqiData(latitude: Double, longitude: Double) {
        // Don't hit the AirCare API at all when the indicator is disabled.
        if (!isShowAqiEnabled()) return
        Thread {
            try {
                val url = "https://getaircare.com/api/v4/api.php?requestType=point&lat=$latitude&lng=$longitude"
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 10000
                connection.readTimeout = 10000

                val responseCode = connection.responseCode
                if (responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    val jsonObject = org.json.JSONObject(response)
                    val measurements = jsonObject.getJSONArray("measurements")

                    // Find pid: 7 (EU AQI)
                    var aqiValue: Int? = null
                    for (i in 0 until measurements.length()) {
                        val measurement = measurements.getJSONObject(i)
                        if (measurement.getInt("pid") == 7) {
                            aqiValue = measurement.getInt("val")
                            break
                        }
                    }

                    if (aqiValue != null) {
                        saveAqiData(aqiValue)
                        runOnUiThread {
                            updateAqiDisplay(aqiValue)
                            // Notify QuickGlanceWidget to refresh
                            if (::quickGlanceWidget.isInitialized) {
                                quickGlanceWidget.refreshData()
                            }
                        }
                        Log.d("MainActivity", "AQI updated successfully: $aqiValue")
                    }
                } else {
                    Log.e("MainActivity", "AQI API error: $responseCode")
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error fetching AQI data", e)
            }
        }.start()
    }

    private fun saveAqiData(aqi: Int) {
        try {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            prefs.edit().apply {
                putInt(KEY_AQI_DATA, aqi)
                putLong(KEY_AQI_TIMESTAMP, System.currentTimeMillis())
                apply()
            }
            Log.d("MainActivity", "AQI data saved: $aqi")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error saving AQI data", e)
        }
    }

    fun getCachedAqi(): Int? {
        return try {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            val aqi = prefs.getSafeInt(KEY_AQI_DATA, -1)
            if (aqi >= 0) aqi else null
        } catch (e: Exception) {
            Log.e("MainActivity", "Error retrieving cached AQI", e)
            null
        }
    }

    fun isAqiDataFresh(maxAgeMinutes: Int = 60): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val timestamp = prefs.getSafeLong(KEY_AQI_TIMESTAMP, 0L)
        if (timestamp == 0L) return false

        val ageMinutes = (System.currentTimeMillis() - timestamp) / (1000 * 60)
        return ageMinutes < maxAgeMinutes
    }

    private fun updateAqiDisplay(aqi: Int) {
        val aqiContainer = findViewById<LinearLayout>(R.id.aqi_container)
        val aqiText = findViewById<TextView>(R.id.aqi_text)

        // Respect the opt-in setting: never surface AQI when it's disabled.
        if (!isShowAqiEnabled()) {
            aqiContainer?.visibility = View.GONE
            return
        }

        aqiContainer?.visibility = View.VISIBLE
        aqiText?.text = aqi.toString()

        // Get underline color based on AQI value
        val underlineColor = when {
            aqi <= 26 -> "#4CAF50".toColorInt() // Green
            aqi <= 33 -> "#FFEB3B".toColorInt() // Yellow
            aqi <= 66 -> "#FF9800".toColorInt() // Orange
            aqi <= 100 -> "#F44336".toColorInt() // Red
            else -> "#9C27B0".toColorInt() // Purple
        }

        // Clear container background
        aqiContainer?.setBackgroundColor(Color.TRANSPARENT)

        // Set text color based on theme (black for Classic/98, white for XP/Vista)
        val textColor = if (themeManager.isClassicTheme()) Color.BLACK else Color.WHITE
        aqiText?.setTextColor(textColor)

        // Create 2px colored underline as background drawable, offset 2px down
        aqiText?.let { textView ->
            val density = resources.displayMetrics.density
            val underlineHeight = (2 * density).toInt()
            val underlineOffset = (2 * density).toInt()
            val underlineDrawable = GradientDrawable().apply {
                setColor(underlineColor)
            }
            val layerDrawable = LayerDrawable(arrayOf(underlineDrawable)).apply {
                setLayerGravity(0, Gravity.BOTTOM)
                setLayerHeight(0, underlineHeight)
                setLayerInsetBottom(0, -underlineOffset)
            }
            textView.background = layerDrawable
        }
        aqiContainer?.clipToPadding = false
        aqiContainer?.clipChildren = false
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager

            // Check if we have the required permission
            // For API 23+, use the modern approach
            val network = connectivityManager.activeNetwork ?: return false
            val networkCapabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            networkCapabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
            networkCapabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
        } catch (e: SecurityException) {
            // Handle case where ACCESS_NETWORK_STATE permission is missing
            Log.w("MainActivity", "ACCESS_NETWORK_STATE permission not granted, assuming network is available", e)
            true // Default to assuming network is available
        } catch (e: Exception) {
            // Handle any other unexpected exceptions
            Log.e("MainActivity", "Unexpected error checking network availability, assuming network is available", e)
            true // Default to assuming network is available
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        
        when (requestCode) {
            // Fine or only approximate, either is enough for the weather
            STARTUP_PERMISSIONS_REQUEST_CODE -> if (hasLocationPermission()) fetchLocationAndWeather()

            LOCATION_PERMISSION_REQUEST_CODE -> if (hasLocationPermission()) {
                // Permission granted, fetch weather
                fetchLocationAndWeather()
            } else {
                // Permission denied, show settings or keep question mark
                val weatherTemp = findViewById<TextView>(R.id.weather_temp)
                weatherTemp?.text = "?"

                // Handle location permission rationale
                if (shouldShowRequestPermissionRationale(android.Manifest.permission.ACCESS_FINE_LOCATION)) {
                    // User denied but didn't check "don't ask again"
                } else {
                    // User denied and checked "don't ask again", open settings
                    try {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        intent.data = Uri.fromParts("package", packageName, null)
                        startActivity(intent)
                    } catch (e: Exception) {
                        // Couldn't open settings
                    }
                }
            }
            
            CALENDAR_PERMISSION_REQUEST_CODE -> if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("MainActivity", "Calendar permission granted")

                // Notify Quick Glance widget about permission grant
                if (::quickGlanceWidget.isInitialized) {
                    handler.postDelayed({
                        quickGlanceWidget.handleCalendarPermissionGranted()
                        Log.d("MainActivity", "Quick Glance widget notified of permission grant")
                    }, 500) // Small delay to ensure permission is fully processed
                }
            } else {
                Log.d("MainActivity", "Calendar permission denied")
                showNotification("Permission Needed", "Calendar permission required for event display")
            }

            AUDIO_PERMISSION_REQUEST_CODE -> if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("Winamp", "Audio permission granted")

                // Load music tracks if Winamp is open
                winampAppInstance?.loadMusicTracks()
            } else {
                Log.d("Winamp", "Audio permission denied")
                showNotification("Permission Needed", "Storage permission required to access music files")
            }

            VIDEO_PERMISSION_REQUEST_CODE -> if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("WMP", "Video permission granted")

                // Load videos if WMP is open
                wmpAppInstance?.loadVideosIfPermitted()
            } else {
                Log.d("WMP", "Video permission denied")
                // Once Android has stopped showing its dialog, only the settings page can grant it
                showNotification(
                    title = "Permission Missing",
                    description = "Windows Media Player needs the storage permission, tap here to grant it.",
                    onTap = {
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(Uri.fromParts("package", packageName, null))
                        )
                    }
                )
            }

            NOTIFICATION_PERMISSION_REQUEST_CODE -> if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("MainActivity", "Notification permission granted")
            } else {
                Log.d("MainActivity", "Notification permission denied")
                // Don't show a toast for notification denial as it's optional
            }
        }
    }
    
    // Notification monitoring functionality
    fun updateNotificationDots() {
        handler.post {
            try {
                // Check if notification dots are enabled in settings
                val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                val showNotificationDots = prefs.getBoolean(KEY_SHOW_NOTIFICATION_DOTS, true)

                desktopIconViews.forEach { iconView ->
                    val packageName = iconView.getDesktopIcon()?.packageName
                    if (packageName != null && packageName != "recycle.bin") {
                        // Only show dot if setting is enabled AND app has a notification
                        val hasNotification = showNotificationDots && NotificationListenerService.hasNotification(packageName)
                        iconView.updateNotificationDot(hasNotification)
                    }
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error updating notification dots", e)
            }
        }
    }
    
    /**
     * The dots refresh, held so it can be stopped.
     *
     * It used to be a local: a runnable that reposts itself every two seconds, with no
     * reference kept anywhere, so nothing could ever take it off the queue. Each recreate -
     * every theme switch - left another one ticking, and because a pending Message holds
     * its callback, and the callback holds this activity, the whole activity stayed alive
     * with its view tree and its wallpaper, being refreshed twice a second for a screen
     * nobody was looking at. That was the retention path in the heap dump:
     * Message.next ... Message.callback -> startNotificationMonitoring$updateRunnable$1.
     */
    private var notificationMonitorRunnable: Runnable? = null

    private fun startNotificationMonitoring() {
        stopNotificationMonitoring()

        // Start periodic refresh of notification dots every 2 seconds
        val updateRunnable = object : Runnable {
            override fun run() {
                updateNotificationDots()
                handler.postDelayed(this, 2000) // 2 seconds
            }
        }
        notificationMonitorRunnable = updateRunnable
        handler.post(updateRunnable)
        
        // Check if notification listener service is enabled
        val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
        if (intent.resolveActivity(packageManager) != null && 
            !isNotificationListenerEnabled()) {
            
            // Optionally show a dialog to enable notification listener
            Log.d("MainActivity", "Notification listener not enabled, notifications dots may not work")
        }
    }

    private fun stopNotificationMonitoring() {
        notificationMonitorRunnable?.let { handler.removeCallbacks(it) }
        notificationMonitorRunnable = null
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val packageName = packageName
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        if (flat != null) {
            val names = flat.split(":")
            for (name in names) {
                val componentName = android.content.ComponentName.unflattenFromString(name)
                if (componentName != null && packageName == componentName.packageName) {
                    return true
                }
            }
        }
        return false
    }
    
    /**
     * Takes these icons out of the list, and off the desktop if they are on it.
     *
     * The one place icons stop existing. Deliberately not a save: a removal is always part
     * of a larger change - an uninstall, a folder deleted, a tidy-up of several things at
     * once - and the caller writes once when it is finished.
     */
    private fun removeIcons(ids: Set<String>) {
        if (ids.isEmpty()) return
        // Views exist only for the top level - an icon filed inside a folder never gets one.
        desktopIconViews.filter { it.getDesktopIcon()?.id in ids }.forEach { view ->
            desktopIconViews.remove(view)
            desktopContainer.removeView(view)
        }
        desktopIcons.removeAll { it.id in ids }
    }

    /**
     * An icon's id, and every icon filed inside it if it is a folder, to any depth.
     *
     * Deleting a folder without this leaves its contents pointing at a folder that is not
     * there. Nothing draws such an icon - the desktop shows the top level and a folder
     * window shows its own children - so they become rows the user can neither see nor
     * reach, and they outlive everything: they are saved, loaded and saved again for as
     * long as the launcher is installed. See [pruneStrayIcons], which clears up any that
     * got away.
     */
    private fun iconIdsWithContents(icon: DesktopIcon): Set<String> {
        val ids = mutableSetOf(icon.id)
        if (icon.type != IconType.FOLDER) return ids
        // A folder inside a folder is one level more than the shell offers today, but the
        // walk costs nothing and does not have to be revisited if that changes. Ids already
        // collected are never followed twice, so a folder somehow filed inside itself is a
        // deletion rather than a hang.
        var growing = true
        while (growing) {
            val next = desktopIcons.filter { it.parentFolderId in ids && it.id !in ids }
            growing = next.isNotEmpty()
            next.forEach { ids.add(it.id) }
        }
        return ids
    }

    /**
     * Everything the launcher was holding for an app that is no longer installed.
     *
     * The icon list is the one model behind every theme - the desktop's icons and whatever
     * is filed inside a folder are all rows in it - so a removal has to happen there rather
     * than on whichever views happen to exist. Sweeping the views was the old way, and it
     * only ever found what the desktop had built a view for: an icon inside a folder never
     * gets one, so an uninstalled app kept its place in a folder for good.
     *
     * Returns whether anything went, so callers can skip the rebuild that follows.
     */
    private fun removeDesktopIconsForPackage(packageName: String): Boolean {
        // The shell's own programs live under a package prefix no real app can own and are
        // never installed or uninstalled, so a package broadcast is never about them.
        if (isSystemApp(packageName)) return false

        // Restored from a backup and not installed yet - not an uninstall. The app list a
        // restore brings with it lists every one of these as "removed".
        if (AppRestore.isPending(this, packageName)) return false

        // Only apps: a folder, a web shortcut or the Recycle Bin may happen to carry this
        // package name without being the app that has just gone.
        val doomed = desktopIcons
            .filter { it.type == IconType.APP && it.packageName == packageName }
            .map { it.id }
            .toSet()
        if (doomed.isEmpty()) return false

        return try {
            removeIcons(doomed)
            saveDesktopIcons()
            Log.d("MainActivity", "Removed ${doomed.size} icons for uninstalled package: $packageName")
            true
        } catch (e: Exception) {
            Log.e("MainActivity", "Error removing icons for: $packageName", e)
            false
        }
    }

    /**
     * Throws away icons filed in a folder that is not there.
     *
     * The safety net under every path that deletes a folder. Those all take the folder's
     * contents with them now, but a stray costs the user something worse than the row it
     * occupies: it is invisible, so it can never be removed by hand, and it comes back
     * with every save. One sweep of the list on load settles the question for good,
     * including for arrangements that were already carrying strays before any of this.
     *
     * A stray folder is taken with its contents, which are not strays themselves - their
     * parent exists - but are about to be.
     *
     * Returns how many rows went.
     */
    private fun pruneStrayIcons(): Int {
        val folders = desktopIcons.filter { it.type == IconType.FOLDER }.map { it.id }.toSet()
        val strays = desktopIcons.filter {
            it.parentFolderId != null && it.parentFolderId !in folders
        }
        if (strays.isEmpty()) return 0

        val doomed = strays.flatMap { iconIdsWithContents(it) }.toSet()
        Log.w(
            "MainActivity",
            "Dropping ${doomed.size} icons filed in folders that no longer exist: " +
                strays.joinToString { "${it.name} (${it.parentFolderId})" }
        )
        removeIcons(doomed)
        return doomed.size
    }

    /**
     * Drops icons for apps that went while nobody was listening.
     *
     * The two live routes - the manifest receiver and the LauncherApps callback - both
     * need this activity to be up, and the periodic check only looks when the number of
     * launchable apps has changed, which an uninstall and an install between two resumes
     * leave exactly as it was. So a shortcut can outlive its package with nothing left to
     * notice, and what it leaves behind is an icon backed by nothing.
     *
     * Cheap enough for every resume: one package-manager lookup per distinct app on the
     * desktop, on a list that is dozens of entries at most.
     */
    private fun pruneUninstalledIcons(): Int {
        // Apps a restore is still waiting on are missing on purpose: they stay as placeholders
        val pending = AppRestore.pendingPackages(this)
        val packages = desktopIcons
            .filter { it.type == IconType.APP && !isSystemApp(it.packageName) && it.packageName !in pending }
            .map { it.packageName }
            .toSet()
        if (packages.isEmpty()) return 0

        // QUERY_ALL_PACKAGES is held, so "not found" here means genuinely not installed
        // rather than merely not visible to this app.
        val gone = packages.filterNot { pkg ->
            try {
                packageManager.getApplicationInfo(pkg, 0)
                true
            } catch (e: PackageManager.NameNotFoundException) {
                false
            } catch (e: Exception) {
                // Anything else is the package manager being unhelpful, not an answer.
                Log.w("MainActivity", "Could not check whether $pkg is installed", e)
                true
            }
        }
        if (gone.isEmpty()) return 0

        val doomed = desktopIcons
            .filter { it.type == IconType.APP && it.packageName in gone }
            .map { it.id }
            .toSet()
        Log.d("MainActivity", "Dropping ${doomed.size} icons for uninstalled packages: $gone")
        removeIcons(doomed)
        return doomed.size
    }

    /**
     * Puts the icon list back into a state the shell can draw from.
     *
     * Two things can be wrong with it, and both are invisible until something goes looking:
     * a row for an app that is no longer installed, and a row filed in a folder that is not
     * there, which shows as nothing at all. Run wherever the list has just been read or has
     * just changed underneath the user.
     *
     * Saves once for both, and returns whether the caller has anything to redraw.
     */
    private fun tidyDesktopIcons(): Boolean {
        val removed = try {
            pruneStrayIcons() + pruneUninstalledIcons()
        } catch (e: Exception) {
            Log.e("MainActivity", "Error tidying the icon list", e)
            0
        }
        if (removed == 0) return false
        saveDesktopIcons()
        return true
    }

    // AppChangeListener implementation
    override fun onAppInstalled(packageName: String) {
        Log.d("MainActivity", "App installed notification: $packageName")
        runOnUiThread {
            // First refresh the app list
            loadInstalledApps()

            // An app a restore was waiting on: its icons, pins and widgets are already in
            // place as placeholders, so they turn back into the real thing instead of the
            // desktop getting a second shortcut
            if (AppRestore.isPending(this, packageName) ||
                desktopIcons.any { it.type == IconType.APP && it.packageName == packageName }
            ) {
                onRestoredAppsArrived(AppRestore.reconcilePending(this) + packageName)
                return@runOnUiThread
            }
            
            // Then create a desktop icon for the new app (only if it's launchable)
            try {
                // Check if the app has a launcher intent (is launchable by user)
                val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
                if (launchIntent != null) {
                    val appInfo = packageManager.getApplicationInfo(packageName, 0)
                    val appName = packageManager.getApplicationLabel(appInfo).toString()
                    val appIcon = getAppIcon(packageName) ?: packageManager.getApplicationIcon(appInfo)
                    
                    val newAppInfo = AppInfo(
                        name = appName,
                        packageName = packageName,
                        icon = appIcon
                    )
                    
                    // Create desktop shortcut using existing function
                    createDesktopShortcut(newAppInfo)
                    Log.d("MainActivity", "Created desktop shortcut for: $appName")
                } else {
                    Log.d("MainActivity", "Skipping desktop shortcut for non-launchable app: $packageName")
                }
                
            } catch (e: Exception) {
                Log.e("MainActivity", "Error creating desktop shortcut for: $packageName", e)
            }
        }
    }
    
    /**
     * Apps that were placeholders after a restore have been installed: redraw everything
     * that showed them - desktop and folders, Start menu pins, taskbar pins - and let any
     * widget waiting on them offer to come back.
     */
    private fun onRestoredAppsArrived(packages: Set<String>) {
        if (packages.isEmpty()) return
        Log.d("MainActivity", "Restored apps arrived: $packages")
        packages.forEach { pkg -> iconBitmapCache.remove("app_$pkg") }
        loadDesktopIcons()
        refreshCommandsList()
        win7TaskbarPins?.refresh()
        if (::desktopWidgetManager.isInitialized) desktopWidgetManager.refreshPlaceholders()
    }

    override fun onAppRemoved(packageName: String) {
        Log.d("MainActivity", "App removed notification: $packageName")
        runOnUiThread {
            // First refresh the app list
            loadInstalledApps()

            // Then remove any desktop icons for the uninstalled app - through the shared
            // routine, so icons filed inside folders go with the ones on the wall.
            removeDesktopIconsForPackage(packageName)
        }
    }
    
    override fun onAppReplaced(packageName: String) {
        Log.d("MainActivity", "App replaced notification: $packageName")
        runOnUiThread {
            loadInstalledApps()
        }
    }
    
    private fun handlePendingPackageAction() {
        val intent = intent
        val packageAction = intent.getStringExtra("package_action")
        val packageName = intent.getStringExtra("package_name")
        
        if (packageAction != null && packageName != null) {
            Log.d("MainActivity", "Handling pending package action: $packageAction for $packageName")
            
            // Handle the action after a short delay to ensure UI is ready
            Handler(Looper.getMainLooper()).postDelayed({
                when (packageAction) {
                    "install" -> onAppInstalled(packageName)
                    "remove" -> onAppRemoved(packageName)
                    "replace" -> onAppReplaced(packageName)
                }
                
                // Clear the intent extras so they don't get handled again
                intent.removeExtra("package_action")
                intent.removeExtra("package_name")
            }, 1000) // 1 second delay
        }
    }
    
    // Manual refresh function (can be called via developer options or debug)
    private fun manualRefreshAppsAndDesktop() {
        Log.d("MainActivity", "Manual refresh of apps and desktop icons")
        runOnUiThread {
            loadInstalledApps()
            
            // Force check for new apps using the same logic as automatic detection
            checkForNewApps()
        }
    }

    // Alternative app detection system (since broadcasts may not work on modern Android)
    private fun initializeAppDetection() {
        // Get initial app count
        lastKnownAppCount = getCurrentLaunchableAppCount()
        Log.d("MainActivity", "Initial app count: $lastKnownAppCount")

        // Initialize known apps list if it doesn't exist
        initializeKnownAppsList()
    }

    private fun initializeKnownAppsList() {
        val knownApps = getKnownApps()
        if (knownApps.isEmpty()) {
            // First time - populate with current apps
            val currentApps = getCurrentInstalledApps()
            saveKnownApps(currentApps)
            Log.d("MainActivity", "Initialized known apps list with ${currentApps.size} apps")
        } else {
            Log.d("MainActivity", "Loaded ${knownApps.size} known apps from storage")
        }
    }

    private fun getCurrentInstalledApps(): Set<String> {
        return try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null)
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(mainIntent, 0).map {
                it.activityInfo.packageName
            }.toSet()
        } catch (e: Exception) {
            Log.e("MainActivity", "Error getting current installed apps", e)
            emptySet()
        }
    }

    private fun getKnownApps(): Set<String> {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val knownAppsJson = prefs.getString(KEY_KNOWN_APPS, "[]")
        return try {
            val gson = Gson()
            val type = object : TypeToken<List<String>>() {}.type
            val knownAppsList: List<String> = gson.fromJson(knownAppsJson, type) ?: emptyList()
            knownAppsList.toSet()
        } catch (e: Exception) {
            Log.e("MainActivity", "Error loading known apps", e)
            emptySet()
        }
    }

    private fun saveKnownApps(apps: Set<String>) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val gson = Gson()
        val knownAppsJson = gson.toJson(apps.toList())
        prefs.edit {
            putString(KEY_KNOWN_APPS, knownAppsJson)
        }
        Log.d("MainActivity", "Saved ${apps.size} known apps to storage")
    }

    private fun getCurrentLaunchableAppCount(): Int {
        return try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null)
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(mainIntent, 0).size
        } catch (e: Exception) {
            Log.e("MainActivity", "Error getting app count", e)
            0
        }
    }

    private fun checkForNewApps() {
        try {
            val currentAppCount = getCurrentLaunchableAppCount()

            if (currentAppCount != lastKnownAppCount) {
                detectAppChanges()
                lastKnownAppCount = currentAppCount
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error checking for new apps", e)
        }
    }

    private fun detectAppChanges() {
        try {
            // Get current installed apps
            val currentApps = getCurrentInstalledApps()

            // Get previously known apps from storage
            val knownApps = getKnownApps()

            // Find new apps (in current but not in known)
            val newApps = currentApps - knownApps

            // Find removed apps (in known but not in current)
            val removedApps = knownApps - currentApps

            Log.d("MainActivity", "New apps: $newApps")
            Log.d("MainActivity", "Removed apps: $removedApps")

            // Handle removed apps. Through the same routine the broadcast uses, so an
            // uninstall noticed here is undone exactly as thoroughly as one that arrived
            // live - icons inside folders included.
            removedApps.forEach { packageName ->
                removeDesktopIconsForPackage(packageName)
            }

            // Update the known apps list with current apps
            if (newApps.isNotEmpty() || removedApps.isNotEmpty()) {
                saveKnownApps(currentApps)
            }

            // Refresh the app list
            loadInstalledApps()

        } catch (e: Exception) {
            Log.e("MainActivity", "Error detecting app changes", e)
        }
    }

    private fun startPeriodicAppChecking() {
        stopPeriodicAppChecking() // Stop any existing checker

        appCheckRunnable = Runnable {
            checkForNewApps()

            // Schedule next check
            appCheckRunnable?.let { runnable ->
                handler.postDelayed(runnable, APP_CHECK_INTERVAL)
            }
        }

        // Start first check after a short delay
        appCheckRunnable?.let { runnable ->
            handler.postDelayed(runnable, 5000) // 5 seconds initial delay
        }

    }

    private fun stopPeriodicAppChecking() {
        appCheckRunnable?.let { runnable ->
            handler.removeCallbacks(runnable)
        }
        appCheckRunnable = null
    }


    // Phase 2: New type-safe version using AppTheme
    private fun applyTheme(theme: AppTheme) {

        val themeString = theme.toString()

        // Check if this theme is already applied to prevent infinite loop
        if (lastAppliedTheme == themeString) {
            return
        }

        // Save the selected theme
        themeManager.setSelectedTheme(theme)

        // Persist the flag in SharedPreferences to survive process death
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit {putBoolean("theme_changing", true)}

        // Notify theme-aware components before recreation
        notifyThemeChanged(theme)

        // Turn screen grayscale with animation, then continue with theme application
        val pleaseWaitView = findViewById<ImageView>(R.id.please_wait)
        pleaseWaitView?.visibility = View.VISIBLE

        setGrayscale(true) {
            // Animation completed, now continue with theme application
            setGrayscale(false)
            pleaseWaitView?.visibility = View.GONE

            // Mark this theme as the one to be applied after recreate
            lastAppliedTheme = null // Reset so initializeTheme will apply the theme

            // Recreate the activity - initializeTheme() will apply the theme after recreation
            recreate()

        }
    }

    // Backward compatible overload - converts String to AppTheme
    private fun applyTheme(theme: String) {
        applyTheme(AppTheme.fromString(theme))
    }


    private fun applyWindows98Theme() {
        Log.d("MainActivity", "Applying Windows 98 theme")

        // Swap to Windows 98 taskbar layout
        swapTaskbarLayout(R.layout.taskbar_98)

        // Set up system tray toggle after layout is loaded; it restores the saved visibility
        setupSystemTrayToggle()

        // Reload start menu with Windows 98 layout
        setupStartMenu("Windows Classic")

        // Reload custom icon mappings for Windows Classic theme and update all icons
        loadCustomIconMappings()
        updateAllCustomIcons()

        // Update quick glance widget font to Microsoft Sans Serif
        if (::quickGlanceWidget.isInitialized) {
            quickGlanceWidget.setThemeFont(true)
            // Force refresh to ensure font change is applied
            quickGlanceWidget.refreshData()
        }

        // One hub for every registered theme-aware component: desktop-icon fonts + system icons
        // (recycle bin, my computer, non-custom folders), start-menu adapters, and the context menu.
        // Runs after updateAllCustomIcons() so custom folder icons are preserved.
        notifyThemeChanged(AppTheme.WindowsClassic)

        // Set up start banner cycling for Windows 98 theme
        setupStartBannerCycling()

        // Update dialog backgrounds for future dialogs - store theme preference
        // Dialogs will check this when they're created
    }

    private fun applyWindows31Theme() {
        Log.d("MainActivity", "Applying Windows 3.1 theme")

        // The row of minimized icons along the bottom of the desktop. It has no tray, so the
        // tray toggle is not set up.
        swapTaskbarLayout(R.layout.taskbar_31)
        findViewById<View>(R.id.win31_progman_label)?.setOnClickListener {
            playClickSound()
            toggleStartMenu()
        }

        // The Program Manager
        setupStartMenu(AppTheme.Windows31.toString())

        loadCustomIconMappings()
        updateAllCustomIcons()

        if (::quickGlanceWidget.isInitialized) {
            quickGlanceWidget.setThemeFont(true)
            quickGlanceWidget.refreshData()
        }

        notifyThemeChanged(AppTheme.Windows31)
    }

    private fun applyWindowsXPTheme() {
        Log.d("MainActivity", "Applying Windows XP theme")

        // Swap to Windows XP taskbar layout
        swapTaskbarLayout(R.layout.taskbar_xp)

        // Set up system tray toggle after layout is loaded
        setupSystemTrayToggle()

        // For Windows XP, respect the last saved visibility preference
        val systemTrayToggleArea = findViewById<LinearLayout>(R.id.system_tray_toggle_area)
        val savedVisibility = isSystemTrayVisible()
        systemTrayToggleArea?.visibility = if (savedVisibility) View.VISIBLE else View.GONE

        // Update toggle icon to reflect current state
        val systemTrayToggle = findViewById<ImageView>(R.id.system_tray_toggle)
        updateSystemTrayToggleIcon(systemTrayToggle, savedVisibility)

        // Reload start menu with Windows XP layout
        setupStartMenu("Windows XP")

        // Reload custom icon mappings for Windows XP theme and update all icons
        loadCustomIconMappings()
        updateAllCustomIcons()

        // Restore quick glance widget font to Tahoma
        if (::quickGlanceWidget.isInitialized) {
            quickGlanceWidget.setThemeFont(false)
            // Force refresh to ensure font change is applied
            quickGlanceWidget.refreshData()
        }

        // One hub for every registered theme-aware component (see applyWindows98Theme).
        notifyThemeChanged(AppTheme.WindowsXP)

        // Update dialog backgrounds for future dialogs - store theme preference
        // Dialogs will check this when they're created
    }

    private fun applyWindowsVistaTheme() {
        Log.d("MainActivity", "Applying Windows Vista theme")

        // Swap to Windows Vista taskbar layout
        swapTaskbarLayout(R.layout.taskbar_vista)

        // Apply blur effect to taskbar background (API 31+)
//        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
//            val taskbarBackground = findViewById<View>(R.id.taskbar_background)
//            taskbarBackground?.setRenderEffect(
//                android.graphics.RenderEffect.createBlurEffect(
//                    25f, 25f, android.graphics.Shader.TileMode.CLAMP
//                )
//            )
//        }

        // Set up system tray toggle after layout is loaded
        setupSystemTrayToggle()

        // For Windows Vista, respect the last saved visibility preference
        val systemTrayToggleArea = findViewById<LinearLayout>(R.id.system_tray_toggle_area)
        val savedVisibility = isSystemTrayVisible()
        systemTrayToggleArea?.visibility = if (savedVisibility) View.VISIBLE else View.GONE

        // Update toggle icon to reflect current state
        val systemTrayToggle = findViewById<ImageView>(R.id.system_tray_toggle)
        updateSystemTrayToggleIcon(systemTrayToggle, savedVisibility)

        // Reload start menu with Windows Vista layout
        setupStartMenu("Windows Vista")

        // Reload custom icon mappings for Windows Vista theme and update all icons
        loadCustomIconMappings()
        updateAllCustomIcons()

        // Restore quick glance widget font to Tahoma
        if (::quickGlanceWidget.isInitialized) {
            quickGlanceWidget.setThemeFont(false)
            // Force refresh to ensure font change is applied
            quickGlanceWidget.refreshData()
        }

        // One hub for every registered theme-aware component (see applyWindows98Theme).
        notifyThemeChanged(AppTheme.WindowsVista)

        // Update dialog backgrounds for future dialogs - store theme preference
        // Dialogs will check this when they're created
    }

    private fun applyWindows7Theme() {
        Log.d("MainActivity", "Applying Windows 7 theme")

        swapTaskbarLayout(themeManager.getTaskbarLayoutRes(AppTheme.Windows7))
        setupSystemTrayToggle()
        setupWin7TrayOverflow()
        setupWin7ShowDesktop()

        setupStartMenu(AppTheme.Windows7.toString())

        loadCustomIconMappings()
        updateAllCustomIcons()

        // Pins after the icon mappings, so a pinned program shows its custom icon
        win7TaskbarPins = Win7TaskbarPins(this).also { pins ->
            pins.seedDefaultsOnce()
            findViewById<LinearLayout>(R.id.taskbar_empty_space)?.let { pins.attach(it) }
        }

        if (::quickGlanceWidget.isInitialized) {
            quickGlanceWidget.setThemeFont(false)
            quickGlanceWidget.refreshData()
        }

        notifyThemeChanged(AppTheme.Windows7)
    }

    /** Shows a menu the way the other menus here do, so a tap elsewhere closes it. */
    private fun showWin7Menu(items: List<ContextMenuItem>, x: Float, y: Float) {
        if (!::contextMenu.isInitialized) return
        contextMenu.showMenu(items, x, y)
        isContextMenuVisible = true
    }

    /** "Pin to Taskbar" for a program's menu, while the Windows 7 superbar is up. */
    private fun taskbarPinItemFor(program: String): TaskbarPinItem? {
        val pins = win7TaskbarPins ?: return null
        return TaskbarPinItem(pins.isPinned(program)) {
            if (pins.isPinned(program)) pins.unpin(program) else pins.pin(program)
        }
    }

    fun launchPinnedProgram(program: String) {
        playClickSound()
        try {
            if (isSystemApp(program)) {
                launchSystemApp(program)
            } else {
                AppRestore.launchOrInstall(this, program)
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Could not launch pinned program $program", e)
        }
    }

    /** Windows 7's jump list, cut down to what a pin has to offer here. */
    fun showWin7PinContextMenu(program: String, x: Float, y: Float) {
        showWin7Menu(
            listOf(
                ContextMenuItem("Open", action = { launchPinnedProgram(program) }),
                ContextMenuItem("", isEnabled = false),
                ContextMenuItem("Unpin from Taskbar", action = { win7TaskbarPins?.unpin(program) })
            ),
            x, y
        )
    }

    /** Windows minimized by the last tap on Show desktop, to put back on the next. */
    private var win7ShowDesktopRestore: List<WindowsDialog> = emptyList()

    /**
     * The glass strip at the end of the Windows 7 taskbar. A tap minimizes every window, and
     * a second tap brings the same ones back; pressing and holding peeks at the desktop,
     * fading the windows out until the finger lifts.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun setupWin7ShowDesktop() {
        val button = findViewById<View>(R.id.show_desktop) ?: return
        val handler = Handler(Looper.getMainLooper())
        var peeking = false
        val startPeek = Runnable {
            peeking = true
            button.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            floatingWindowManager.setPeek(true)
        }
        button.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    peeking = false
                    view.isPressed = true
                    handler.postDelayed(startPeek, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(startPeek)
                    view.isPressed = false
                    if (peeking) {
                        floatingWindowManager.setPeek(false)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        view.performClick()
                        toggleShowDesktop()
                    }
                }
            }
            true
        }
    }

    private fun toggleShowDesktop() {
        if (isStartMenuVisible) hideStartMenu()
        val open = floatingWindowManager.getAllActiveWindows()
        val toRestore = win7ShowDesktopRestore.filter { it in open && it.isMinimized() }
        if (toRestore.isNotEmpty() && open.none { !it.isMinimized() }) {
            floatingWindowManager.restoreWindows(toRestore)
            win7ShowDesktopRestore = emptyList()
        } else {
            win7ShowDesktopRestore = floatingWindowManager.minimizeAll()
        }
    }

    /** Full-screen catcher holding the notification-area flyout; null outside Windows 7. */
    private var win7TrayFlyout: FrameLayout? = null

    /**
     * Windows 7 keeps the tray's lesser items behind the chevron, in a flyout that opens above
     * it, rather than collapsing them inline the way Vista's arrow does. The hidden items keep
     * their ids when they move into the flyout, so the code that fills them in still finds
     * them. Any tap outside the flyout closes it.
     */
    private fun setupWin7TrayOverflow() {
        val chevron = findViewById<ImageView>(R.id.system_tray_toggle) ?: return
        val hiddenItems = findViewById<LinearLayout>(R.id.system_tray_toggle_area) ?: return
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return
        val density = resources.displayMetrics.density

        win7TrayFlyout?.let { root.removeView(it) }
        (hiddenItems.parent as? ViewGroup)?.removeView(hiddenItems)
        hiddenItems.visibility = View.VISIBLE

        val flyout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.tray_flyout_win7)
            val pad = (8 * density).toInt()
            setPadding(pad, pad / 2, pad, pad / 2)
            isClickable = true // taps inside the flyout don't reach the catcher
            addView(hiddenItems, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, (32 * density).toInt()))
        }
        val catcher = FrameLayout(this).apply {
            visibility = View.GONE
            isClickable = true
            setOnClickListener { hideWin7TrayFlyout() }
            addView(flyout, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }
        root.addView(catcher, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        win7TrayFlyout = catcher

        chevron.setOnLongClickListener(null)
        chevron.setOnClickListener {
            playClickSound()
            if (catcher.visibility == View.VISIBLE) {
                hideWin7TrayFlyout()
                return@setOnClickListener
            }
            if (isStartMenuVisible) hideStartMenu()
            catcher.visibility = View.VISIBLE
            chevron.isSelected = true
            // Placed once measured: centred over the chevron, just above the taskbar
            catcher.post {
                val chevronAt = IntArray(2).also { chevron.getLocationOnScreen(it) }
                val catcherAt = IntArray(2).also { catcher.getLocationOnScreen(it) }
                val gap = 6 * density
                val centreX = chevronAt[0] - catcherAt[0] + chevron.width / 2f
                flyout.x = (centreX - flyout.width / 2f)
                    .coerceIn(gap, (catcher.width - flyout.width - gap).coerceAtLeast(gap))
                flyout.y = chevronAt[1] - catcherAt[1] - flyout.height - gap
            }
        }
    }

    private fun hideWin7TrayFlyout() {
        val catcher = win7TrayFlyout ?: return
        if (catcher.visibility != View.VISIBLE) return
        catcher.visibility = View.GONE
        findViewById<ImageView>(R.id.system_tray_toggle)?.isSelected = false
    }

    private fun setupStartBannerCycling() {
        try {
            // Only set up banner cycling if we're in Windows 98 theme
            val startMenuContent = findViewById<View>(R.id.start_menu_content)
            val bannerFrame = startMenuContent?.findViewById<android.widget.FrameLayout>(R.id.start_banner_frame)

            bannerFrame?.let { frame ->
                // Load current banner from SharedPreferences and set it
                loadCurrentStartBanner(frame)

                // Set up click listener for banner cycling
                frame.setOnClickListener {
                    cycleStartBanner(frame)
                }
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to set up start banner cycling: ${e.message}")
        }
    }

    private fun loadCurrentStartBanner(bannerFrame: android.widget.FrameLayout) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val currentBanner = prefs.getString(KEY_START_BANNER_98, "start_banner_98") ?: "start_banner_98"

        // Set the background using the asset image, bottom-anchored at a fixed scale
        try {
            val bitmap = assets.open("start_banners/$currentBanner.png").use { BitmapFactory.decodeStream(it) }
            bannerFrame.background = StartBannerDrawable(bitmap)
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to load start banner $currentBanner: ${e.message}")
            // Fallback to default drawable resource
            val resourceId = getBannerResourceId(currentBanner)
            if (resourceId != 0) {
                BitmapFactory.decodeResource(resources, resourceId)?.let {
                    bannerFrame.background = StartBannerDrawable(it)
                }
            }
        }
    }

    private fun cycleStartBanner(bannerFrame: android.widget.FrameLayout) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val currentBanner = prefs.getString(KEY_START_BANNER_98, "start_banner_98") ?: "start_banner_98"

        // Find current index in cycle
        val currentIndex = START_BANNER_CYCLE.indexOf(currentBanner)
        val nextIndex = if (currentIndex == -1 || currentIndex == START_BANNER_CYCLE.size - 1) {
            0 // Reset to first if not found or at end
        } else {
            currentIndex + 1
        }

        val nextBanner = START_BANNER_CYCLE[nextIndex]

        // Save new banner to SharedPreferences
        prefs.edit { putString(KEY_START_BANNER_98, nextBanner) }

        // Apply new banner
        loadCurrentStartBanner(bannerFrame)

        Log.d("MainActivity", "Cycled start banner from $currentBanner to $nextBanner")
    }

    private fun setupGestureBarToggle() {
        val gestureBarBackground = findViewById<View>(R.id.gesture_bar_background)

        // Load saved visibility state
        loadGestureBarVisibility(gestureBarBackground)

        // Load saved taskbar height offset
        loadTaskbarHeightOffset()
    }

    private fun loadGestureBarVisibility(gestureBarBackground: View) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val isVisible = prefs.getBoolean(KEY_GESTURE_BAR_VISIBLE, true) // Default to visible

        gestureBarBackground.visibility = if (isVisible) View.VISIBLE else View.INVISIBLE
        Log.d("MainActivity", "Loaded gesture bar visibility: ${if (isVisible) "VISIBLE" else "INVISIBLE"}")
    }

    private fun applyTaskbarHeightOffset(offset: Int) {
        val gestureBarBackground = findViewById<View>(R.id.gesture_bar_background)
        val taskbarContainer = findViewById<View>(R.id.taskbar_container)
        val floatingWindowsContainer = findViewById<View>(R.id.floating_windows_container)
        val desktopIconsContainer = findViewById<View>(R.id.desktop_icons_container)
        val startMenuContainer = findViewById<View>(R.id.start_menu_container)
        val notificationBubble = findViewById<View>(R.id.notification_bubble)

        // Calculate new dimensions
        val baseGestureBarHeight = 30 // Base height in dp
        val baseTaskbarMarginBottom = 30 // Base margin in dp
        val baseFloatingWindowsMarginBottom = 70 // Base margin in dp
        val baseDesktopIconsMarginBottom = 20 // Base margin in dp
        val baseStartMenuMarginBottom = 70 // Base margin in dp
        val baseNotificationBubbleMarginBottom = 60 // Base margin in dp

        val newGestureBarHeight = baseGestureBarHeight + offset
        val newTaskbarMarginBottom = baseTaskbarMarginBottom + offset
        val newFloatingWindowsMarginBottom = baseFloatingWindowsMarginBottom + offset
        val newDesktopIconsMarginBottom = baseDesktopIconsMarginBottom + offset
        val newStartMenuMarginBottom = baseStartMenuMarginBottom + offset
        val newNotificationBubbleMarginBottom = baseNotificationBubbleMarginBottom + offset

        // Convert dp to pixels
        val density = resources.displayMetrics.density
        val gestureBarHeightPx = (newGestureBarHeight * density).toInt()
        val taskbarMarginBottomPx = (newTaskbarMarginBottom * density).toInt()
        val floatingWindowsMarginBottomPx = (newFloatingWindowsMarginBottom * density).toInt()
        val desktopIconsMarginBottomPx = (newDesktopIconsMarginBottom * density).toInt()
        val startMenuMarginBottomPx = (newStartMenuMarginBottom * density).toInt()
        val notificationBubbleMarginBottomPx = (newNotificationBubbleMarginBottom * density).toInt()

        // Apply to gesture bar background
        val gestureBarParams = gestureBarBackground.layoutParams
        gestureBarParams.height = gestureBarHeightPx
        gestureBarBackground.layoutParams = gestureBarParams

        // Apply to taskbar container
        val taskbarParams = taskbarContainer.layoutParams as RelativeLayout.LayoutParams
        taskbarParams.bottomMargin = taskbarMarginBottomPx
        taskbarContainer.layoutParams = taskbarParams

        // Apply to floating windows container
        val floatingWindowsParams = floatingWindowsContainer.layoutParams as RelativeLayout.LayoutParams
        floatingWindowsParams.bottomMargin = floatingWindowsMarginBottomPx
        floatingWindowsContainer.layoutParams = floatingWindowsParams

        // Apply to desktop icons container
        val desktopIconsParams = desktopIconsContainer.layoutParams as RelativeLayout.LayoutParams
        desktopIconsParams.bottomMargin = desktopIconsMarginBottomPx
        desktopIconsContainer.layoutParams = desktopIconsParams

        // Apply to start menu container
        val startMenuParams = startMenuContainer.layoutParams as RelativeLayout.LayoutParams
        startMenuParams.bottomMargin = startMenuMarginBottomPx
        startMenuContainer.layoutParams = startMenuParams

        // Reset saved layout params so they get re-saved with the new margin
        originalStartMenuLayoutParams = null

        // Apply to notification bubble
        val notificationBubbleParams = notificationBubble.layoutParams as RelativeLayout.LayoutParams
        notificationBubbleParams.bottomMargin = notificationBubbleMarginBottomPx
        notificationBubble.layoutParams = notificationBubbleParams

        Log.d("MainActivity", "Applied taskbar height offset: $offset (gesture bar: ${newGestureBarHeight}dp, taskbar: ${newTaskbarMarginBottom}dp, floating windows: ${newFloatingWindowsMarginBottom}dp, desktop icons: ${newDesktopIconsMarginBottom}dp, start menu: ${newStartMenuMarginBottom}dp, notification: ${newNotificationBubbleMarginBottom}dp)")
    }

    private fun loadTaskbarHeightOffset() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val offset = prefs.safeGetInt(KEY_TASKBAR_HEIGHT_OFFSET, 0)
        applyTaskbarHeightOffset(offset)
    }

    // Stored only when it differs from what is running, then recreates so attachBaseContext applies it
    private fun applyUiScaleIfChanged(percent: Int) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val newPercent = UiScale.clamp(percent)
        val oldPercent = UiScale.clamp(prefs.safeGetInt(KEY_UI_SCALE_PERCENT, UiScale.DEFAULT_PERCENT))
        if (newPercent == oldPercent) return
        val icons = prefs.getString(KEY_DESKTOP_ICONS, null)
        val remembered = prefs.getString(KEY_DESKTOP_ICONS_AT_SIZE + newPercent, null)
        prefs.edit {
            putInt(KEY_UI_SCALE_PERCENT, newPercent)
            if (icons != null) {
                putString(KEY_DESKTOP_ICONS_AT_SIZE + oldPercent, icons)
                if (remembered != null) putString(KEY_DESKTOP_ICONS, DesktopArrangement.restore(icons, remembered))
            }
            // Remembered window sizes are in pixels and would crop windows drawn at the new size
            remove("window_states")
        }
        recreate()
    }

    /** How far the Start menu is shrunk to stay on the screen; 1 when it fits. See [keepStartMenuOnScreen]. */
    private var startMenuShrink = 1f

    /**
     * The start menus are drawn at fixed sizes that just about fill a phone, so a larger UI size
     * would push them off the screen. Their container is laid out as if the screen were that much
     * larger and then scaled back down, which keeps every menu's proportions.
     */
    private fun keepStartMenuOnScreen() {
        val enlargement = UiScale.enlargement(this)
        if (enlargement <= 1f) return
        val container = findViewById<View>(R.id.start_menu_container)
        val screen = container.parent as View
        container.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            view.pivotX = 0f
            view.pivotY = view.height.toFloat()
        }
        screen.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left == oldRight - oldLeft && bottom - top == oldBottom - oldTop) return@addOnLayoutChangeListener
            screen.post {
                val density = resources.displayMetrics.density
                startMenuShrink = maxOf(
                    START_MENU_WIDTH_DP * density / screen.width,
                    START_MENU_HEIGHT_DP * density / screen.height
                ).coerceIn(1f, enlargement)
                container.scaleX = 1 / startMenuShrink
                container.scaleY = 1 / startMenuShrink
                // With the keyboard up the menu's height comes from the room above it, which a
                // rotation changes as well
                if (isKeyboardOpen && isStartMenuVisible) adjustStartMenuForKeyboard()
                applyStartMenuShrink()
            }
        }
    }

    /**
     * Sets the margins that make the Start menu's container [startMenuShrink] times as large as
     * the room it has. They depend on the screen's size, so they are worked out here every time
     * and never taken from a copy of the layout params, which can be from before a rotation.
     */
    private fun applyStartMenuShrink() {
        if (UiScale.enlargement(this) <= 1f) return
        val container = findViewById<View>(R.id.start_menu_container)
        val screen = container.parent as View
        container.updateLayoutParams<RelativeLayout.LayoutParams> {
            rightMargin = -(screen.width * (startMenuShrink - 1)).toInt()
            // While the keyboard is up adjustStartMenuForKeyboard owns the height and the top margin
            if (!isKeyboardOpen) topMargin = -((screen.height - bottomMargin) * (startMenuShrink - 1)).toInt()
        }
    }

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val selectedTheme = prefs.getString("selected_theme", "Windows XP") ?: "Windows XP"
        val shouldScaleFont = selectedTheme == "Windows Classic" || selectedTheme == "Windows 3.1"
        val uiScale = UiScale.clamp(prefs.safeGetInt(KEY_UI_SCALE_PERCENT, UiScale.DEFAULT_PERCENT))
        if (uiScale != UiScale.DEFAULT_PERCENT) {
            // Only the fields that change: a copy of the whole configuration would freeze the
            // orientation and size, which the activity handles itself through configChanges.
            // newBase is the device's own configuration, so repeated recreates never compound.
            val config = Configuration()
            config.fontScale = if (shouldScaleFont) 1.05f else 0f // 0 = keep the system setting
            config.densityDpi = UiScale.densityDpi(newBase.resources.configuration.densityDpi, uiScale)
            super.attachBaseContext(newBase.createConfigurationContext(config))
        } else if(shouldScaleFont) {
            val config = Configuration(newBase.resources.configuration)
            config.fontScale = 1.05f // +20%
            val ctx = newBase.createConfigurationContext(config)
            super.attachBaseContext(ctx)
        } else {
            super.attachBaseContext(newBase)
        }
    }

    private fun setGrayscale(enabled: Boolean, onComplete: (() -> Unit)? = null) {
        val mainBackgroundView = findViewById<RelativeLayout>(R.id.main_background)
        if (enabled) {
            // Animate from full color (1f) to grayscale (0f) over 2 seconds
            val animator = android.animation.ValueAnimator.ofFloat(1f, 0f)
            animator.duration = 2000 // 2 seconds
            animator.addUpdateListener { animation ->
                val saturation = animation.animatedValue as Float
                val cm = android.graphics.ColorMatrix().apply { setSaturation(saturation) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val effect = android.graphics.RenderEffect.createColorFilterEffect(
                        android.graphics.ColorMatrixColorFilter(cm)
                    )
                    mainBackgroundView.setRenderEffect(effect)
                }
            }
            animator.addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    // Wait 1 more second after animation completes before calling callback
                    Handler(Looper.getMainLooper()).postDelayed({
                        onComplete?.invoke()
                    }, 1000)
                }
            })
            animator.start()
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mainBackgroundView.setRenderEffect(null)
            }
        }
    }

    private fun initializeTheme() {
        // Through AppTheme rather than the raw preference, so a stored name that fromString
        // maps onto another theme (the retired phone theme) still gets that theme's taskbar.
        val theme = themeManager.getSelectedTheme()
        val selectedTheme = theme.toString()
        Log.d("MainActivity", "initializeTheme: selectedTheme = '$selectedTheme'")

        // Check if this theme is already applied to prevent double application
        if (lastAppliedTheme == selectedTheme) {
            Log.d("MainActivity", "Theme $selectedTheme already applied in initializeTheme, skipping")
            return
        }

        // First reload the start menu layout for the correct theme
        setupStartMenu(selectedTheme)

        // Apply theme layouts directly (bypass tracking for initialization)
        when (theme) {
            AppTheme.WindowsClassic -> applyWindows98Theme()
            AppTheme.Windows31 -> applyWindows31Theme()
            AppTheme.WindowsXP -> applyWindowsXPTheme()
            AppTheme.WindowsVista -> applyWindowsVistaTheme()
            AppTheme.Windows7 -> applyWindows7Theme()
        }

        // Mark theme as applied to prevent future unnecessary applications
        lastAppliedTheme = selectedTheme

        // Apply Plus! 95 menu-colour tint over the freshly inflated Classic layouts
        themeManager.getActivePlus95()?.let { plus95 ->
            val root = findViewById<View>(R.id.main_background)
            if (root != null) applyPlus95MenuColor(root, plus95.menuColor)
        }

        refreshWeatherIfNeeded()
    }

    private fun getCustomIconsPath(): String {
        return getCustomIconKeyForCurrentTheme()
    }

    /** True if the user has set a custom icon for this package (folders check this before re-theming). */
    fun hasCustomIcon(packageName: String): Boolean = customIconMappings.containsKey(packageName)

    private fun updateAllCustomIcons() {
        Log.d("MainActivity", "updateAllCustomIcons called with ${customIconMappings.size} mappings")

        // Update all desktop icons to use theme-specific custom icons or fall back to default
        desktopIconViews.forEachIndexed { index, iconView ->
            val desktopIcon = desktopIcons.getOrNull(index)
            if (desktopIcon != null) {
                // Skip recycle bin - it has its own theme handling via recycleBin.setThemeIcon()
                if (desktopIcon.packageName == "recycle.bin") {
                    Log.d("MainActivity", "Skipping recycle bin - handled separately by setThemeIcon()")
                    return@forEachIndexed
                }

                // Check if there's a theme-specific custom icon for this package
                val hasCustomIcon = customIconMappings.containsKey(desktopIcon.packageName)
                Log.d("MainActivity", "Icon ${desktopIcon.name} (${desktopIcon.packageName}) hasCustomIcon: $hasCustomIcon")

                val updatedIcon = if (hasCustomIcon) {
                    Log.d("MainActivity", "Loading custom icon for ${desktopIcon.packageName}")
                    // Load the theme-specific custom icon
                    getAppIcon(desktopIcon.packageName)
                } else {
                    Log.d("MainActivity", "Loading default icon for ${desktopIcon.packageName}")
                    // No custom icon for this theme, use default app icon
                    loadAppIcon(desktopIcon.packageName)
                }

                if (updatedIcon != null) {
                    Log.d("MainActivity", "Successfully updated icon for ${desktopIcon.name}")
                    desktopIcon.icon = updatedIcon
                    iconView.setDesktopIcon(desktopIcon)
                } else {
                    Log.w("MainActivity", "Failed to load icon for ${desktopIcon.name}")
                }
            }
        }
    }

    private fun setupCursorEffect() {
        cursorEffect = findViewById(R.id.cursor_effect)
        applyCursorNormalDrawable()
    }

    private fun applyCursorNormalDrawable() {
        val plus95 = themeManager.getActivePlus95()
        if (plus95 != null) {
            val d = loadPlus95Drawable(plus95.slug, "arrow.png", trimTransparent = true)
            if (d != null) {
                cursorEffect.setImageDrawable(d)
                return
            }
        }
        if (themeManager.isAeroTheme()) {
            cursorEffect.setImageResource(R.drawable.cursor_vista)
        } else if (themeManager.isWin31Theme()) {
            // The arrow from Windows 3.1's VGA display driver
            cursorEffect.setImageResource(R.drawable.cursor_31)
        } else {
            cursorEffect.setImageResource(R.drawable.cursor)
        }
    }

    /**
     * Loads a Plus! 95 PNG asset as a density-correct drawable.
     *
     * Assets are not density-scaled the way res/drawable resources are, so decoding one with
     * Drawable.createFromStream() yields a bitmap stamped at the device density — it then
     * renders at its raw pixel size (tiny on hi-dpi screens) inside a dp-sized slot. We stamp
     * the bitmap as mdpi so the BitmapDrawable scales up to the device density, matching how
     * the built-in drawables render (fixes the shrunken My Computer / Recycle Bin icons).
     *
     * @param trimTransparent when true, crops fully-transparent margins first. Plus! cursors
     *        ship as 32x32 canvases with the pointer tucked into one corner; trimming makes the
     *        pointer fill the fitXY cursor view — and sit at the touch point — the way the
     *        built-in cursor.png does, instead of appearing as a tiny arrow.
     */
    fun loadPlus95Drawable(
        slug: String,
        filename: String,
        trimTransparent: Boolean = false
    ): android.graphics.drawable.Drawable? {
        return try {
            assets.open(themeManager.plus95Path(slug, filename)).use { stream ->
                val decoded = android.graphics.BitmapFactory.decodeStream(stream)
                if (decoded == null) {
                    null
                } else {
                    val bitmap = if (trimTransparent) trimTransparentBorder(decoded) else decoded
                    bitmap.density = android.util.DisplayMetrics.DENSITY_DEFAULT
                    android.graphics.drawable.BitmapDrawable(resources, bitmap)
                }
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Plus! asset missing: $slug/$filename", e)
            null
        }
    }

    /** Crops fully-transparent rows/columns from the edges of a bitmap. */
    private fun trimTransparentBorder(src: android.graphics.Bitmap): android.graphics.Bitmap {
        val width = src.width
        val height = src.height
        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)

        var top = height
        var bottom = -1
        var left = width
        var right = -1
        for (y in 0 until height) {
            for (x in 0 until width) {
                if ((pixels[y * width + x] ushr 24) != 0) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }

        // Fully transparent, or already edge-to-edge → nothing to crop.
        if (right < left || bottom < top) return src
        if (left == 0 && top == 0 && right == width - 1 && bottom == height - 1) return src
        return android.graphics.Bitmap.createBitmap(src, left, top, right - left + 1, bottom - top + 1)
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        ev?.let { event ->
            val edgeThresholdPx = BACK_GESTURE_EDGE_THRESHOLD_DP * resources.displayMetrics.density
            val screenWidth = resources.displayMetrics.widthPixels
            val isEdgeTouch = event.rawX <= edgeThresholdPx || event.rawX >= (screenWidth - edgeThresholdPx)

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    // If touch starts at edge, mark as potential back gesture
                    if (isEdgeTouch) {
                        potentialBackGestureStartTime = System.currentTimeMillis()
                        Log.d("MainActivity", "Potential back gesture detected at x=${event.rawX}")
                    } else {
                        potentialBackGestureStartTime = 0L
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    // Reset potential gesture tracking
                    potentialBackGestureStartTime = 0L
                }
            }

            // Reset screensaver timer on any touch event, edge touches held back below included
            if (::screensaverManager.isInitialized) {
                screensaverManager.resetInactivityTimer()
            }

            // Block edge touches that could be back gestures
            if (isEdgeTouch && potentialBackGestureStartTime > 0L) {
                val timeSinceEdgeTouch = System.currentTimeMillis() - potentialBackGestureStartTime

                // Block if:
                // 1. Back gesture is confirmed, OR
                // 2. Touch is at edge and we're within the timeout window
                if (isBackGestureInProgress || timeSinceEdgeTouch < BACK_GESTURE_TIMEOUT_MS) {
                    Log.d("MainActivity", "Blocking edge touch (gesture=${isBackGestureInProgress}, time=${timeSinceEdgeTouch}ms)")
                    return true // Consume the event without processing
                }
            }

            // Also block if back gesture is confirmed (even if not at edge anymore)
            if (isBackGestureInProgress) {
                return true // Consume the event without processing
            }

            // The agent holds a reply up until it is tapped away, from anywhere on the screen. The
            // touch itself carries on to whatever it landed on, so dismissing never costs a tap.
            if (event.action == MotionEvent.ACTION_DOWN && ::speechBubbleView.isInitialized) {
                speechBubbleView.dismissResponse()
            }

            // The taskbar cars' street can be dragged up and down the desktop, and a tap on
            // one of the cars kicks it into the air - unless an icon, a window or a menu is
            // over them there. Either way the touch goes no further.
            if (taskbarCarsManager?.handleTouch(event) { isTouchOnBareDesktop(event) } == true) {
                return true
            }

            // Check if touch is on an editable EditText
            val isTouchingEditableEditText = isTouchOnEditableEditText(event)

            // Check if touch is in Solitaire or Minesweeper game window
            val isTouchingGameWindow = isTouchInGameWindow(event) || desktopDestroyer != null

            when (event.action) {
                MotionEvent.ACTION_DOWN,
                MotionEvent.ACTION_MOVE -> {
                    if (::cursorEffect.isInitialized && isCursorVisible() && !isTouchingEditableEditText && !isTouchingGameWindow) {
                        showCursorAt(event.rawX, event.rawY, isMoving = true)
                    }
                }
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    if (::cursorEffect.isInitialized && isCursorVisible() && !isTouchingEditableEditText && !isTouchingGameWindow) {
                        // Final position and start hide timer
                        showCursorAt(event.rawX, event.rawY, isMoving = false)
                    }
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
        // Reset screensaver timer on any keyboard input
        if (::screensaverManager.isInitialized) {
            screensaverManager.resetInactivityTimer()
        }
        return super.dispatchKeyEvent(event)
    }

    private fun isTouchInGameWindow(event: MotionEvent): Boolean {
        // Check if touch is within Solitaire or Minesweeper game window
        val viewGroup = window.decorView.rootView as? ViewGroup ?: return false
        val touchedView = findViewAtPosition(viewGroup, event.rawX, event.rawY)

        // Check if the touched view or any of its parents has a specific ID
        var currentView: View? = touchedView
        while (currentView != null) {
            val id = currentView.id
            if (id == R.id.solitare_game_area || id == R.id.mine_grid || id == R.id.pinball_web_view ||
                id == R.id.freecell_table || id == R.id.hearts_table) {
                return true
            }
            currentView = currentView.parent as? View
        }

        return false
    }

    /** Whether nothing but the desktop's own empty containers is under the touch. */
    private fun isTouchOnBareDesktop(event: MotionEvent): Boolean {
        val viewGroup = window.decorView.rootView as? ViewGroup ?: return false
        val touchedView = findViewAtPosition(viewGroup, event.rawX, event.rawY) ?: return true
        return touchedView.id == R.id.desktop_icons_container ||
            touchedView.id == R.id.floating_windows_container ||
            touchedView.id == R.id.main_background ||
            touchedView.id == R.id.mm2_cars_container ||
            (touchedView.parent as? View)?.id == R.id.mm2_cars_container
    }

    private fun isTouchOnEditableEditText(event: MotionEvent): Boolean {
        // Get the view at the touch coordinates
        val viewGroup = window.decorView.rootView as? ViewGroup ?: return false
        val touchedView = findViewAtPosition(viewGroup, event.rawX, event.rawY)

        // Check if it's an EditText that is editable (not read-only)
        if (touchedView is EditText) {
            // An EditText is editable if it's focusable, enabled, and has a non-zero inputType
            // inputType of 0 (TYPE_NULL) typically means read-only
            return touchedView.isFocusable && touchedView.isEnabled && touchedView.inputType != 0
        }

        return false
    }

    private fun findViewAtPosition(viewGroup: ViewGroup, x: Float, y: Float): View? {
        // Iterate through children in reverse order (top to bottom in z-order)
        for (i in viewGroup.childCount - 1 downTo 0) {
            val child = viewGroup.getChildAt(i)

            if (child.visibility != View.VISIBLE) continue

            // Get view location on screen
            val location = IntArray(2)
            child.getLocationOnScreen(location)

            val left = location[0].toFloat()
            val top = location[1].toFloat()
            val right = left + child.width
            val bottom = top + child.height

            // Check if touch is within bounds
            if (x in left..right && y >= top && y <= bottom) {
                // If it's a ViewGroup, recursively search its children
                if (child is ViewGroup) {
                    val foundInChild = findViewAtPosition(child, x, y)
                    if (foundInChild != null) return foundInChild
                }
                return child
            }
        }
        return null
    }

    private fun showCursorAt(x: Float, y: Float, isMoving: Boolean = false) {
        // Cancel any pending cursor hide
        cursorRunnable?.let { cursorHandler.removeCallbacks(it) }


        // Position the cursor at the touch point (top-left corner)
        cursorEffect.x = x
        cursorEffect.y = y

        // Show the cursor
        cursorEffect.visibility = View.VISIBLE
        cursorEffect.bringToFront()


        // Only start hide timer when not moving (i.e., on touch up), and not while the
        // hourglass is up for work still going on
        if (!isMoving && !busyCursorHeld) {
            cursorRunnable = Runnable {
                cursorEffect.visibility = View.GONE
            }
            cursorHandler.postDelayed(cursorRunnable!!, 2000)
        }
    }

    /** Set while [holdBusyCursor] keeps the hourglass on screen. */
    private var busyCursorHeld = false

    /**
     * Shows the hourglass where the cursor last was and keeps it there, past the usual hide
     * after a tap, until [releaseBusyCursor] - for work that takes a while in the background.
     */
    private fun holdBusyCursor() {
        if (!::cursorEffect.isInitialized) return
        setCursorBusy()
        if (!isCursorVisible()) return
        busyCursorHeld = true
        cursorRunnable?.let { cursorHandler.removeCallbacks(it) }
        cursorEffect.visibility = View.VISIBLE
        cursorEffect.bringToFront()
    }

    /** Puts the pointer back after [holdBusyCursor], and lets it hide as it normally would. */
    private fun releaseBusyCursor() {
        if (!::cursorEffect.isInitialized) return
        busyCursorHeld = false
        setCursorNormal()
        cursorRunnable?.let { cursorHandler.removeCallbacks(it) }
        cursorRunnable = Runnable { cursorEffect.visibility = View.GONE }
        cursorHandler.postDelayed(cursorRunnable!!, 2000)
    }

    // Switch cursor to busy (hourglass) state
    private var busyCursorAnimator: android.animation.ObjectAnimator? = null

    private fun setCursorBusy() {
        if (::cursorEffect.isInitialized) {
            val plus95 = themeManager.getActivePlus95()
            if (plus95 != null && plus95.busyAsset != null) {
                val d = loadPlus95Drawable(plus95.slug, plus95.busyAsset, trimTransparent = true)
                if (d != null) {
                    cursorEffect.setImageDrawable(d)
                    return
                }
            }
            if (themeManager.isAeroTheme()) {
                cursorEffect.setImageResource(R.drawable.cursor_busy_vista)
                // Rotate the Vista busy cursor continuously
                busyCursorAnimator = android.animation.ObjectAnimator.ofFloat(cursorEffect, "rotation", 0f, 360f).apply {
                    duration = 4000
                    repeatCount = android.animation.ValueAnimator.INFINITE
                    interpolator = android.view.animation.LinearInterpolator()
                    start()
                }
            } else if (themeManager.isWin31Theme()) {
                // The VGA driver's hourglass
                cursorEffect.setImageResource(R.drawable.cursor_busy_31)
            } else {
                cursorEffect.setImageResource(R.drawable.cursor_busy)
            }
        }
    }

    // Switch cursor back to normal (pointer) state
    private fun setCursorNormal() {
        if (::cursorEffect.isInitialized) {
            // Stop any busy rotation animation
            busyCursorAnimator?.cancel()
            busyCursorAnimator = null
            cursorEffect.rotation = 0f
            applyCursorNormalDrawable()
        }
    }

    /**
     * Creates a WindowsDialog with the correct theme from the start to avoid re-inflation
     */
    fun createThemedWindowsDialog(): WindowsDialog {
        val theme = themeManager.getSelectedTheme()
        return WindowsDialog(this, initialTheme = theme)
    }

    /**
     * Shows a notification bubble with title and description
     * @param title The notification title (application name)
     * @param description The notification message
     */
    private fun showNotification(title: String, description: String, onTap: (() -> Unit)? = null) {
        // Cancel any pending hide runnable
        notificationHideRunnable?.let { notificationHandler.removeCallbacks(it) }

        // Set the text
        notificationTitle.text = title
        notificationText.text = description

        // Store the callback
        notificationTapCallback = onTap

        // Show the notification
        notificationBubble.visibility = View.VISIBLE

        // Auto-hide after 5 seconds
        notificationHideRunnable = Runnable {
            hideNotification()
            notificationTapCallback = null // Clear callback if not tapped
        }
        notificationHandler.postDelayed(notificationHideRunnable!!, 7000)

        playSound(if (themeManager.isWin7Theme()) R.raw.bubble_win7 else R.raw.bubble)
    }

    /**
     * Hides the notification bubble
     */
    private fun hideNotification() {
        notificationBubble.visibility = View.GONE
        notificationHideRunnable?.let { notificationHandler.removeCallbacks(it) }
        notificationHideRunnable = null
    }

    /**
     * Checks for app updates from remote config
     */
    private fun checkForUpdates(showCheckingNotification: Boolean = false) {
        Thread {
            try {
                val apiUrl = URL("https://api.github.com/repos/jovanovski/windowslauncher/releases/latest")
                val connection = apiUrl.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 10000
                connection.readTimeout = 10000

                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    connection.disconnect()

                    val gson = Gson()
                    val release = gson.fromJson(response, com.google.gson.JsonObject::class.java)

                    val latestTag = release.get("tag_name")?.asString ?: ""
                    val isPrerelease = release.get("prerelease")?.asBoolean ?: false

                    // Skip prereleases if you only want stable versions
                    if (isPrerelease) {
                        Log.d("MainActivity", "Skipping prerelease: $latestTag")
                        return@Thread
                    }

                    val downloadUrl = release.get("html_url")?.asString ?: ""

                    // Current app versionName (like "1.6" or "v1.6")
                    val currentVersionName = try {
                        val pInfo = packageManager.getPackageInfo(packageName, 0)
                        pInfo.versionName ?: ""
                    } catch (e: Exception) {
                        ""
                    }

                    Log.d("MainActivity", "Current version: $currentVersionName | Latest: $latestTag")

                    val latestNumeric = latestTag.trim().removePrefix("v").removePrefix("V")
                    val currentNumeric = currentVersionName.trim().removePrefix("v").removePrefix("V")

                    val updateAvailable = try {
                        compareVersions(latestNumeric, currentNumeric) > 0
                    } catch (e: Exception) {
                        latestNumeric != currentNumeric // fallback simple check
                    }

                    if (updateAvailable) {
                        runOnUiThread {
                            updateDownloadLink = downloadUrl
                            updateIcon.visibility = View.VISIBLE

                            showNotification(
                                "Windows Update",
                                "A new version ($latestTag) is available. Tap to download."
                            ) {
                                if (downloadUrl.isNotEmpty()) {
                                    try {
//                                        val intent = Intent(Intent.ACTION_VIEW, downloadUrl.toUri())
//                                        startActivity(intent)
                                        showInternetExplorerDialog(downloadUrl)
                                    } catch (e: Exception) {
                                        Log.e("MainActivity", "Error opening link", e)
                                    }
                                }
                            }
                        }
                    } else {
                        Log.d("MainActivity", "No update available")
                        if (showCheckingNotification) {
                            runOnUiThread {
                                showNotification("Up to date", "No new updates available")
                            }
                        }
                    }
                } else {
                    connection.disconnect()
                    Log.w("MainActivity", "GitHub API failed: ${connection.responseCode}")
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error checking for updates", e)
            }
        }.start()
    }

    /**
     * Simple semantic version comparator (e.g., 1.7.0 > 1.6)
     */
    private fun compareVersions(v1: String, v2: String): Int {
        val parts1 = v1.split(".", "-")
        val parts2 = v2.split(".", "-")
        val len = maxOf(parts1.size, parts2.size)
        for (i in 0 until len) {
            val a = parts1.getOrNull(i)?.toIntOrNull() ?: 0
            val b = parts2.getOrNull(i)?.toIntOrNull() ?: 0
            if (a != b) return a.compareTo(b)
        }
        return 0
    }


    /**
     * Starts the periodic update checker
     */
    private fun startUpdateChecker() {
        // Check immediately on launch
        checkForUpdates()

        // Set up recurring check every hour
        updateCheckRunnable = object : Runnable {
            override fun run() {
                checkForUpdates()
                updateCheckHandler.postDelayed(this, UPDATE_CHECK_INTERVAL)
            }
        }
        updateCheckHandler.postDelayed(updateCheckRunnable!!, UPDATE_CHECK_INTERVAL)
    }

    /**
     * Stops the periodic update checker
     */
    private fun stopUpdateChecker() {
        updateCheckRunnable?.let { updateCheckHandler.removeCallbacks(it) }
        updateCheckRunnable = null
    }

    private fun Int.dpToPx(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }

    private fun applyWallpaperToDevice(wallpaperItem: WallpaperItem, setHomeScreen: Boolean, setLockScreen: Boolean) {
        try {
            val wallpaperManager = android.app.WallpaperManager.getInstance(this)

            // Load the wallpaper drawable
            val drawable = if (wallpaperItem.filePath != null) {
                // Load from assets
                val inputStream = assets.open(wallpaperItem.filePath)
                val loadedDrawable = Drawable.createFromStream(inputStream, wallpaperItem.filePath)
                inputStream.close()
                loadedDrawable
            } else {
                wallpaperItem.drawable
            }

            if (drawable != null) {
                // Convert drawable to bitmap
                val bitmap = when (drawable) {
                    is android.graphics.drawable.BitmapDrawable -> {
                        drawable.bitmap
                    }
                    else -> {
                        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 1080
                        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 1920
                        val bitmap = createBitmap(width, height)
                        val canvas = Canvas(bitmap)
                        drawable.setBounds(0, 0, canvas.width, canvas.height)
                        drawable.draw(canvas)
                        bitmap
                    }
                }

                // Set wallpaper based on selected options
                // Android 7.0+ supports separate home and lock screen wallpapers
                if (setHomeScreen && setLockScreen) {
                    wallpaperManager.setBitmap(bitmap, null, true, android.app.WallpaperManager.FLAG_SYSTEM or android.app.WallpaperManager.FLAG_LOCK)
                } else if (setHomeScreen) {
                    wallpaperManager.setBitmap(bitmap, null, true, android.app.WallpaperManager.FLAG_SYSTEM)
                } else if (setLockScreen) {
                    wallpaperManager.setBitmap(bitmap, null, true, android.app.WallpaperManager.FLAG_LOCK)
                }

                Log.d("MainActivity", "Successfully set device wallpaper: home=$setHomeScreen, lock=$setLockScreen")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to set device wallpaper", e)
        }
    }

    private fun applyWallpaperToDeviceFromDrawable(drawable: Drawable, setHomeScreen: Boolean, setLockScreen: Boolean) {
        try {
            val wallpaperManager = android.app.WallpaperManager.getInstance(this)

            // Convert drawable to bitmap
            val bitmap = when (drawable) {
                is android.graphics.drawable.BitmapDrawable -> {
                    drawable.bitmap
                }
                else -> {
                    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 1080
                    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 1920
                    val bitmap = createBitmap(width, height)
                    val canvas = Canvas(bitmap)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bitmap
                }
            }

            // Set wallpaper based on selected options
            // Android 7.0+ supports separate home and lock screen wallpapers
            if (setHomeScreen && setLockScreen) {
                wallpaperManager.setBitmap(bitmap, null, true, android.app.WallpaperManager.FLAG_SYSTEM or android.app.WallpaperManager.FLAG_LOCK)
            } else if (setHomeScreen) {
                wallpaperManager.setBitmap(bitmap, null, true, android.app.WallpaperManager.FLAG_SYSTEM)
            } else if (setLockScreen) {
                wallpaperManager.setBitmap(bitmap, null, true, android.app.WallpaperManager.FLAG_LOCK)
            }

            Log.d("MainActivity", "Successfully set device wallpaper from drawable: home=$setHomeScreen, lock=$setLockScreen")

        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to set device wallpaper from drawable", e)
        }
    }

}