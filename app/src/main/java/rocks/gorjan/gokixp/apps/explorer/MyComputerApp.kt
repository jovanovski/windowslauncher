package rocks.gorjan.gokixp.apps.explorer

import android.content.Context
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import rocks.gorjan.gokixp.MainActivity
import rocks.gorjan.gokixp.R
import rocks.gorjan.gokixp.theme.AppTheme
import rocks.gorjan.gokixp.theme.ThemeManager
import java.io.File

/**
 * My Computer file browser app
 * Read-only file explorer that uses the Windows Explorer UI
 */
class MyComputerApp(
    private val context: Context,
    private val theme: AppTheme,
    private val themeManager: ThemeManager,
    private val onSoundPlay: (String) -> Unit,
    private val onUpdateWindowTitle: (String) -> Unit,
    private val onSetCursorBusy: () -> Unit,
    private val onSetCursorNormal: () -> Unit,
    private val onShowDialog: (rocks.gorjan.gokixp.apps.dialogbox.DialogType, String) -> Unit,
    private val onShowContextMenu: (List<rocks.gorjan.gokixp.ContextMenuItem>, Float, Float) -> Unit,
    private val onShowRenameDialog: (File, (String) -> Unit) -> Unit,
    private val onShowConfirmDialog: (String, String, () -> Unit) -> Unit,
    private val onLaunchSystemApp: (String) -> Unit,
    private val getSystemAppIcon: (String) -> android.graphics.drawable.Drawable?,
    private val getSystemAppsList: () -> List<Pair<String?, String>>,  // Returns list of (name, packageName)
    private val getFolderIcon: (File, Boolean) -> android.graphics.drawable.Drawable? = { _, _ -> null },
    private val onChangeFolderIcon: (File, () -> Unit) -> Unit = { _, _ -> },
    private val onFolderMoved: (File, File) -> Unit = { _, _ -> },
    private val onFolderDeleted: (File) -> Unit = { _ -> }
) {
    companion object {
        private const val TAG = "MyComputerApp"
        private const val MY_COMPUTER_ROOT = "MY_COMPUTER_ROOT"  // Virtual root path
        private const val WINDOWS_FOLDER_NAME = "WINDOWS"  // Virtual Windows folder
        private const val WIN31_TITLE = "File Manager"
    }

    // Track if we're in the virtual WINDOWS folder
    private var isInWindowsFolder = false

    // Windows 3.1 is File Manager: no My Computer above the drives, a ".." entry to go up,
    // the path in the directory window's caption and a drive bar to change drives with.
    private val isWin31 = theme is AppTheme.Windows31

    // Cache system apps list and icons to avoid repeated expensive calls
    private var cachedSystemApps: List<Pair<String?, String>>? = null
    private val cachedSystemAppIcons = mutableMapOf<String, android.graphics.drawable.Drawable?>()

    // Navigation state - stores path and whether it's the WINDOWS folder
    private data class HistoryEntry(val path: File?, val isWindowsFolder: Boolean = false)
    private var currentPath: File? = null  // null means we're at My Computer root
    private val navigationHistory = mutableListOf<HistoryEntry>()
    private var historyIndex = -1

    // Clipboard state for copy/cut/paste
    private var clipboardFile: File? = null
    private var clipboardOperation: ClipboardOperation? = null

    enum class ClipboardOperation {
        COPY,
        CUT
    }

    // UI references
    private var folderIconsGrid: GridView? = null
    private var folderNameSmall: TextView? = null
    private var folderNameLarge: TextView? = null
    private var folderIconSmall: ImageView? = null
    private var folderIconLarge: ImageView? = null
    private var explorerNumberOfItems: TextView? = null
    private var backButton: View? = null
    private var forwardButton: View? = null
    private var upButton: View? = null

    // Selection tracking
    private var currentSelectedView: View? = null
    private var currentAdapter: FileSystemAdapter? = null

    /**
     * Set up callback to clear selection when context menu is hidden
     */
    fun setupContextMenuCallback(contextMenu: rocks.gorjan.gokixp.ContextMenuView) {
        contextMenu.setOnMenuHiddenListener {
            currentAdapter?.clearSelection()
        }
    }

    /**
     * Initialize the app UI
     */
    fun setupApp(contentView: View): View {
        // Get references to views
        folderIconsGrid = contentView.findViewById(R.id.folder_icons_grid)
        folderNameSmall = contentView.findViewById(R.id.folder_name_small)
        folderNameLarge = contentView.findViewById(R.id.folder_name_large)
        folderIconSmall = contentView.findViewById(R.id.folder_icon_small)
        folderIconLarge = contentView.findViewById(R.id.folder_icon_large)
        explorerNumberOfItems = contentView.findViewById(R.id.explorer_number_of_items)
        backButton = contentView.findViewById(R.id.back_button)
        forwardButton = contentView.findViewById(R.id.forward_button)
        upButton = contentView.findViewById(R.id.up_button)

        // Setup navigation buttons
        backButton?.setOnClickListener {
            onSoundPlay("click")
            navigateBack()
        }

        forwardButton?.setOnClickListener {
            onSoundPlay("click")
            navigateForward()
        }

        upButton?.setOnClickListener {
            onSoundPlay("click")
            navigateUp()
        }

        // Setup touch listener on GridView to handle long-press on empty space
        var longPressHandler: android.os.Handler? = null
        var longPressRunnable: Runnable? = null
        var touchDownX = 0f
        var touchDownY = 0f

        folderIconsGrid?.setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    touchDownX = event.rawX
                    touchDownY = event.rawY

                    // Check if touch is on an empty space (not on a child view)
                    // Don't show context menu in WINDOWS folder (virtual folder with no file operations)
                    val gridView = view as? GridView
                    if (gridView != null) {
                        val position = gridView.pointToPosition(event.x.toInt(), event.y.toInt())
                        if (position == GridView.INVALID_POSITION && currentPath != null && !isInWindowsFolder) {
                            // Touch is on empty space, start long-press timer
                            longPressRunnable = Runnable {
                                rocks.gorjan.gokixp.Helpers.performHapticFeedback(context)
                                showEmptySpaceContextMenu(touchDownX, touchDownY)
                            }
                            longPressHandler = android.os.Handler(android.os.Looper.getMainLooper())
                            longPressHandler?.postDelayed(longPressRunnable!!, 500)
                        }
                    }
                    false
                }
                android.view.MotionEvent.ACTION_UP,
                android.view.MotionEvent.ACTION_CANCEL -> {
                    // Cancel long-press if finger lifted
                    longPressRunnable?.let { longPressHandler?.removeCallbacks(it) }
                    longPressRunnable = null
                    longPressHandler = null

                    // Clear selection when tapping on empty space
                    val gridView = view as? GridView
                    if (gridView != null && event.action == android.view.MotionEvent.ACTION_UP) {
                        val position = gridView.pointToPosition(event.x.toInt(), event.y.toInt())
                        if (position == GridView.INVALID_POSITION) {
                            currentAdapter?.clearSelection()
                        }
                    }
                    false
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    // Cancel long-press if finger moved too far
                    val deltaX = Math.abs(event.rawX - touchDownX)
                    val deltaY = Math.abs(event.rawY - touchDownY)
                    if (deltaX > 10 || deltaY > 10) {
                        longPressRunnable?.let { longPressHandler?.removeCallbacks(it) }
                        longPressRunnable = null
                        longPressHandler = null
                    }
                    false
                }
                else -> false
            }
        }

        if (isWin31) setupWin31FileManager(contentView)

        // Load initial view (My Computer root with drives; File Manager opens on C:)
        navigateToDirectory(if (isWin31) Environment.getExternalStorageDirectory() else null, addToHistory = true)
        onSoundPlay("click")
        return contentView
    }

    /**
     * Navigate to a specific directory (null = My Computer root)
     */
    private fun navigateToDirectory(directory: File?, addToHistory: Boolean = true) {
        // Validate if not null
        if (directory != null && (!directory.exists() || !directory.isDirectory)) {
            Log.e(TAG, "Invalid directory: ${directory.absolutePath}")
            return
        }

        // Reset WINDOWS folder state when navigating to a real directory
        isInWindowsFolder = false
        currentPath = directory

        // Add to navigation history
        if (addToHistory) {
            // Remove any forward history if we're navigating to a new location
            if (historyIndex < navigationHistory.size - 1) {
                navigationHistory.subList(historyIndex + 1, navigationHistory.size).clear()
            }
            navigationHistory.add(HistoryEntry(directory, isWindowsFolder = false))
            historyIndex = navigationHistory.size - 1
        }

        // Update UI
        updateFolderDisplay()
        loadDirectoryContents()
    }

    /**
     * Navigate back in history
     */
    private fun navigateBack() {
        if (historyIndex > 0) {
            historyIndex--
            val entry = navigationHistory[historyIndex]
            currentPath = entry.path
            isInWindowsFolder = entry.isWindowsFolder
            onSoundPlay("click")
            updateFolderDisplay()
            loadDirectoryContents()
        }
    }

    /**
     * Check if the browser can navigate back in history (public API for gesture handling)
     */
    fun canNavigateBack(): Boolean {
        return historyIndex > 0
    }

    /**
     * Navigate back in browser history (public API for gesture handling)
     */
    fun navigateBackPublic() {
        navigateBack()
    }

    /**
     * Navigate forward in history
     */
    private fun navigateForward() {
        if (historyIndex < navigationHistory.size - 1) {
            historyIndex++
            val entry = navigationHistory[historyIndex]
            currentPath = entry.path
            isInWindowsFolder = entry.isWindowsFolder
            updateFolderDisplay()
            loadDirectoryContents()
        }
    }

    /**
     * Navigate up to parent directory
     */
    private fun navigateUp() {
        // If at My Computer root, can't go up
        if (currentPath == null) {
            Log.d(TAG, "Already at My Computer root, cannot navigate up")
            return
        }

        val rootDirectory = Environment.getExternalStorageDirectory()

        // If in WINDOWS folder, go back to C: drive root
        if (isInWindowsFolder) {
            Log.d(TAG, "Navigating up from WINDOWS folder to C: drive")
            isInWindowsFolder = false
            navigateToDirectory(rootDirectory, addToHistory = true)
            return
        }

        // File Manager has nothing above a drive's root
        if (isWin31 && currentPath == rootDirectory) return

        // If at internal storage root, go to My Computer root
        if (currentPath == rootDirectory) {
            Log.d(TAG, "Navigating up to My Computer root")
            navigateToDirectory(null, addToHistory = true)
            return
        }

        val parent = currentPath?.parentFile
        if (parent != null && parent.exists()) {
            // Don't allow going above internal storage root
            if (parent.absolutePath.length < rootDirectory.absolutePath.length) {
                Log.d(TAG, "Cannot navigate above internal storage root, going to My Computer root")
                navigateToDirectory(if (isWin31) rootDirectory else null, addToHistory = true)
                return
            }
            navigateToDirectory(parent, addToHistory = true)
        }
    }

    /**
     * Update the folder name and icon display
     */
    private fun updateFolderDisplay() {
        // Windows 7 dropped the "My"
        val computerName = if (theme is AppTheme.Windows7) "Computer" else "My Computer"
        val displayName = when {
            currentPath == null -> computerName
            isInWindowsFolder -> WINDOWS_FOLDER_NAME
            currentPath == Environment.getExternalStorageDirectory() -> "Local Disk (C:)"
            else -> currentPath!!.name
        }

        // For the small folder name (address bar), show full Windows-style path
        val pathDisplayName = when {
            currentPath == null -> computerName
            isInWindowsFolder -> "C:\\$WINDOWS_FOLDER_NAME"
            else -> getWindowsStylePath(currentPath!!)
        }

        if (isWin31) {
            // The directory window's caption is its path and the files it shows; the window
            // around it is File Manager
            folderNameSmall?.text = pathDisplayName.removeSuffix("\\") + "\\*.*"
            onUpdateWindowTitle(WIN31_TITLE)
            return
        }

        // Update small folder name with full path (in address bar)
        folderNameSmall?.text = pathDisplayName

        // Update large folder name (in Windows 98 left panel)
        folderNameLarge?.text = displayName

        // Update window title
        onUpdateWindowTitle(displayName)

        updateFolderIcons()
    }

    /**
     * Update the folder icons (both small and large)
     * Use My Computer icon when at root, otherwise the folder's own icon or the theme's
     */
    private fun updateFolderIcons() {
        val own = currentPath?.takeIf { !isInWindowsFolder }?.let { getFolderIcon(it, false) }
        if (own != null) {
            folderIconSmall?.setImageDrawable(own)
            folderIconLarge?.setImageDrawable(own)
            return
        }
        val iconRes = if (currentPath == null) {
            themeManager.getMyComputerIcon()
        } else {
            themeManager.getFolderIconRes(theme)
        }
        folderIconSmall?.setImageResource(iconRes)
        folderIconLarge?.setImageResource(iconRes)
    }

    /**
     * Convert Android file path to Windows-style path
     * Internal storage root -> C:\
     * Subdirectories -> C:\folder\subfolder
     */
    private fun getWindowsStylePath(file: File): String {
        val rootDirectory = Environment.getExternalStorageDirectory()

        return if (file == rootDirectory) {
            "C:\\"
        } else {
            val relativePath = file.absolutePath.removePrefix(rootDirectory.absolutePath)
            "C:" + relativePath.replace("/", "\\")
        }
    }

    /**
     * Load and display directory contents
     */
    private fun loadDirectoryContents() {
        // Clear selection when loading new directory
        clearSelection()

        // Set cursor to busy while loading
        onSetCursorBusy()

        // Load files in background thread
        Thread {
            try {
                val items = if (currentPath == null) {
                    // At My Computer root - show virtual drives
                    val dummyFile = Environment.getExternalStorageDirectory()
                    listOf(
                        FileSystemItem.createDrive("3.5 Floppy (A:)", DriveType.FLOPPY, dummyFile),
                        FileSystemItem.createDrive("Local Disk (C:)", DriveType.LOCAL_DISK, dummyFile),
                        FileSystemItem.createDrive("Compact Disc (D:)", DriveType.OPTICAL, dummyFile)
                    )
                } else if (isInWindowsFolder) {
                    // In virtual WINDOWS folder - show system app shortcuts
                    getSystemAppShortcuts()
                } else {
                    // In a real directory - show files and folders
                    val files = currentPath?.listFiles()?.toList() ?: emptyList()

                    // Filter out hidden files (files starting with a dot)
                    val visibleFiles = files.filter { !it.name.startsWith(".") }

                    // Sort: directories first, then by name
                    val sortedFiles = visibleFiles.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))

                    // Convert to FileSystemItem
                    val fileItems = sortedFiles.map { FileSystemItem.from(it) }

                    // If at internal storage root, inject WINDOWS virtual folder at the top
                    val rootDirectory = Environment.getExternalStorageDirectory()
                    if (currentPath == rootDirectory) {
                        val windowsFolder = FileSystemItem.createVirtualFolder(WINDOWS_FOLDER_NAME, rootDirectory)
                        listOf(windowsFolder) + fileItems
                    } else {
                        fileItems
                    }
                }

                // A File Manager directory window starts with ".." everywhere but a drive's root
                val rootDirectory = Environment.getExternalStorageDirectory()
                val listed = if (isWin31 && currentPath != null && (isInWindowsFolder || currentPath != rootDirectory)) {
                    listOf(FileSystemItem.createParentLink(currentPath!!)) + items
                } else items

                // Folders may carry icons of their own: decode them here, not while the list scrolls
                if (currentPath != null && !isInWindowsFolder) {
                    getFolderIcon(currentPath!!, true)
                    listed.filter { it.isDirectory && !it.isVirtualFolder && !it.isParentLink }
                        .forEach { getFolderIcon(it.file, true) }
                }

                // Update UI on main thread
                (context as? android.app.Activity)?.runOnUiThread {
                    try {
                        // Create adapter and set to GridView
                        val adapter = FileSystemAdapter(
                            context = context,
                            items = listed,
                            theme = theme,
                            themeManager = themeManager,
                            onItemClick = { item, view ->
                                handleItemClick(item, view)
                            },
                            onItemLongClick = { item, x, y ->
                                showFileContextMenu(item, x, y)
                            },
                            isFileCut = { file ->
                                isFileCut(file)
                            },
                            getShortcutIcon = { packageName ->
                                getCachedSystemAppIcon(packageName)
                            },
                            getFolderIcon = { dir -> getFolderIcon(dir, false) }
                        )

                        // Store reference to adapter
                        currentAdapter = adapter
                        folderIconsGrid?.adapter = adapter
                        if (!isWin31) updateFolderIcons()

                        // Update item count
                        explorerNumberOfItems?.text = if (isWin31) {
                            String.format("Total %,d file(s) (%,d bytes)", items.size, items.sumOf { it.size })
                        } else "${items.size} items"

                        // Restore cursor to normal after UI updates
                        onSetCursorNormal()

                    } catch (e: Exception) {
                        Log.e(TAG, "Error updating UI: ${e.message}", e)
                        explorerNumberOfItems?.text = "0 items"
                        onSetCursorNormal()
                    }
                }

            } catch (e: SecurityException) {
                Log.e(TAG, "Permission denied reading directory: ${currentPath?.absolutePath ?: "My Computer"}", e)
                (context as? android.app.Activity)?.runOnUiThread {
                    explorerNumberOfItems?.text = "0 items"
                    onSetCursorNormal()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error reading directory: ${currentPath?.absolutePath ?: "My Computer"}", e)
                (context as? android.app.Activity)?.runOnUiThread {
                    explorerNumberOfItems?.text = "0 items"
                    onSetCursorNormal()
                }
            }
        }.start()
    }

    /**
     * Handle click on a file or folder
     */
    private fun handleItemClick(item: FileSystemItem, view: View) {
        onSoundPlay("click")

        // Clear selection on any click
        currentAdapter?.clearSelection()

        if (item.isParentLink) {
            navigateUp()
        } else if (item.isDrive) {
            // Handle drive clicks
            when (item.driveType) {
                DriveType.LOCAL_DISK -> {
                    // Navigate to internal storage
                    isInWindowsFolder = false
                    navigateToDirectory(Environment.getExternalStorageDirectory(), addToHistory = true)
                }
                DriveType.FLOPPY -> {
                    // Play floppy read sound with busy cursor and show error
                    playDriveSound(R.raw.floppy_read, rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR, "A:/ is not accessible", timeout = 3000)
                }
                DriveType.OPTICAL -> {
                    // Play CD spin sound with busy cursor and show error
                    playDriveSound(R.raw.cd_spin, rocks.gorjan.gokixp.apps.dialogbox.DialogType.WARNING, "Please insert a disk into drive D:", timeout = 3000)
                }
                null -> Log.e(TAG, "Drive item with null drive type")
            }
        } else if (item.isVirtualFolder && item.name == WINDOWS_FOLDER_NAME) {
            // Navigate to virtual WINDOWS folder
            navigateToWindowsFolder()
        } else if (item.isShortcut) {
            // Launch system app
            item.shortcutPackageName?.let { packageName ->
                onLaunchSystemApp(packageName)
            }
        } else if (item.isDirectory) {
            // Navigate into directory
            isInWindowsFolder = false
            navigateToDirectory(item.file, addToHistory = true)
        } else {
            // Open file with default app
            openFile(item.file)
        }
    }

    /**
     * Select a file and deselect all others
     */
    private fun selectFile(view: View) {
        // Deselect previously selected view
        currentSelectedView?.isSelected = false

        // Select the new view
        view.isSelected = true
        currentSelectedView = view
    }

    /**
     * Clear all selections
     */
    private fun clearSelection() {
        currentSelectedView?.isSelected = false
        currentSelectedView = null
    }

    // The open-with rules live in FileOpener, so a file opens the same way here as it does
    // in My Briefcase.
    private fun isAudioFile(file: File): Boolean = FileOpener.isAudio(file)

    private fun isVideoFile(file: File): Boolean = FileOpener.isVideo(file)

    private fun isImageFile(file: File): Boolean = FileOpener.isImage(file)

    /**
     * Open a file - audio files open in Winamp, video files open in WMP, images open in Photo
     * Viewer, others use an external app
     */
    private fun openFile(file: File) = FileOpener.open(context, file)

    /**
     * Open a picture in Paint, for editing rather than looking at
     */
    private fun openFileInPaint(file: File) {
        val mainActivity = context as? MainActivity
        mainActivity?.openPaint(file.absolutePath)
    }

    /**
     * Open a file with the default system app
     */
    private fun openFileInExternalApp(file: File) = FileOpener.openExternally(context, file)

    /**
     * Play drive sound effect with busy cursor and optionally show dialog
     */
    private fun playDriveSound(
        soundResId: Int,
        dialogType: rocks.gorjan.gokixp.apps.dialogbox.DialogType? = null,
        message: String? = null,
        timeout: Long? = null
    ) {
        // Set cursor to busy
        onSetCursorBusy()

        try {
            // Create MediaPlayer for the drive sound
            val mediaPlayer = android.media.MediaPlayer.create(context, soundResId)

            // Set listener to restore cursor when sound finishes
            mediaPlayer.setOnCompletionListener {
                onSetCursorNormal()
                it.release()
            }

            if(dialogType != null && message != null && timeout != null) {
                Handler(Looper.getMainLooper()).postDelayed({
                    onShowDialog(dialogType, message)
                }, timeout)
            }

            // Set listener to restore cursor on error
            mediaPlayer.setOnErrorListener { mp, _, _ ->
                onSetCursorNormal()
                mp.release()
                true
            }

            // Start playing
            mediaPlayer.start()

        } catch (e: Exception) {
            Log.e(TAG, "Error playing drive sound", e)
            onSetCursorNormal()
        }
    }

    /**
     * Show context menu for a file or folder
     */
    private fun showFileContextMenu(item: FileSystemItem, x: Float, y: Float) {
        val file = item.file
        val isAudio = !item.isDirectory && isAudioFile(file)
        val isVideo = !item.isDirectory && isVideoFile(file)
        val isImage = !item.isDirectory && isImageFile(file)

        val menuItems = mutableListOf<rocks.gorjan.gokixp.ContextMenuItem>()

        // Add "Open" option
        menuItems.add(
            rocks.gorjan.gokixp.ContextMenuItem(
                title = "Open",
                isEnabled = true,
                action = {
                    currentAdapter?.clearSelection()
                    if (item.isDirectory) {
                        navigateToDirectory(file, addToHistory = true)
                    } else {
                        openFile(file)
                    }
                }
            )
        )

        // Add "Edit", which is what a picture has instead of a second way of looking at it
        if (isImage) {
            menuItems.add(
                rocks.gorjan.gokixp.ContextMenuItem(
                    title = "Edit",
                    isEnabled = true,
                    action = {
                        currentAdapter?.clearSelection()
                        openFileInPaint(file)
                    }
                )
            )
        }

        // Add "Open in External App" for audio, video, and image files
        if (isAudio || isVideo || isImage) {
            menuItems.add(
                rocks.gorjan.gokixp.ContextMenuItem(
                    title = "Open in External App",
                    isEnabled = true,
                    action = {
                        currentAdapter?.clearSelection()
                        openFileInExternalApp(file)
                    }
                )
            )
        }

        // "Send To" is where a file goes somewhere rather than opens - and the Briefcase is
        // the one place on this phone that means another computer.
        if (!item.isDirectory) {
            menuItems.add(
                rocks.gorjan.gokixp.ContextMenuItem(
                    title = "Send To My Briefcase",
                    isEnabled = true,
                    action = {
                        currentAdapter?.clearSelection()
                        rocks.gorjan.gokixp.apps.briefcase.Briefcase.get(context).addFile(file) { result ->
                            result.onSuccess { saved ->
                                onShowDialog(
                                    rocks.gorjan.gokixp.apps.dialogbox.DialogType.INFORMATION,
                                    "'$saved' is in My Briefcase."
                                )
                            }
                            result.onFailure { error ->
                                onShowDialog(
                                    rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                                    error.message ?: "That file could not be put in the Briefcase."
                                )
                            }
                        }
                    }
                )
            )
        }

        if (item.isDirectory) {
            menuItems.add(
                rocks.gorjan.gokixp.ContextMenuItem(
                    title = "Change Icon",
                    isEnabled = true,
                    action = {
                        currentAdapter?.clearSelection()
                        onChangeFolderIcon(file) {
                            // The reload decodes the new icon on its worker thread
                            loadDirectoryContents()
                        }
                    }
                )
            )
        }

        // Separator after Open options
        menuItems.add(rocks.gorjan.gokixp.ContextMenuItem("", isEnabled = false))

        // Add Copy, Cut, Rename, Delete
        menuItems.addAll(listOf(
            rocks.gorjan.gokixp.ContextMenuItem(
                title = "Copy",
                isEnabled = true,
                action = {
                    copyToClipboard(file)
                    currentAdapter?.clearSelection()
                }
            ),
            rocks.gorjan.gokixp.ContextMenuItem(
                title = "Cut",
                isEnabled = true,
                action = {
                    cutToClipboard(file)
                    currentAdapter?.clearSelection()
                }
            ),
            rocks.gorjan.gokixp.ContextMenuItem("", isEnabled = false), // Separator
            rocks.gorjan.gokixp.ContextMenuItem(
                title = "Rename",
                isEnabled = true,
                action = {
                    currentAdapter?.clearSelection()
                    onShowRenameDialog(file) { newName ->
                        if (item.isDirectory) {
                            renameFolder(file, newName)
                        } else {
                            renameFile(file, newName)
                        }
                    }
                }
            ),
            rocks.gorjan.gokixp.ContextMenuItem(
                title = "Delete",
                isEnabled = true,
                action = {
                    currentAdapter?.clearSelection()
                    if (item.isDirectory) {
                        deleteFolder(file)
                    } else {
                        deleteFile(file)
                    }
                }
            )
        ))

        onShowContextMenu(menuItems, x, y)
    }

    /**
     * Rename a file
     */
    private fun renameFile(file: File, newName: String) {
        try {
            val newFile = File(file.parent, newName)
            if (file.renameTo(newFile)) {
                // Refresh the current directory to show the renamed file
                loadDirectoryContents()
            } else {
                onShowDialog(
                    rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                    "Could not rename file"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error renaming file", e)
            onShowDialog(
                rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                "Error: ${e.message}"
            )
        }
    }

    /**
     * Rename a folder
     */
    private fun renameFolder(folder: File, newName: String) {
        try {
            val newFolder = File(folder.parent, newName)
            if (folder.renameTo(newFolder)) {
                onFolderMoved(folder, newFolder)
                // Refresh the current directory to show the renamed folder
                loadDirectoryContents()
            } else {
                onShowDialog(
                    rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                    "Could not rename folder"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error renaming folder", e)
            onShowDialog(
                rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                "Error: ${e.message}"
            )
        }
    }

    /**
     * Delete a file
     */
    private fun deleteFile(file: File) {
        onShowConfirmDialog(
            "Delete File",
            "Are you sure you want to delete '${file.name}'?"
        ) {
            try {
                if (file.delete()) {
                    // Refresh the current directory to show the file is gone
                    loadDirectoryContents()
                } else {
                    onShowDialog(
                        rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                        "Could not delete file"
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting file", e)
                onShowDialog(
                    rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                    "Error: ${e.message}"
                )
            }
        }
    }

    /**
     * Delete a folder (recursively if not empty)
     */
    private fun deleteFolder(folder: File) {
        val fileCount = folder.listFiles()?.size ?: 0
        val message = if (fileCount > 0) {
            "Are you sure you want to delete '${folder.name}' and all its contents? ($fileCount items)"
        } else {
            "Are you sure you want to delete '${folder.name}'?"
        }

        onShowConfirmDialog(
            "Delete Folder",
            message
        ) {
            try {
                if (deleteRecursive(folder)) {
                    onFolderDeleted(folder)
                    // Refresh the current directory to show the folder is gone
                    loadDirectoryContents()
                } else {
                    onShowDialog(
                        rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                        "Could not delete folder"
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting folder", e)
                onShowDialog(
                    rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                    "Error: ${e.message}"
                )
            }
        }
    }

    /**
     * Recursively delete a folder and its contents
     */
    private fun deleteRecursive(file: File): Boolean {
        if (file.isDirectory) {
            val children = file.listFiles()
            if (children != null) {
                for (child in children) {
                    if (!deleteRecursive(child)) {
                        return false
                    }
                }
            }
        }
        return file.delete()
    }

    /**
     * Show context menu for empty space (whitespace) in the grid
     */
    private fun showEmptySpaceContextMenu(x: Float, y: Float) {
        val menuItems = listOf(
            rocks.gorjan.gokixp.ContextMenuItem(
                title = "New Folder",
                isEnabled = true,
                action = {
                    showNewFolderDialog()
                }
            ),
            rocks.gorjan.gokixp.ContextMenuItem(
                title = "Paste",
                isEnabled = clipboardFile != null && clipboardOperation != null,
                action = {
                    pasteFromClipboard()
                }
        ),
        )

        onShowContextMenu(menuItems, x, y)
    }

    /**
     * Show dialog to create a new folder
     */
    private fun showNewFolderDialog() {
        val dummyFile = File(currentPath, "New Folder")
        onShowRenameDialog(dummyFile) { folderName ->
            createNewFolder(folderName)
        }
    }

    /**
     * Create a new folder in the current directory
     */
    private fun createNewFolder(folderName: String) {
        if (currentPath == null) {
            onShowDialog(
                rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                "Cannot create folder at this location"
            )
            return
        }

        try {
            val newFolder = File(currentPath, folderName)

            if (newFolder.exists()) {
                onShowDialog(
                    rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                    "A file or folder with this name already exists"
                )
                return
            }

            if (newFolder.mkdir()) {
                // Refresh the current directory to show the new folder
                loadDirectoryContents()
            } else {
                onShowDialog(
                    rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                    "Could not create folder"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error creating folder", e)
            onShowDialog(
                rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                "Error: ${e.message}"
            )
        }
    }

    /**
     * Copy a file/folder to clipboard
     */
    private fun copyToClipboard(file: File) {
        clipboardFile = file
        clipboardOperation = ClipboardOperation.COPY
        // Refresh to update UI (no opacity change for copy)
        loadDirectoryContents()
    }

    /**
     * Cut a file/folder to clipboard
     */
    private fun cutToClipboard(file: File) {
        clipboardFile = file
        clipboardOperation = ClipboardOperation.CUT
        // Refresh to update UI with opacity change
        loadDirectoryContents()
    }

    /**
     * Paste from clipboard to current directory
     */
    private fun pasteFromClipboard() {
        val sourceFile = clipboardFile ?: return
        val operation = clipboardOperation ?: return
        val destDir = currentPath ?: return

        val destFile = File(destDir, sourceFile.name)

        // Check if destination already exists
        if (destFile.exists()) {
            onShowConfirmDialog(
                "Overwrite",
                "A file or folder named '${sourceFile.name}' already exists. Do you want to overwrite it?"
            ) {
                performPaste(sourceFile, destFile, operation)
            }
        } else {
            performPaste(sourceFile, destFile, operation)
        }
    }

    /**
     * Perform the actual paste operation
     */
    private fun performPaste(sourceFile: File, destFile: File, operation: ClipboardOperation) {
        try {
            when (operation) {
                ClipboardOperation.COPY -> {
                    if (sourceFile.isDirectory) {
                        copyDirectoryRecursive(sourceFile, destFile)
                    } else {
                        sourceFile.copyTo(destFile, overwrite = true)
                    }
                }
                ClipboardOperation.CUT -> {
                    if (sourceFile.renameTo(destFile)) {
                        if (destFile.isDirectory) onFolderMoved(sourceFile, destFile)
                        // Clear clipboard after successful cut
                        clipboardFile = null
                        clipboardOperation = null
                    } else {
                        onShowDialog(
                            rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                            "Could not move file or folder"
                        )
                        return
                    }
                }
            }

            // Refresh directory to show the pasted item
            loadDirectoryContents()

        } catch (e: Exception) {
            Log.e(TAG, "Error pasting file/folder", e)
            onShowDialog(
                rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR,
                "Error: ${e.message}"
            )
        }
    }

    /**
     * Recursively copy a directory
     */
    private fun copyDirectoryRecursive(source: File, dest: File) {
        if (source.isDirectory) {
            if (!dest.exists()) {
                dest.mkdir()
            }
            val children = source.listFiles()
            if (children != null) {
                for (child in children) {
                    copyDirectoryRecursive(child, File(dest, child.name))
                }
            }
        } else {
            source.copyTo(dest, overwrite = true)
        }
    }

    /**
     * Reset clipboard (call when window reopens)
     */
    fun resetClipboard() {
        clipboardFile = null
        clipboardOperation = null
    }

    /**
     * Check if a file is currently cut (for opacity change)
     */
    fun isFileCut(file: File): Boolean {
        return clipboardFile?.absolutePath == file.absolutePath &&
               clipboardOperation == ClipboardOperation.CUT
    }

    /**
     * Get cached system app icon (avoids repeated expensive calls to MainActivity)
     */
    private fun getCachedSystemAppIcon(packageName: String): android.graphics.drawable.Drawable? {
        return cachedSystemAppIcons.getOrPut(packageName) {
            getSystemAppIcon(packageName)
        }
    }

    /**
     * Get system app shortcuts for the WINDOWS folder
     * Uses the system apps list from MainActivity (cached to avoid expensive repeated calls)
     */
    private fun getSystemAppShortcuts(): List<FileSystemItem> {
        val dummyFile = Environment.getExternalStorageDirectory()

        // Get system apps from cache or fetch once from MainActivity
        val systemApps = cachedSystemApps ?: getSystemAppsList().also { cachedSystemApps = it }

        return systemApps
            .sortedBy { it.first?.lowercase() }
            .map { (exeName, packageName) ->
                FileSystemItem.createShortcut("$exeName", packageName, dummyFile)
            }
    }

    /**
     * The parts of the Windows 3.1 File Manager around the directory list: the drive bar,
     * and the menu bar with the few commands that do something here.
     */
    private fun setupWin31FileManager(contentView: View) {
        folderIconsGrid?.columnWidth = (130 * context.resources.displayMetrics.density).toInt()

        val driveC = contentView.findViewById<View>(R.id.win31_fm_drive_c)
        driveC?.isSelected = true
        contentView.findViewById<View>(R.id.win31_fm_drive_a)?.setOnClickListener {
            onSoundPlay("click")
            playDriveSound(R.raw.floppy_read, rocks.gorjan.gokixp.apps.dialogbox.DialogType.ERROR, "A:/ is not accessible", timeout = 3000)
        }
        driveC?.setOnClickListener {
            onSoundPlay("click")
            isInWindowsFolder = false
            navigateToDirectory(Environment.getExternalStorageDirectory(), addToHistory = true)
        }
        contentView.findViewById<View>(R.id.win31_fm_drive_d)?.setOnClickListener {
            onSoundPlay("click")
            playDriveSound(R.raw.cd_spin, rocks.gorjan.gokixp.apps.dialogbox.DialogType.WARNING, "Please insert a disk into drive D:", timeout = 3000)
        }

        val tracker = rocks.gorjan.gokixp.winui.WinMenuTracker(rocks.gorjan.gokixp.winui.WinUi(context, theme))
        fun off(title: String, shortcut: String? = null, checked: Boolean? = null) = rocks.gorjan.gokixp.ContextMenuItem(
            title, isEnabled = false, shortcut = shortcut, hasCheckbox = checked != null, isChecked = checked == true,
        )
        val separator = rocks.gorjan.gokixp.ContextMenuItem.separator()
        fun bar(id: Int, items: () -> List<rocks.gorjan.gokixp.ContextMenuItem>) {
            val word = contentView.findViewById<TextView>(id) ?: return
            word.setOnClickListener {
                onSoundPlay("click")
                tracker.toggle(word, items())
            }
        }
        bar(R.id.win31_fm_menu_file) {
            val canCreate = currentPath != null && !isInWindowsFolder
            listOf(
                off("&Open", "Enter"), off("&Move...", "F7"), off("&Copy...", "F8"), off("&Delete...", "Del"),
                off("Re&name..."), off("Proper&ties...", "Alt+Enter"), separator,
                off("&Run..."), off("&Print..."), off("&Associate..."), separator,
                rocks.gorjan.gokixp.ContextMenuItem("Cr&eate Directory...", isEnabled = canCreate, action = { showNewFolderDialog() }),
                off("Searc&h..."), off("&Select Files..."), separator,
                rocks.gorjan.gokixp.ContextMenuItem("E&xit", action = { closeWin31Window(contentView) }),
            )
        }
        bar(R.id.win31_fm_menu_disk) {
            listOf(off("&Copy Disk..."), off("&Label Disk..."), off("&Format Disk..."), off("Make S&ystem Disk..."),
                separator, off("Select &Drive..."))
        }
        bar(R.id.win31_fm_menu_tree) {
            listOf(off("E&xpand One Level", "+"), off("Expand &Branch", "*"), off("Expand &All", "Ctrl+*"),
                off("&Collapse Branch", "-"), separator, off("&Indicate Expandable Branches", checked = false))
        }
        bar(R.id.win31_fm_menu_view) {
            listOf(off("T&ree and Directory", checked = false), off("Tr&ee Only", checked = false),
                off("Directory &Only", checked = true), separator, off("Sp&lit"), separator,
                off("&Name", checked = true), off("&All File Details", checked = false),
                off("&Partial Details...", checked = false), separator,
                off("&Sort by Name", checked = true), off("Sort &by Type", checked = false),
                off("Sort by Si&ze", checked = false), off("Sort by &Date", checked = false), separator,
                off("By File &Type..."))
        }
        bar(R.id.win31_fm_menu_options) {
            listOf(off("&Confirmation..."), off("&Font..."), separator, off("&Status Bar", checked = true),
                off("&Minimize on Use", checked = false), off("Save Settings on &Exit", checked = true))
        }
        bar(R.id.win31_fm_menu_window) {
            listOf(off("&New Window"), off("&Cascade", "Shift+F5"), off("&Tile", "Shift+F4"), off("&Arrange Icons"),
                rocks.gorjan.gokixp.ContextMenuItem("&Refresh", shortcut = "F5", action = { loadDirectoryContents() }),
                separator,
                rocks.gorjan.gokixp.ContextMenuItem("&1 " + (folderNameSmall?.text ?: ""), hasCheckbox = true, isChecked = true, action = {}))
        }
        bar(R.id.win31_fm_menu_help) {
            listOf(off("&Contents"), off("&Search for Help on..."), off("&How to Use Help"), separator,
                off("&About File Manager..."))
        }
    }

    /** File > Exit: closes the window File Manager is in. */
    private fun closeWin31Window(contentView: View) {
        var parent = contentView.parent
        while (parent != null && parent !is rocks.gorjan.gokixp.WindowsDialog) parent = parent.parent
        (parent as? rocks.gorjan.gokixp.WindowsDialog)?.closeWindow()
    }

    /**
     * Navigate to the virtual WINDOWS folder
     */
    private fun navigateToWindowsFolder() {
        isInWindowsFolder = true
        currentPath = Environment.getExternalStorageDirectory()  // Use root as base

        // Add to navigation history with WINDOWS folder flag
        if (historyIndex < navigationHistory.size - 1) {
            navigationHistory.subList(historyIndex + 1, navigationHistory.size).clear()
        }
        navigationHistory.add(HistoryEntry(currentPath, isWindowsFolder = true))
        historyIndex = navigationHistory.size - 1

        // Update UI
        updateFolderDisplay()
        loadDirectoryContents()
    }
}
