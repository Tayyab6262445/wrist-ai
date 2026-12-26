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

Download `Wrist_AI.apk` from the latest release and install it once. After that, use **Check for updates** and **Update** on the Home tab.

## Updates

GitHub builds, tests, signs and releases the app on every push that raises `versionCode` in `AndroidManifest.xml`. See `PUBLISH.md`.

## Data

Weather and air quality: Open-Meteo and CAMS. Location is rounded to about 1 km for these.
