package rocks.gorjan.gokixp.theme

import android.content.Context
import androidx.core.content.edit
import rocks.gorjan.gokixp.MainActivity
import rocks.gorjan.gokixp.R

/**
 * Sealed class representing available themes.
 * toString() returns the exact string stored in SharedPreferences for backward compatibility.
 */
sealed class AppTheme {

    /**
     * Where the icons the user picked by hand for this theme are kept.
     *
     * One map per theme, so a choice made under one shell does not overwrite the choice
     * made under another. Two sweeps in MainActivity read the live maps from [all] via
     * this property; see [WP8_CUSTOM_ICONS_KEY] for the one map that is not listed there
     * and still must not be swept.
     */
    abstract val customIconsKey: String

    /**
     * Whether this theme is one of the Aero shells, Vista or 7.
     *
     * Windows 7 kept most of what Vista drew - the glass, Segoe UI, the window fade, the
     * Solitaire cards - so everything the two share keys off this rather than naming Vista,
     * and a Vista-only branch is left only where Windows 7 genuinely looks different.
     */
    open val isAero: Boolean = false

    /**
     * Whether this theme draws its controls the Windows Classic way: gray 3D bevels, MS Sans
     * Serif, the 98 programs. Windows 3.1 is the other one - its programs and controls were the
     * ancestors of 98's, so it shares everything here and swaps out the shell around them (the
     * Program Manager, its window frames, its menus and its System font).
     */
    open val isClassic: Boolean = false

    object WindowsXP : AppTheme() {
        override val customIconsKey = "custom_icons_xp"
        override fun toString() = "Windows XP"
    }

    object WindowsClassic : AppTheme() {
        override val customIconsKey = "custom_icons_98"
        override val isClassic = true
        override fun toString() = "Windows Classic"
    }

    object Windows31 : AppTheme() {
        override val customIconsKey = "custom_icons_31"
        override val isClassic = true
        override fun toString() = "Windows 3.1"
    }

    object WindowsVista : AppTheme() {
        override val customIconsKey = "custom_icons_vista"
        override val isAero = true
        override fun toString() = "Windows Vista"
    }

    object Windows7 : AppTheme() {
        override val customIconsKey = "custom_icons_7"
        override val isAero = true
        override fun toString() = "Windows 7"
    }

    companion object {
        /**
         * Converts string from SharedPreferences to AppTheme.
         * Maintains backward compatibility with existing user preferences.
         */
        fun fromString(value: String?): AppTheme = when (value) {
            "Windows Classic" -> WindowsClassic
            "Windows 3.1" -> Windows31
            "Windows Vista" -> WindowsVista
            "Windows 7" -> Windows7
            "Windows XP" -> WindowsXP
            // Windows Phone 8.1 ships as its own launcher now. Both spellings - the theme
            // was called 8.1 for a while - land on Vista, which is the chrome it already
            // drew its windows in, so the change is as small as it can be for the people
            // who were running it.
            //
            // This has to be here, at the point of reading, rather than done once as a
            // migration. The old string can re-enter preferences long after any migration
            // would have run: `allowBackup` is on with empty rules, so it arrives with a
            // cloud restore onto a fresh install, and PrefsBackup.restore clears and
            // replaces wholesale from a Drive sync or a backup file imported in Display
            // Properties. Both of those routes read back through here.
            "Windows Phone 8", "Windows Phone 8.1" -> WindowsVista
            else -> WindowsXP // Default to XP if unknown
        }

        /**
         * The themes a user can pick.
         */
        fun all(): List<AppTheme> = listOf(Windows31, WindowsClassic, WindowsXP, WindowsVista, Windows7)
    }
}

/**
 * Where Windows Phone 8.1 kept the icons the user picked by hand.
 *
 * The theme is gone - it ships as its own launcher now - so there is no [AppTheme] object
 * left to hang this on, and yet the key has to outlive it. Two sweeps in MainActivity take
 * their list of live icon maps from [AppTheme.all]: purgeRetiredSystemApps, which would
 * merely stop cleaning this map, and - far worse - pruneUnusedImportedIcons, which
 * *deletes* every imported icon file no live map still points at. Left unnamed, that sweep
 * would wipe the imported icons of everyone who had been running the phone theme, on their
 * first launch after updating, before they had any chance to carry them over.
 *
 * MainActivity.RETIRED_CUSTOM_ICON_KEYS is what puts it back in front of both sweeps.
 */
