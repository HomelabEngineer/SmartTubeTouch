# SmartTube Touch

An unofficial phone and tablet version of [SmartTube](https://github.com/yuliskov/SmartTube) by yuliskov (MIT license).
The playback engine, settings, color schemes and icons are SmartTube's own. The TV screens are replaced with touch ones.
It installs next to the TV version (`app.smarttubetouch`).

## Get the APK

1. Create an empty GitHub repository and upload everything from this folder, including the hidden `.github` folder.
2. Open **Actions**, enable workflows if asked, and run **Build SmartTube Touch**.
3. Download the APK from **Releases** on your phone. Most devices need `arm64-v8a`.

The workflow also runs daily and publishes a new APK when SmartTube has changed.
If an upstream change breaks the build, run it by hand with `tested` as the upstream ref.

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

## Signing

`signing/personal.keystore` is a throwaway key, so that updates install over each other. Its password is in the workflow.
Keep the repository private or replace the key before you share the APK with others.

## Code

Everything new is in the `smarttubetouch` module, which compiles the TV module's sources and overrides the screens.
Changes to the shared code are limited to `MotherActivity` (native density, visible system bars),
`MainApplication` (an overridable method) and `settings.gradle`.
