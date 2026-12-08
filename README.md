# Windows Launcher for Android
Donate to keep this project alive and going: [!["Buy Me A Coffee"](https://www.buymeacoffee.com/assets/img/custom_images/orange_img.png)](https://www.buymeacoffee.com/jovanovski)

This is a Windows inspired launcher for Android 11+, which tries to faithfully recreate the retro Windows on modern phones. Feel free to grab a pre-comliped APK from the Releases tab or download and build the project yourself.

Looking for the Windows Phone 8 launcher? It's [moved to it's own repo](https://github.com/jovanovski/windowsphonelauncher/) as a separate project.

![Windows Launcher Preview](https://i.imgur.com/TBZMjFl.gif)

## Features
- Themes to faithfully recreate:
    - Windows 3.1
    - Windows 95/98
    - Windows 2000/ME
    - Windows XP
    - Windows Vista
    - Windows 7
- Working home screen, with desktop icons that can be renamed and changed (included are a bunch of icons from the era
-   Working start menu as an app launcher
-   Gestures:
    -   Swipe down on the desktop to open the notification bar
    -   Swipe up on the desktop to open the start menu in search mode
    -   Swipe right on the desktop to open a favorite app (set via the start menu)
-   Included wallpapers from the era, 3D pipes screen saver and customization options
-   Backup & Restore in Display Properties - export every setting to a file, or sync it hourly to your Google Drive, and restore it on another phone
-   Included retro apps, all coded from scratch to be as close as possible to the original but work on modern phones:
    -   IE 6/7 - works as a browser (hold the homepage button to set current page as homepage)
    -   Winamp - plays local MP3 files
    -   Notepad - for storing notes but included tabs as well
    -   MS-DOS Prompt / Command Prompt - a working console over your phone storage (DIR, CD, COPY, TYPE, DEL and friends), worded for the selected theme; type a program name such as NOTEPAD to start it
    -   Paint - the sixteen tools, the palette and the pixel-exact drawing, with pinch to zoom; opens and saves BMP, PNG and JPEG
    -   Phone Dialer - working phone with basic features and speed dial
    -   6 games: Minesweeper, Solitare, FreeCell (the original game numbers 1-32000 deal the same cards), Hearts (with three computer players), 3D Pinball Space Cadet and Desktop Destroyer (stress.exe) - the original Gemtree game's art and sounds, wrecking a snapshot of your actual desktop
-   Calendar & Weather Integration
-   Windows Update (checks for a new APK version and lets you download it)

## Keyboard
Want a Windows keyboard to go along? Grab another one of my projects with a keyboard to fit all your themes: [https://github.com/jovanovski/WinBoard](https://github.com/jovanovski/WinBoard)
![https://github.com/jovanovski/WinBoard](https://github.com/jovanovski/winboard/raw/main/docs/theme-windows-98.png)

## More Screenshots
![Start Menus](https://i.imgur.com/5ShmfUq.jpeg)

## Special Permissions
In order for the launcher to do some of it's things like turn off your screen on shutdown, or access notifications for the notification dots, it need special permissions which Android restricts by default, especially for side-loaded apps. In order to enable them, follow these steps:

### Option 1 - Install via ADB
Apps installed with adb install aren’t treated as the “untrusted sideload” case, so Restricted Settings doesn’t trigger.
Just: `adb install -r app-release.apk`
Then go to Settings → Accessibility / Notification access and you should be able to toggle your services without the “Restricted setting” dialog.

### Option 2 - Allow restricted settings
1. Settings → Apps → See all apps → Windows Launcher
2. Tap the ⋮ three-dot menu (top right)
3. Tap “Allow restricted settings”, Unlock with PIN if asked
4. Now go to Accessibility or Notification access and enable your service.


## Notes
1) Claude Code was used to create most of this as a fun side-project of mine. Do **NOT** expect super clean code or great organization, it was never the goal. Feel free to refactor things that need refactoring, and submit a PR if something is bothering you.
2) I claim **NO** copyright over any of the assets used in this project. Most of them belong to Microsoft, and there is no goal to do anything illegal with them. This is just a nostalgia project for all us old Windows fans.


