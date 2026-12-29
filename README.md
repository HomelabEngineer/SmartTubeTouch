# SmartTube Touch

Unofficial versions of [SmartTube](https://github.com/yuliskov/SmartTube) by yuliskov (MIT license) for phones, tablets, Windows and Linux.

- **Android phones and tablets:** The playback engine, settings, color schemes and icons are SmartTube's own. The TV screens are replaced with touch ones.
- **Windows and Linux:** A new desktop app with SmartTube's TV layout for gamepad, keyboard and mouse. It uses SmartTube's own YouTube code, and mpv plays the video.
- 

## Get the APK

Download it from **Releases**. Most devices need `arm64-v8a`; `universal` works on every ARM device.

## Updates

The app checks the releases of this repository, asks for the install permission and installs the newest APK
of the same type. It finds APKs by the end of the file name (`_arm64-v8a.apk`, `_armeabi-v7a.apk`, `_universal.apk`)
and compares versions by the release tag, ignoring pre-releases, so keep both formats if you publish by hand.
A fork has to change `REPO` in `TouchRelease.java`.

## Comments

YouTube doesn't reliably let the TV sign-in write comments, so writing, replying, editing and deleting use a separate
YouTube web sign-in, made on Google's page inside the app. The session is kept in the app's private no-backup storage
and is sent to `www.youtube.com` only.

## Build with GitHub Actions

1. Put this folder in a GitHub repository, including the hidden `.github` folder.
2. Add your signing key as a repository secret, see [Signing](#signing).
3. Open **Actions** and run **Build SmartTube Touch**.

The workflow also checks daily and builds when SmartTube has a new **stable** version. SmartTube tags those with an `s`
(`32.99s`); its betas (`33.05`) are skipped. To build a beta, run the workflow by hand with its tag as the upstream ref:
it's published as a pre-release, which the app doesn't offer as an update.
If an upstream change breaks the build, run it by hand with `tested` as the upstream ref.

## Version numbers

`<SmartTube version>-touch<N>`, for example `32.99-touch2`: the second touch build on SmartTube 32.99.
N is counted from the existing releases and starts from 1 again with every new SmartTube version.
To write notes for a build, add `release-notes/<version>.md` before it runs. Otherwise a short text is generated.
A build starts when `smarttube-touch.patch` changes, so commit the other files first. Builds on a stable SmartTube are published as normal releases.

## Build locally

    git clone --recursive https://github.com/yuliskov/SmartTube.git
    cd SmartTube
    git apply --3way ../smarttube-touch.patch
    ./gradlew :smarttubetouch:assembleTouchDebug

Requires JDK 17 and the Android SDK.

## Touch controls

| Where | Gesture | Action |
| --- | --- | --- |
| Lists | tap / long press or ⋮ | open / menu |
| Lists | pull down | refresh |
| Section buttons | long press | section menu (move, rename, unpin) |
| Player | tap | show or hide controls |
| Player | double tap left / right / center | seek back / forward / pause |
| Player | hold | 2x speed |
| Player | drag the seek bar | seek with preview |
| Fullscreen | slide on the left / right side | brightness / volume |
| Fullscreen | swipe up / down in the middle | suggestions / leave fullscreen |
| Portrait | swipe up / down on the video | fullscreen / close (PIP if enabled) |
| Player buttons | long press | extra options, same as on the TV |

## Windows and Linux

SmartTube Desktop is in the `desktop` folder: a new app with SmartTube's TV layout for a gamepad, keyboard or mouse.
Its YouTube code is taken from the APK of the latest **stable** SmartTube release, so it follows SmartTube's fixes. The video is played by mpv.
If SmartTube's own links don't play, the video is opened with yt-dlp.

Download it from **Releases**, the ones named SmartTube Desktop. Settings and the account are kept in `%APPDATA%\SmartTubeDesktop`
or `~/.config/SmartTubeDesktop`, with logs in `app.log` and `mpv.log`.

| Gamepad | Keyboard | Action |
| --- | --- | --- |
| D-pad, left stick | Arrows | move, seek on the time bar |
| A (Cross) | Enter | open, pause |
| B (Circle) | Esc | back |
| X (Square) | F1, Ctrl+F | search (deletes a letter on the search page) |
| Y (Triangle) | Tab, Menu, right click | video menu, quality in the player |
| LB / RB | Media keys | seek 10 seconds |
| LT / RT | Media keys | previous / next video |
| Start | Play/Pause | pause |
| View (Share) | F11 | full screen or window |

**Build SmartTube Desktop** in Actions runs when `desktop` changes and daily for new stable SmartTube versions. It needs no secrets.
Versions are `<SmartTube version>-desktop<N>`. They don't take the "Latest" label, which belongs to the phone app.
The app looks for updates by the end of the file name (`_windows-setup.exe`, `_linux-x86_64.AppImage`); a fork has to change `REPO` in `Updater.java`.
Included software and its licences: `desktop/THIRD-PARTY.md`.

## Signing

Never commit the keystore. The workflow reads it from the `SIGNING_KEY` repository secret:

    base64 -w0 personal.keystore

Paste the output in **Settings > Secrets and variables > Actions**. All builds must use the same key,
otherwise Android refuses to update the app. A new key can be made with `keytool -genkeypair` using
the alias `touch` and the password from the workflow.

## Code

Everything new is in the `smarttubetouch` module, which compiles the TV module's sources and overrides the screens.
Changes to the shared code are limited to `MotherActivity` (native density, visible system bars),
`AppUpdatePresenter` (a hook for the updater),
`MainApplication` (an overridable method) and `settings.gradle`.
