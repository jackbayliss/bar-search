# Bar Search: Circle to Search for Chinese Region Android Phones

[![build](https://github.com/jackbayliss/bar-search/actions/workflows/build.yml/badge.svg)](https://github.com/jackbayliss/bar-search/actions/workflows/build.yml)

**Get a Circle to Search style gesture on a Chinese (CN) version Android phone, without root.** Hold the bottom of your screen, circle anything, and search it with Google Lens.

<p align="center">
    <img src="art/demo.gif" width="320" alt="Holding the gesture bar on a Chinese Honor phone, circling a painting, and Google Lens identifying it as The Starry Night">
</p>

Bought a Chinese Honor phone and stuck with YOYO? This guide also covers [replacing YOYO with Google Gemini](#replace-yoyo-with-google-gemini-on-honor-phones).

- [Why Bar Search?](#why-bar-search)
- [Supported Phones](#supported-phones)
- [Download](#download)
- [Installation](#installation)
- [Usage](#usage)
- [Replace YOYO With Google Gemini on Honor Phones](#replace-yoyo-with-google-gemini-on-honor-phones)
- [Frequently Asked Questions](#frequently-asked-questions)
- [Building From Source](#building-from-source)
- [How It Works](#how-it-works)
- [Privacy](#privacy)
- [License](#license)

## Why Bar Search?

Chinese region phones are often cheaper, or the only way to get a particular model. The catch is the software. On the Chinese Honor firmware we tested, the Android system service behind Circle to Search is missing entirely, so there is no setting to turn it on, even with the Google app installed.

Bar Search brings the gesture back:

- **Circle, scribble, or tap** anything on your screen to search it with Google Lens
- **No root**, bootloader unlocking, or global ROM
- **Keeps your gestures**, so home, back, and recents work as normal
- **Tiny and private**, with no ads, no tracking, and no internet permission

## Supported Phones

| Phone | Software | Status |
| --- | --- | --- |
| Honor Magic 9 Pro (Chinese version) | MagicOS 11 | Tested and working |
| Other Android phones | Android 11 or newer | Not tested yet |

Nothing in Bar Search is specific to Honor, so it may also work on Chinese versions of phones from Xiaomi, Redmi, OnePlus, OPPO, vivo, and realme. If you try one, please open an issue and share how it went.

Your phone needs gesture navigation and a working [Google app](https://play.google.com/store/apps/details?id=com.google.android.googlequicksearchbox), which provides Google Lens.

## Download

**[Download the latest APK](https://github.com/jackbayliss/bar-search/releases/latest/download/bar-search.apk)**

Every change to the app is built by GitHub Actions and published automatically. You can find older versions on the [releases page](https://github.com/jackbayliss/bar-search/releases), or [build it yourself](#building-from-source).

## Installation

Copy the APK to your phone and open it, or install it over USB:

```shell
adb install -r bar-search.apk
```

Then, turn it on:

1. Open **Bar Search**. It takes you straight to your Accessibility settings.
2. Select **Bar Search** and switch it on.

If Android says the setting is restricted, open the app's info page in Settings, choose **Allow restricted settings** from the menu, and try again.

### Stop Your Phone Closing Bar Search

Chinese Android software closes background apps aggressively, which can stop the gesture from working. On Honor phones, open **Settings > Battery > App launch**, set Bar Search to **Manage manually**, and leave all three options on. Other brands have a similar auto-start or battery setting.

## Usage

Hold the middle of the bottom edge until you feel a tick. The screen freezes, and you can then:

| Gesture | Result |
| --- | --- |
| Circle or scribble | Searches the area you drew over |
| Tap | Searches the area around your finger |
| Back, or the ✕ | Closes without searching |

## Replace YOYO With Google Gemini on Honor Phones

On Chinese Honor phones, YOYO takes over as the voice assistant and switches itself back on if you change it. Turning YOYO off first lets Google take its place, so holding the power button opens Gemini. Bar Search doesn't need this, but the two work well together.

This was tested on the Chinese Honor Magic 9 Pro with MagicOS 11. It doesn't need root, and nothing is uninstalled.

> [!WARNING]
> Honor's AI call features, such as call summaries and automatic answering, rely on YOYO and will stop working.

First, install the Google and Gemini apps, and choose Google as the digital assistant in your phone's default app settings. Then, turn off YOYO [with a computer](#with-a-computer) or [on the phone itself](#without-a-computer-using-shizuku).

### With a Computer

You need [adb](https://developer.android.com/tools/adb) on your computer, and USB debugging turned on in your phone's developer options. Connect the phone, then turn off YOYO and hand its role to Google:

```shell
adb shell pm disable-user --user 0 com.hihonor.magicvoice
adb shell settings put secure voice_interaction_service com.google.android.googlequicksearchbox/com.google.android.voiceinteraction.GsaVoiceInteractionService
adb shell am force-stop com.google.android.googlequicksearchbox
```

Then, [keep Google running](#keep-google-running).

### Without a Computer, Using Shizuku

[Shizuku](https://shizuku.rikka.app/) lets other apps run the same commands directly on your phone, without root.

> [!NOTE]
> We have only tested the computer method so far. If you try this one, please open an issue and share how it went.

1. Install [Shizuku](https://shizuku.rikka.app/download/) and [aShell You](https://f-droid.org/en/packages/in.hridayan.ashell), a free, open source app for running commands.
2. Turn on **Wireless debugging** in your phone's developer options. You need to be connected to Wi-Fi.
3. Open Shizuku and follow its [wireless debugging steps](https://shizuku.rikka.app/guide/setup/) to pair and start it.
4. Open aShell You, choose to run commands on this device, and allow it to use Shizuku.
5. Run these commands one at a time:

```shell
pm disable-user --user 0 com.hihonor.magicvoice
```

```shell
settings put secure voice_interaction_service com.google.android.googlequicksearchbox/com.google.android.voiceinteraction.GsaVoiceInteractionService
```

```shell
am force-stop com.google.android.googlequicksearchbox
```

Shizuku stops when your phone restarts, but these changes don't depend on it. Once you're done, you may turn off Wireless debugging and uninstall both apps.

### Keep Google Running

Open **Settings > Battery > App launch** and set both Google and Gemini to **Manage manually** with all three options on. Without this, the phone closes Google in the background and the power button only works some of the time.

The change survives a restart, but a major system update could bring YOYO back. If it does, run the commands again.

### Bringing YOYO Back

Run these commands from a computer. If you're using Shizuku, leave out `adb shell`:

```shell
adb shell pm enable com.hihonor.magicvoice
adb shell settings put secure voice_interaction_service com.hihonor.magicvoice/com.hihonor.magicvoice.voiceui.service.MagicVoiceInteractionService
```

## Frequently Asked Questions

### Why doesn't Circle to Search work on my Chinese phone?

Circle to Search needs support built into the phone's software, and Google only offers it on selected models. Installing the Google app doesn't add the missing part. Bar Search doesn't need it, because it takes its own screenshot and sends your selection to Google Lens.

### Is this the real Circle to Search?

No. It's an independent app with a similar gesture, and the results come from Google Lens.

### Do I need root or a global ROM?

No. Bar Search is a normal app that you can uninstall at any time.

### Do I need a computer?

No. Bar Search installs like any other app, and you can turn off YOYO on the phone itself [using Shizuku](#without-a-computer-using-shizuku).

### How do I turn off YOYO on my Honor phone?

Follow [Replace YOYO With Google Gemini](#replace-yoyo-with-google-gemini-on-honor-phones). It takes three commands, doesn't need root, and can be undone. Afterwards, holding the power button opens Gemini instead of YOYO.

### Why do links, notifications, or apps stall on my Chinese Honor phone?

Honor's battery manager freezes apps in the background. In our testing it left Chrome showing blank pages when opening links. Setting the affected app to **Manage manually** under **Settings > Battery > App launch** fixed it.

### Why can't I search some apps?

Apps that block screenshots, such as many banking apps, can't be searched.

### Why did searches stop opening?

Bar Search opens a specific screen inside the Google app. If a Google update renames it, the `LENS` constant in `BarHoldService` needs updating. Please open an issue if this happens.

## Building From Source

There is no Gradle and there are no dependencies. You need JDK 17 or newer, Android SDK Platform 36, and Android SDK Build Tools 35.0.0. A single script compiles, packages, and signs the app:

```shell
./build.sh
```

This creates `bar-search.apk` in the project root. On Windows, run the script from Git Bash. If the script can't find your Android SDK, set `ANDROID_HOME` to its location.

### Signing

The first build creates a `debug.keystore` file, and later builds reuse it. Keep a copy somewhere safe: Android only installs an update if it was signed with the same key as the version already on the phone.

GitHub Actions needs the same key to publish releases that install as updates. Without it, each release is signed with a new key. If you fork this repository, add your key as a secret:

```shell
base64 < debug.keystore | gh secret set KEYSTORE_BASE64
```

## How It Works

Bar Search is an accessibility service, because that is how Android lets an ordinary app draw over the screen, take a screenshot, and perform a tap.

1. **The strip.** `BarHoldService` places an invisible strip over the middle of the bottom edge. Holding it for 450 ms starts a search. Swipes are left to the system's gesture navigation, and quick taps are passed through to the app underneath.
2. **The circle.** The service takes a screenshot and hands it to `CircleView`, which shows it full screen and turns your drawing into a rectangle.
3. **The search.** The selected area is cropped, saved as a PNG, and shared with Google Lens through `ShotProvider`.

The hold time and the size of the strip are constants at the top of `BarHoldService`.

## Privacy

Bar Search has no internet permission, so it can't send anything anywhere itself. Its only permission is vibration.

A screenshot is only taken when you hold the bar. The full image stays in memory, and only the area you select is shared with Google Lens, which is then subject to Google's own privacy policy. That selection is kept in the app's private cache until the next search replaces it.

The service does not read the text or contents of your other apps.

## License

Bar Search is open-sourced software licensed under the [MIT license](LICENSE.md).

Bar Search is not affiliated with Google or Honor. Circle to Search, Gemini, and Google Lens are trademarks of Google LLC.
