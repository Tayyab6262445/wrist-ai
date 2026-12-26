# Wrist AI

A native Android assistant that answers when you tap the voice icon on a Bluetooth calling smartwatch, and speaks your alerts on the watch.

Built for the Faster NERV Watch 2 Pro with the GloryFit app and a Pixel 8 Pro. It never writes to the watch: it only uses the watch's call and media audio, plus normal Android features.

## What it does

- **Voice assistant** on the watch, using your own Gemini API key
- **Spoken alerts:** calls, messages, email, prayer times, weather, places, tasks
- **Guardian:** walk coach, heart rate alerts, sitting reminders, air quality and a morning report. Watch data is read from Android Health Connect and stays on the phone.
- **Protocols, expenses, calendar and emergency texts**

Guardian is not a medical device.

## Install

Download `Wrist_AI.apk` from the latest release. After that, use **Update now** or **Check for updates** in the app.

## Build

On Debian or Ubuntu: `apt install aapt dalvik-exchange zipalign apksigner libandroid-23-java default-jdk-headless`

You also need an `android.jar` from Android 14 or newer. Then run:

    ANDROID_NEW=/path/to/android.jar ./build.sh

The first build creates `key.jks` and `key.pass`. Keep both private and backed up. An update only installs over an app signed with the same key.

## Release

Raise `versionCode` in `AndroidManifest.xml`, build, then publish a release tagged with that number (for example `v14`) with `Wrist_AI.apk` attached.

## Data

Weather and air quality: Open-Meteo and CAMS. Location is rounded to about 1 km for these.