const val WP8_CUSTOM_ICONS_KEY = "custom_icons_wp8"

/**
 * Centralized theme management class.
 * Handles theme selection, persistence, and resource mapping.
 *
 * BACKWARD COMPATIBILITY:
 * - Uses existing SharedPreferences key "selected_theme"
 * - Preserves string values "Windows XP" and "Windows Classic"
 * - No breaking changes to user settings
 */
class ThemeManager(private val context: Context) {
    private val prefs = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)


    /**
     * Gets the currently selected theme from SharedPreferences.
     * Reads the same key used by legacy code.
     */
    fun getSelectedTheme(): AppTheme {
        val stored = prefs.getString(KEY_SELECTED_THEME, "Windows XP")
        return AppTheme.fromString(stored)
    }

    /**
     * Sets the selected theme in SharedPreferences.
     * Writes the same key and string values as legacy code.
     * Also resets the Plus! slug to "default" whenever the theme leaves Classic.
     */
    fun setSelectedTheme(theme: AppTheme) {
        prefs.edit {
            putString(KEY_SELECTED_THEME, theme.toString())
            if (theme !is AppTheme.WindowsClassic) {
                putString(KEY_PLUS95_THEME, PLUS95_DEFAULT)
            }
        }
    }

    // ========== Plus! 95 theme support ==========

    data class Plus95Theme(
        val slug: String,
        val displayName: String,
        val menuColor: Int,
        val busyAsset: String?,
        /** Asset played by MainActivity.playClickSound in place of the default UI click. */
        val soundAsset: String?,
        /** Asset played as the startup sound at launch and whenever this theme is applied. */
        val startupAsset: String?
    )

    fun getAllPlus95Themes(): List<Plus95Theme> = PLUS95_THEMES

    fun getPlus95Slug(): String = prefs.getString(KEY_PLUS95_THEME, PLUS95_DEFAULT) ?: PLUS95_DEFAULT

    fun setPlus95Slug(slug: String) {
        prefs.edit { putString(KEY_PLUS95_THEME, slug) }
    }

    fun getActivePlus95(): Plus95Theme? {
        if (getSelectedTheme() !is AppTheme.WindowsClassic) return null
        val slug = getPlus95Slug()
        if (slug == PLUS95_DEFAULT) return null
        return PLUS95_THEMES.firstOrNull { it.slug == slug }
    }

    fun plus95Path(slug: String, filename: String): String = "plus95/$slug/$filename"

    /**
     * Returns true if the current theme draws Classic controls: Windows Classic (95/98) or
     * Windows 3.1. See [AppTheme.isClassic]; [isWin31Theme] tells the two apart.
     */
    fun isClassicTheme(): Boolean = getSelectedTheme().isClassic

    /** Windows 3.1 alone - its Program Manager shell, not the Classic controls it shares. */
    fun isWin31Theme(): Boolean = getSelectedTheme() is AppTheme.Windows31

    /**
     * Returns true if the current theme is Windows XP.
     * Convenience method for boolean checks.
     */
    fun isXPTheme(): Boolean = getSelectedTheme() is AppTheme.WindowsXP
    fun isVistaTheme(): Boolean = getSelectedTheme() is AppTheme.WindowsVista
    fun isWin7Theme(): Boolean = getSelectedTheme() is AppTheme.Windows7

    /** Vista or 7; see [AppTheme.isAero]. */
    fun isAeroTheme(): Boolean = getSelectedTheme().isAero

    /**
     * Height of the taskbar container, in dp.
     *
     * The Aero taskbars are taller than their glass: the orb overhangs the top edge, so the
     * container reserves room above the bar for it. See [getTaskbarGlassInsetDp].
     */
    fun getTaskbarHeightDp(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic, AppTheme.WindowsXP -> 40
        // The row of minimized icons along the bottom of the desktop: a 32px icon and its title.
        AppTheme.Windows31 -> 74
        AppTheme.WindowsVista -> 45
        AppTheme.Windows7 -> 52
    }

    /** How far below the container's top the visible bar starts, in dp. */
    fun getTaskbarGlassInsetDp(theme: AppTheme): Int =
        if (theme is AppTheme.Windows31) 0 else getTaskbarHeightDp(theme) - 40

    // ========== Resource Mapping Methods ==========
    // These methods centralize all theme-specific resource lookups

    /**
     * Gets the theme style resource ID for the given theme.
     */
    fun getThemeStyleRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.style.Theme_GokiXP_Classic
        AppTheme.Windows31 -> R.style.Theme_GokiXP_Win31
        AppTheme.WindowsXP -> R.style.Base_Theme_GokiXP
        AppTheme.WindowsVista -> R.style.Theme_GokiXP_Vista
        AppTheme.Windows7 -> R.style.Theme_GokiXP_Win7
    }

    /**
     * Gets the taskbar layout resource ID for the given theme.
     */
    fun getTaskbarLayoutRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.layout.taskbar_98
        AppTheme.Windows31 -> R.layout.taskbar_31
        AppTheme.WindowsXP -> R.layout.taskbar_xp
        AppTheme.WindowsVista -> R.layout.taskbar_vista
        AppTheme.Windows7 -> R.layout.taskbar_win7
    }

    /**
     * Gets the start menu layout resource ID for the given theme.
     */
    fun getStartMenuLayoutRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.layout.start_menu_98
        AppTheme.Windows31 -> R.layout.start_menu_31
        AppTheme.WindowsXP -> R.layout.start_menu_xp
        AppTheme.WindowsVista -> R.layout.start_menu_vista
        AppTheme.Windows7 -> R.layout.start_menu_win7
    }

    /**
     * Gets the dialog content layout resource ID for the given theme.
     */
    fun getDialogLayoutRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.layout.windows_dialog_content_98
        AppTheme.Windows31 -> R.layout.windows_dialog_content_31
        AppTheme.WindowsXP -> R.layout.windows_dialog_content_xp
        AppTheme.WindowsVista -> R.layout.windows_dialog_content_vista
        AppTheme.Windows7 -> R.layout.windows_dialog_content_win7
    }

    /**
     * Gets the spinner item layout resource ID for the given theme.
     */
    fun getSpinnerItemLayoutRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.layout.spinner_item_classic
        AppTheme.Windows31 -> R.layout.spinner_item_classic
        AppTheme.WindowsXP -> R.layout.spinner_item_xp
        AppTheme.WindowsVista -> R.layout.spinner_item_vista
        AppTheme.Windows7 -> R.layout.spinner_item_vista
    }

    /**
     * Gets the spinner dropdown layout resource ID for the given theme.
     */
    fun getSpinnerDropdownLayoutRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.layout.spinner_dropdown_item_classic
        AppTheme.Windows31 -> R.layout.spinner_dropdown_item_classic
        AppTheme.WindowsXP -> R.layout.spinner_dropdown_item_xp
        AppTheme.WindowsVista -> R.layout.spinner_dropdown_item_vista
        AppTheme.Windows7 -> R.layout.spinner_dropdown_item_vista
    }

    fun getIELayout(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.layout.program_internet_explorer
        AppTheme.Windows31 -> R.layout.program_internet_explorer
        AppTheme.WindowsXP -> R.layout.program_internet_explorer
        AppTheme.WindowsVista -> R.layout.program_internet_explorer_7
        AppTheme.Windows7 -> R.layout.program_internet_explorer_7
    }



    fun getIEIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.ie6
        AppTheme.Windows31 -> R.drawable.ie6
        AppTheme.WindowsXP -> R.drawable.ie6
        AppTheme.WindowsVista -> R.drawable.ie7
        AppTheme.Windows7 -> R.drawable.ie7
    }

    fun getWindowsIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.windows_logo
        AppTheme.Windows31 -> R.drawable.win31_windows_logo
        AppTheme.WindowsXP -> R.drawable.xp_logo
        AppTheme.WindowsVista -> R.drawable.logo_vista
        AppTheme.Windows7 -> R.drawable.start_getting_started_win7
    }



    fun getSolitareIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.solitare_icon
        AppTheme.Windows31 -> R.drawable.win31_solitaire
        AppTheme.WindowsXP -> R.drawable.solitare_icon
        AppTheme.WindowsVista -> R.drawable.solitare_icon_vista
        AppTheme.Windows7 -> R.drawable.solitare_icon_vista
    }


    fun getWinampIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.winamp_icon_98
        AppTheme.Windows31 -> R.drawable.winamp_icon_98
        AppTheme.WindowsXP -> R.drawable.winamp_icon_xp
        AppTheme.WindowsVista -> R.drawable.winamp_icon_xp
        AppTheme.Windows7 -> R.drawable.winamp_icon_xp
    }

    fun getWmpIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.wmp_98_icon
        AppTheme.Windows31 -> R.drawable.win31_media_player
        AppTheme.WindowsXP -> R.drawable.wmp_xp_icon
        AppTheme.WindowsVista -> R.drawable.wmp_vista_icon
        AppTheme.Windows7 -> R.drawable.wmp_win7_icon
    }

    fun getPhotosIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.photos_98_icon
        AppTheme.Windows31 -> R.drawable.photos_98_icon
        AppTheme.WindowsXP -> R.drawable.photos_xp_icon
        AppTheme.WindowsVista -> R.drawable.photos_vista_icon
        AppTheme.Windows7 -> R.drawable.photos_win7_icon
    }

    fun getMinesweeperIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.minesweeper_icon_98
        AppTheme.Windows31 -> R.drawable.win31_minesweeper
        AppTheme.WindowsXP -> R.drawable.minesweeper_icon_xp
        AppTheme.WindowsVista -> R.drawable.minesweeper_icon_vista
        AppTheme.Windows7 -> R.drawable.minesweeper_icon_vista
    }

    // Vista and 7 shipped the redrawn Minesweeper; everything older keeps the 98 board.
    fun getMinesweeperLayout(): Int =
        if (isAeroTheme()) R.layout.program_minesweeper_vista else R.layout.program_minesweeper


    fun getPaintIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.paint_icon_98
        AppTheme.Windows31 -> R.drawable.win31_paintbrush
        AppTheme.WindowsXP -> R.drawable.paint_icon_xp
        AppTheme.WindowsVista -> R.drawable.paint_icon_vista
        AppTheme.Windows7 -> R.drawable.paint_icon_vista
    }


    fun getNotepadIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.notepad_icon_98
        AppTheme.Windows31 -> R.drawable.win31_notepad
        AppTheme.WindowsXP -> R.drawable.notepad_icon_xp
        AppTheme.WindowsVista -> R.drawable.notepad_icon_vista
        AppTheme.Windows7 -> R.drawable.notepad_icon_vista
    }


    fun getCommandPromptIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.command_prompt_icon_98
        AppTheme.Windows31 -> R.drawable.win31_msdos
        AppTheme.WindowsXP, AppTheme.WindowsVista, AppTheme.Windows7 -> R.drawable.command_prompt_icon
    }


    fun getClockIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.icon_clock_98
        AppTheme.Windows31 -> R.drawable.win31_clock
        AppTheme.WindowsXP -> R.drawable.icon_clock_xp
        AppTheme.WindowsVista -> R.drawable.icon_clock_vista
        AppTheme.Windows7 -> R.drawable.icon_clock_vista
    }


    fun getMyComputerIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.my_computer_98_icon
        AppTheme.Windows31 -> R.drawable.win31_file_manager
        AppTheme.WindowsXP -> R.drawable.my_computer_xp_icon
        AppTheme.WindowsVista -> R.drawable.my_computer_vista_icon
        AppTheme.Windows7 -> R.drawable.my_computer_win7_icon
    }

    /**
     * My Briefcase. Windows 95 and 98 drew an actual briefcase; the Aero shells never had one
     * and used a folder with the world on it for anything shared, which is what these are.
     */
    fun getBriefcaseIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.briefcase_98_icon
        AppTheme.Windows31 -> R.drawable.briefcase_98_icon
        AppTheme.WindowsXP -> R.drawable.briefcase_xp_icon
        AppTheme.WindowsVista -> R.drawable.briefcase_vista_icon
        AppTheme.Windows7 -> R.drawable.briefcase_win7_icon
    }

    fun getFileGenericIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.file_generic_98
        AppTheme.Windows31 -> R.drawable.win31_file_generic
        AppTheme.WindowsXP -> R.drawable.file_generic_xp
        AppTheme.WindowsVista -> R.drawable.file_generic_vista
        AppTheme.Windows7 -> R.drawable.file_generic_win7
    }

    fun getFileImageIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.file_image_98
        AppTheme.Windows31 -> R.drawable.win31_file_document
        AppTheme.WindowsXP -> R.drawable.file_image_xp
        AppTheme.WindowsVista -> R.drawable.file_image_vista
        AppTheme.Windows7 -> R.drawable.file_image_vista
    }


    fun getPDFImageIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.file_pdf_98
        AppTheme.Windows31 -> R.drawable.win31_file_document
        AppTheme.WindowsXP -> R.drawable.file_pdf_xp
        AppTheme.WindowsVista -> R.drawable.file_pdf_vista
        AppTheme.Windows7 -> R.drawable.file_pdf_vista
    }

    fun getFileAudioIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.file_audio_98
        AppTheme.Windows31 -> R.drawable.win31_file_document
        AppTheme.WindowsXP -> R.drawable.file_audio_xp
        AppTheme.WindowsVista -> R.drawable.file_audio_vista
        AppTheme.Windows7 -> R.drawable.file_audio_vista
    }

    fun getFileVideoIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.file_video_98
        AppTheme.Windows31 -> R.drawable.win31_file_document
        AppTheme.WindowsXP -> R.drawable.file_video_xp
        AppTheme.WindowsVista -> R.drawable.file_video_vista
        AppTheme.Windows7 -> R.drawable.file_video_vista
    }

    fun getDriveFloppyIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.drive_floppy_98
        AppTheme.Windows31 -> R.drawable.win31_floppy
        AppTheme.WindowsXP -> R.drawable.drive_floppy_xp
        AppTheme.WindowsVista -> R.drawable.drive_floppy_vista
        AppTheme.Windows7 -> R.drawable.drive_floppy_win7
    }

    fun getDriveLocalIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.drive_local_98
        AppTheme.Windows31 -> R.drawable.win31_harddrive
        AppTheme.WindowsXP -> R.drawable.drive_local_xp
        AppTheme.WindowsVista -> R.drawable.drive_local_vista
        AppTheme.Windows7 -> R.drawable.drive_local_win7
    }

    fun getDriveOpticalIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.drive_optical_98
        AppTheme.Windows31 -> R.drawable.win31_drive_cd
        AppTheme.WindowsXP -> R.drawable.drive_optical_xp
        AppTheme.WindowsVista -> R.drawable.drive_optical_vista
        AppTheme.Windows7 -> R.drawable.drive_optical_win7
    }

    fun getWmpLayout(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.layout.program_wmp_98
        AppTheme.Windows31 -> R.layout.program_wmp_98
        AppTheme.WindowsXP -> R.layout.program_wmp_xp
        AppTheme.WindowsVista -> R.layout.program_wmp_vista
        AppTheme.Windows7 -> R.layout.program_wmp_vista
    }

    fun getMaximizeIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.win98_title_bar_maximize
        AppTheme.Windows31 -> R.drawable.win31_caption_max_states
        AppTheme.WindowsXP -> R.drawable.xp_title_bar_maximize
        AppTheme.WindowsVista -> R.drawable.vista_title_bar_maximize
        AppTheme.Windows7 -> R.drawable.caption_max_win7
    }

    fun getRestoreIcon(): Int = when (getSelectedTheme()){
        AppTheme.WindowsClassic -> R.drawable.win98_title_bar_restore
        AppTheme.Windows31 -> R.drawable.win31_caption_restore_states
        AppTheme.WindowsXP -> R.drawable.xp_title_bar_restore
        AppTheme.WindowsVista -> R.drawable.vista_title_bar_restore
        AppTheme.Windows7 -> R.drawable.caption_restore_win7
    }

    /**
     * Gets the taskbar button layout resource ID for the given theme.
     */
    fun getTaskbarButtonLayoutRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.layout.taskbar_button_98
        AppTheme.Windows31 -> R.layout.taskbar_button_31
        AppTheme.WindowsXP -> R.layout.taskbar_button_xp
        AppTheme.WindowsVista -> R.layout.taskbar_button_vista
        AppTheme.Windows7 -> R.layout.taskbar_button_win7
    }

    /**
     * Gets the Windows Explorer layout resource ID for the given theme.
     */
    fun getWindowsExplorerLayoutRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.layout.windows_explorer_98
        AppTheme.Windows31 -> R.layout.windows_explorer_31
        AppTheme.WindowsXP -> R.layout.windows_explorer_xp
        AppTheme.WindowsVista -> R.layout.windows_explorer_vista
        AppTheme.Windows7 -> R.layout.windows_explorer_win7
    }

    // ========== Icon Resource Mappings ==========

    /**
     * Gets the folder icon drawable resource ID for the given theme.
     */
    fun getFolderIconRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.drawable.folder_98
        AppTheme.Windows31 -> R.drawable.win31_folder
        AppTheme.WindowsXP -> R.drawable.folder_xp
        AppTheme.WindowsVista -> R.drawable.folder_vista
        AppTheme.Windows7 -> R.drawable.folder_win7
    }

    /**
     * Gets the recycle bin icon drawable resource ID for the given theme.
     * @param isEmpty Whether the recycle bin is empty
     */
    fun getRecycleBinIconRes(theme: AppTheme, isEmpty: Boolean): Int = when (theme) {
        AppTheme.WindowsClassic -> R.drawable.recycle_98
        AppTheme.Windows31 -> R.drawable.win31_wastebasket
        AppTheme.WindowsXP -> R.drawable.recycle
        AppTheme.WindowsVista -> R.drawable.recycle_vista
        AppTheme.Windows7 -> R.drawable.recycle_win7
    }

    /**
     * Gets the start button drawable resource ID for the given theme.
     */
    fun getStartButtonRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.drawable.start_98
        AppTheme.Windows31 -> R.drawable.win31_progman
        AppTheme.WindowsXP -> R.drawable.start
        AppTheme.WindowsVista -> R.drawable.start_vista
        AppTheme.Windows7 -> R.drawable.start_orb_win7
    }

    // ========== Font Resource Mappings ==========

    /**
     * Gets the primary font family resource ID for the given theme.
     */
    fun getPrimaryFontRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.font.micross_font_family
        AppTheme.Windows31 -> R.font.micross_font_family
        AppTheme.WindowsXP -> R.font.tahoma_font_family
        AppTheme.WindowsVista -> R.font.tahoma_font_family  // Use Tahoma for now, can be replaced with Segoe UI
        AppTheme.Windows7 -> R.font.segoeui_font_family
    }

    /**
     * Gets the bold font resource ID for the given theme.
     */
    fun getBoldFontRes(theme: AppTheme): Int = when (theme) {
        AppTheme.WindowsClassic -> R.font.micross_block_bold
        AppTheme.Windows31 -> R.font.w31_system
        AppTheme.WindowsXP -> R.font.tahoma
        AppTheme.WindowsVista -> R.font.tahoma  // Use Tahoma for now
        AppTheme.Windows7 -> R.font.segoeui_bold
    }

    // ========== Scrollbar Styling ==========

    /**
     * Applies themed scrollbar drawables to a view that supports scrollbars.
     * Supports Windows XP, Windows Classic, and Windows Vista themes.
     *
     * @param view The view to apply scrollbars to (must support scrollbars, e.g., EditText, RecyclerView)
     * @param theme The theme to apply (optional, defaults to current selected theme)
     */
    fun applyThemedScrollbars(view: android.view.View, theme: AppTheme = getSelectedTheme()) {
        // Get theme-specific scrollbar drawables
        val (trackRes, thumbRes) = when (theme) {
            AppTheme.WindowsXP -> R.drawable.scrollbar_track_xp to R.drawable.scrollbar_thumb_xp
            AppTheme.WindowsClassic -> R.drawable.scrollbar_track_98 to R.drawable.win98_start_menu_border
            AppTheme.Windows31 -> R.drawable.win31_scrollbar_track to R.drawable.win31_scrollbar_thumb
            AppTheme.WindowsVista -> R.drawable.scrollbar_track_vista to R.drawable.scrollbar_thumb_vista
            AppTheme.Windows7 -> R.drawable.scrollbar_track_vista to R.drawable.scrollbar_thumb_vista
        }

        // Get theme-appropriate drawables
        val trackDrawable = androidx.core.content.ContextCompat.getDrawable(context, trackRes) ?: return
        val thumbDrawable = androidx.core.content.ContextCompat.getDrawable(context, thumbRes) ?: return

        // API 29+ has direct methods to set scrollbar drawables
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            // Set scrollbar size to 16dp
            val scrollBarSize = (16 * context.resources.displayMetrics.density).toInt()

            // Enable vertical scrollbar
            view.isVerticalScrollBarEnabled = true
            view.scrollBarStyle = android.view.View.SCROLLBARS_OUTSIDE_OVERLAY
            view.isScrollbarFadingEnabled = false

            // Set scrollbar size if the view supports it
            when (view) {
                is android.widget.TextView -> view.scrollBarSize = scrollBarSize
                is androidx.recyclerview.widget.RecyclerView -> view.scrollBarSize = scrollBarSize
            }

            // Use the direct API methods (API 29+)
            view.setVerticalScrollbarThumbDrawable(thumbDrawable)
            view.setVerticalScrollbarTrackDrawable(trackDrawable)

            android.util.Log.d("ThemeManager", "Successfully set scrollbar drawables using API 29+ methods")
        } else {
            // Fallback for older APIs - just log that it's not supported
            android.util.Log.w("ThemeManager", "Themed scrollbars require API 29+, current API is ${android.os.Build.VERSION.SDK_INT}")
        }
    }

    companion object {
        private const val KEY_SELECTED_THEME = "selected_theme"
        const val KEY_PLUS95_THEME = "plus95_theme"
        const val PLUS95_DEFAULT = "default"

        val PLUS95_THEMES: List<Plus95Theme> = listOf(
            Plus95Theme("architecture", "Architecture", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("baseball", "Baseball", 0xFFD0A870.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("cityscape", "Cityscape", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("dangerous_creatures", "Dangerous Creatures", 0xFF707070.toInt(), null, "menu.ogg", "start.ogg"),
            Plus95Theme("falling_leaves", "Falling Leaves", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("fashion", "Fashion", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("garfield", "Garfield", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("geometry", "Geometry", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("golf", "Golf", 0xFFE0C8A0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("inside_your_computer", "Inside your Computer", 0xFFA8C8A8.toInt(), null, "menu.ogg", "start.ogg"),
            Plus95Theme("jazz", "Jazz", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("jungle", "Jungle", 0xFFB8A068.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("leonardo_da_vinci", "Leonardo da Vinci", 0xFFBFA59F.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("mystery", "Mystery", 0xFF687868.toInt(), null, "menu.ogg", "start.ogg"),
            Plus95Theme("nature", "Nature", 0xFFD8C0A0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("rock_n_roll", "Rock 'n' Roll", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("sci_fi", "Sci-Fi", 0xFFC0C0C0.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("science", "Science", 0xFF8399B1.toInt(), null, "menu.ogg", "start.ogg"),
            Plus95Theme("space", "Space", 0xFF809098.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("sports", "Sports", 0xFFB0E0A0.toInt(), null, "menu.ogg", "start.ogg"),
            Plus95Theme("the_60s_usa", "The 60's USA", 0xFFD068D8.toInt(), null, "menu.ogg", "start.ogg"),
            Plus95Theme("the_golden_era", "The Golden Era", 0xFFB8C8B8.toInt(), null, "menu.ogg", "start.ogg"),
            Plus95Theme("travel", "Travel", 0xFF908070.toInt(), null, "menu.ogg", "start.ogg"),
            Plus95Theme("tropical_interlude", "Tropical Interlude", 0xFFB0A888.toInt(), "busy.png", "menu.ogg", "start.ogg"),
            Plus95Theme("underwater", "Underwater", 0xFF3868C8.toInt(), "busy.png", "menu.ogg", "start.ogg"),
        )

        const val CLASSIC_GRAY: Int = 0xFFD3CEC7.toInt()
    }
}
