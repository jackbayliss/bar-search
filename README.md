# Bar Search

Hold the bottom of your screen, circle anything, and search it with Google Lens.

- [Introduction](#introduction)
- [Requirements](#requirements)
- [Building](#building)
- [Installation](#installation)
- [Usage](#usage)
- [How It Works](#how-it-works)
- [Privacy](#privacy)
- [Limitations](#limitations)

## Introduction

Some Android phones ship without Circle to Search, and there is no setting to bring it back. Bar Search gives you the same gesture on those phones. Hold the gesture bar, draw around something, and Google Lens opens with just that part of the screen.

It doesn't need root or a replacement launcher, and your usual home, back, and recents gestures keep working.

Bar Search was built for the Chinese version of the Honor Magic 9 Pro running MagicOS 11, which is the only phone it has been tested on so far.

## Requirements

To run Bar Search, you need:

- Android 11 or newer
- The [Google app](https://play.google.com/store/apps/details?id=com.google.android.googlequicksearchbox), which provides Google Lens
- Gesture navigation

To build it, you need:

- JDK 17 or newer
- Android SDK Platform 36
- Android SDK Build Tools 35.0.0

## Building

There is no Gradle and there are no dependencies. A single script compiles, packages, and signs the app:

```shell
./build.sh
```

This creates `bar-search.apk` in the project root. On Windows, run the script from Git Bash.

The script looks for the Android SDK in its usual locations. If yours lives somewhere else, set `ANDROID_HOME`:

```shell
ANDROID_HOME=/path/to/sdk ./build.sh
```

You may use the `BUILD_TOOLS_VERSION` and `PLATFORM_VERSION` variables to build with different SDK versions.

### Signing

The first build creates a `debug.keystore` file and signs the app with it. Later builds reuse it. The keystore is ignored by Git, so keep a copy somewhere safe: Android only installs an update if it was signed with the same key as the version already on the phone.

## Installation

Install the app over USB, or copy the APK to your phone and open it:

```shell
adb install -r bar-search.apk
```

Then, turn it on:

1. Open **Bar Search**. It takes you straight to your Accessibility settings.
2. Select **Bar Search** and switch it on.

If Android says the setting is restricted, open the app's info page in Settings, choose **Allow restricted settings** from the menu, and try again.

You only need to do this once. The service starts again by itself when the phone restarts.

### Honor Phones

MagicOS closes background apps aggressively, which can stop the gesture from working. To prevent this, open **Settings > Battery > App launch**, set Bar Search to **Manage manually**, and leave all three options on.

## Usage

Hold the middle of the bottom edge until you feel a tick. The screen freezes, and you can then:

| Gesture | Result |
| --- | --- |
| Circle or scribble | Searches the area you drew over |
| Tap | Searches the area around your finger |
| Back, or the ✕ | Closes without searching |

## How It Works

Bar Search is an accessibility service, because that is how Android lets an ordinary app draw over the screen, take a screenshot, and perform a tap.

1. **The strip.** `BarHoldService` places an invisible strip over the middle of the bottom edge. Holding it for 450 ms starts a search. Swipes are left to the system's gesture navigation, and quick taps are passed through to the app underneath.
2. **The circle.** The service takes a screenshot and hands it to `CircleView`, which shows it full screen and turns your drawing into a rectangle.
3. **The search.** The selected area is cropped, saved as a PNG, and shared with Google Lens through `ShotProvider`.

| File | Purpose |
| --- | --- |
| `BarHoldService.java` | Detects the hold, takes the screenshot, and opens Lens |
| `CircleView.java` | Draws the overlay and handles the selection |
| `ShotProvider.java` | Gives Lens read access to the selected image |
| `SetupActivity.java` | Opens Accessibility settings from the app icon |

The hold time and the size of the strip are constants at the top of `BarHoldService`.

## Privacy

Bar Search has no internet permission, so it can't send anything anywhere itself. Its only permission is vibration.

A screenshot is only taken when you hold the bar. The full image stays in memory, and only the area you select is shared with Google Lens, which is then subject to Google's own privacy policy. That selection is kept in the app's private cache until the next search replaces it.

The service does not read the text or contents of your other apps.

## Limitations

- Apps that block screenshots, such as banking apps, can't be searched.
- Bar Search opens a specific screen inside the Google app. If Google renames it, searches will stop opening until `LENS` is updated in `BarHoldService`.

Bar Search is not affiliated with Google or Honor. Circle to Search and Google Lens are trademarks of Google LLC.
