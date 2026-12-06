package rocks.gorjan.gokixp.apps.explorer

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import rocks.gorjan.gokixp.DesktopIconView
import rocks.gorjan.gokixp.FolderView
import rocks.gorjan.gokixp.R
import rocks.gorjan.gokixp.theme.AppTheme
import rocks.gorjan.gokixp.theme.ThemeManager
import java.io.File

/**
 * Adapter for displaying file system items in a GridView
 * Reuses the folder_icon.xml layout and DesktopIconView infrastructure
 */
class FileSystemAdapter(
    private val context: Context,
    private val items: List<FileSystemItem>,
    private val theme: AppTheme,
    private val themeManager: ThemeManager,
    private val onItemClick: (FileSystemItem, View) -> Unit,
    private val onItemLongClick: ((FileSystemItem, Float, Float) -> Unit)? = null,
    private val isFileCut: ((File) -> Boolean)? = null,
    private val getShortcutIcon: ((String) -> android.graphics.drawable.Drawable?)? = null,
    /** A folder's own icon if it was given one and it is already loaded, else null */
    private val getFolderIcon: ((File) -> android.graphics.drawable.Drawable?)? = null,
    /**
     * Drawn faint, the way a cut file is: My Briefcase uses it for a file that is on the
     * computer but has not been fetched yet, and for one mid-transfer.
     */
    private val isFileDimmed: ((FileSystemItem) -> Boolean)? = null
) : BaseAdapter() {

    private var selectedPosition: Int = -1

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): FileSystemItem = items[position]

    override fun getItemId(position: Int): Long = position.toLong()

    /**
     * Clear the current selection
     */
    fun clearSelection() {
        selectedPosition = -1
        notifyDataSetChanged()
    }

    /**
     * Set the selected item by file path
     */
    fun setSelectedItem(file: File) {
        selectedPosition = items.indexOfFirst { it.file.absolutePath == file.absolutePath }
        notifyDataSetChanged()
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val item = items[position]
        if (theme is AppTheme.Windows31) return getWin31View(position, item, convertView, parent)

        // Create DesktopIconView for both files and folders
        // Don't use FolderView here as it has desktop-specific context menu
        val iconView = (convertView as? DesktopIconView) ?: DesktopIconView(context, R.layout.folder_icon)

        // Get the appropriate icon based on file type
        val iconDrawable = if (item.isDrive) {
            // Use drive icon based on drive type
            val iconResId = when (item.driveType) {
                DriveType.FLOPPY -> themeManager.getDriveFloppyIcon()
                DriveType.LOCAL_DISK -> themeManager.getDriveLocalIcon()
                DriveType.OPTICAL -> themeManager.getDriveOpticalIcon()
                null -> themeManager.getFolderIconRes(theme) // Fallback
            }
            context.getDrawable(iconResId)
        } else if (item.isShortcut && item.shortcutPackageName != null) {
            // Use shortcut icon from callback or fallback to generic
            getShortcutIcon?.invoke(item.shortcutPackageName)
                ?: context.getDrawable(themeManager.getFileGenericIcon())
        } else if (item.isVirtualFolder) {
            // Use folder icon for virtual folders
            context.getDrawable(themeManager.getFolderIconRes(theme))
        } else if (item.isDirectory) {
            // The folder's own icon, else the theme's
            (if (item.isParentLink) null else getFolderIcon?.invoke(item.file))
                ?: context.getDrawable(themeManager.getFolderIconRes(theme))
        } else {
            // Determine file type and use appropriate icon
            val fileType = FileSystemItem.getFileType(item)
            val iconResId = when (fileType) {
                FileType.IMAGE -> themeManager.getFileImageIcon()
                FileType.PDF -> themeManager.getPDFImageIcon()
                FileType.AUDIO -> themeManager.getFileAudioIcon()
                FileType.VIDEO -> themeManager.getFileVideoIcon()
                FileType.GENERIC -> themeManager.getFileGenericIcon()
                FileType.DIRECTORY -> themeManager.getFolderIconRes(theme) // Should not happen
                FileType.DRIVE -> themeManager.getFolderIconRes(theme) // Should not happen
                FileType.SHORTCUT -> themeManager.getFileGenericIcon() // Should not happen - handled above
            }
            context.getDrawable(iconResId)
        }

        // Create a pseudo DesktopIcon for the file/folder
        val desktopIcon = rocks.gorjan.gokixp.DesktopIcon(
            name = item.name,
            packageName = item.file.absolutePath,
            icon = iconDrawable!!,
            x = 0f,
            y = 0f,
            id = item.file.absolutePath,
            type = if (item.isDirectory) rocks.gorjan.gokixp.IconType.FOLDER else rocks.gorjan.gokixp.IconType.APP
        )

        // Configure the icon view
        iconView.setDesktopIcon(desktopIcon)
        val isClassic = theme.isClassic
        iconView.setThemeFont(isClassic)
        iconView.setTextColor(Color.BLACK)
        iconView.removeTextShadow()

        // Hide shortcut arrow for files, folders, and drives (only apps should have it)
        iconView.updateShortcutArrowVisibility(false)

        // Remove padding and margins
        iconView.setIconPadding(0, 0, 0, 0)
        iconView.setIconMargin(0, 0, 0, 0)

        // Set fixed size to match folder_icon.xml dimensions (50x60dp)
        val density = context.resources.displayMetrics.density
        val iconWidth = (50 * density).toInt()
        val iconHeight = (60 * density).toInt()

        val layoutParams = ViewGroup.LayoutParams(iconWidth, iconHeight)
        iconView.layoutParams = layoutParams

        // Set click listener
        iconView.setOnClickListener {
            onItemClick(item, iconView)
        }

        // Set long click handler for files and folders (not drives, shortcuts, or virtual folders)
        if (!item.isDrive && !item.isShortcut && !item.isVirtualFolder && onItemLongClick != null) {
            iconView.setCustomLongClickHandler { x, y ->
                // Set this item as selected
                selectedPosition = position
                iconView.isSelected = true
                onItemLongClick.invoke(item, x, y)
            }
        } else {
            // Disable long click for drives, shortcuts, and virtual folders
            iconView.setCustomLongClickHandler { _, _ -> /* Do nothing */ }
        }

        // Apply selection state
        iconView.isSelected = (position == selectedPosition)

        // Apply opacity if the file is cut, or if the caller says it is only half here
        val isCut = !item.isDrive && isFileCut != null && isFileCut.invoke(item.file)
        iconView.alpha = if (isCut || isFileDimmed?.invoke(item) == true) 0.6f else 1.0f

        return iconView
    }

    /**
     * A Windows 3.1 File Manager entry: WinFile's small bitmap and the name, lower case the
     * way 3.1 listed DOS names. Directories, programs, documents (files something opens)
     * and other files each have their own bitmap, and ".." the up arrow.
     */
    private fun getWin31View(position: Int, item: FileSystemItem, convertView: View?, parent: ViewGroup?): View {
        val row = convertView?.takeIf { it.getTag(R.id.fm_name) == WIN31_ROW }
            ?: LayoutInflater.from(context).inflate(R.layout.file_list_item_31, parent, false).also {
                it.setTag(R.id.fm_name, WIN31_ROW)
            }
        val iconRes = when {
            item.isParentLink -> R.drawable.win31_fm_dirup
            item.isDrive -> when (item.driveType) {
                DriveType.FLOPPY -> R.drawable.win31_fm_drive_floppy
                DriveType.OPTICAL -> R.drawable.win31_fm_drive_cd
                else -> R.drawable.win31_fm_drive_hard
            }
            item.isShortcut -> R.drawable.win31_fm_app
            item.isDirectory || item.isVirtualFolder -> R.drawable.win31_fm_folder
            else -> {
                val extension = item.file.extension.lowercase()
                when {
                    extension in WIN31_PROGRAM_EXTENSIONS -> R.drawable.win31_fm_app
                    extension in WIN31_DOCUMENT_EXTENSIONS -> R.drawable.win31_fm_doc
                    FileSystemItem.getFileType(item) != FileType.GENERIC -> R.drawable.win31_fm_doc
                    else -> R.drawable.win31_fm_file
                }
            }
        }
        val ownIcon = if (item.isDirectory && !item.isParentLink && !item.isVirtualFolder) getFolderIcon?.invoke(item.file) else null
        val iconView = row.findViewById<ImageView>(R.id.fm_icon)
        if (ownIcon != null) iconView.setImageDrawable(ownIcon) else iconView.setImageResource(iconRes)
        row.findViewById<TextView>(R.id.fm_name).text = if (item.isParentLink) "" else item.name.lowercase()

        row.setOnClickListener { onItemClick(item, row) }
        var touchX = 0f
        var touchY = 0f
        row.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                touchX = event.rawX
                touchY = event.rawY
            }
            false
        }
        val canLongClick = !item.isDrive && !item.isShortcut && !item.isVirtualFolder &&
            !item.isParentLink && onItemLongClick != null
        if (canLongClick) {
            row.setOnLongClickListener {
                selectedPosition = position
                row.isSelected = true
                onItemLongClick?.invoke(item, touchX, touchY)
                true
            }
        } else {
            row.setOnLongClickListener(null)
            row.isLongClickable = false
        }

        row.isSelected = (position == selectedPosition)
        val isCut = !item.isDrive && !item.isParentLink && isFileCut != null && isFileCut.invoke(item.file)
        row.alpha = if (isCut || isFileDimmed?.invoke(item) == true) 0.6f else 1.0f
        return row
    }

    private companion object {
        /** Marks a recycled view as a 3.1 row rather than a DesktopIconView. */
        val WIN31_ROW = Any()

        val WIN31_PROGRAM_EXTENSIONS = setOf("exe", "com", "bat", "pif", "apk")

        /** Files 3.1 would have had an association for, beyond pictures, sound and video */
        val WIN31_DOCUMENT_EXTENSIONS = setOf(
            "txt", "ini", "log", "wri", "doc", "hlp", "rtf", "csv", "htm", "html", "md", "crd", "cal",
        )
    }
}
