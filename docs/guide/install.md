# Install

Interval isn't on Google Play or the App Store yet. Until it is, you can build it and put it on your own phone.

## Android

You need a phone or emulator on Android 8 or newer and a Mac or Linux computer with Git. The first build takes a
while, most of it downloads. You don't need Android Studio: the build fetches its own Java and Android SDK.

1. On the phone, turn on **Developer options** (tap **Settings › About phone › Build number** seven times), then
   **USB debugging** in them.
2. Plug it into the computer and accept the prompt on the phone.
3. Get the code, build it and install it. The script finds the phone with `adb`, from Android's
   [platform tools](https://developer.android.com/tools/releases/platform-tools), which has to be on your `PATH`.

```sh
git clone https://github.com/smithjustinn84-netizen/interval.git
cd interval
tools/run_android.sh
```

The app opens on the phone. To update, run `git pull` and `tools/run_android.sh` again: your log and settings stay.

!!! note "Before you move to a store version"

    A version you built is signed with your own key, so a store version can't install over it. Export your log first
    (**Settings › Your data › Export**), uninstall, install the new one and import the file.

## iOS

You need a Mac with Xcode. `./kotlin run -m iosApp`, in the same folder, builds the app and opens it in the
simulator.

Next: [Getting started](getting-started.md).
