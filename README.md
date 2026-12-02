# DeviceInfo — in-depth Android hardware & software report

An Android app that shows **detailed hardware and software information** about
your phone or tablet, and can export it as HTML or text. It's the mobile
companion to [PCInfo](https://github.com/github1989s/PCInfo).

## Install

Download **[`DeviceInfo.apk`](DeviceInfo.apk)** (in this repo) to your Android
device and open it. When Android warns about installing from an unknown source,
allow it for this file, then install. Grant **Location** and **Phone**
permissions when asked — they unlock the Wi-Fi name and SIM/network details.

Works on **Android 5.0 (API 21) and newer**. The APK is debug-signed for
sideloading (not a Play Store release).

## What it reports

- **Device & Build** — manufacturer, brand, model, SoC maker/model, board,
  bootloader, baseband, full build fingerprint, build date, emulator & root detection.
- **Operating System** — Android version, API level, security patch, kernel,
  uptime, language, timezone.
- **CPU** — all ABIs (32/64-bit), cores, processor name, min/max frequency,
  governor, CPU features.
- **Memory** — total / free / used RAM, low-memory threshold, per-app heap limits.
- **Storage** — internal, system and shared storage totals and free space.
- **Display** — resolution, density, exact dpi, screen size, refresh rate,
  supported modes, HDR support.
- **Battery** — level, status, health, technology, temperature, voltage,
  capacity, charge counter, current, charge cycles (Android 14+).
- **Network** — connection type, link speeds, Wi-Fi SSID/speed/signal/frequency/
  BSSID/IP, and all interface IPs.
- **Mobile / SIM** — operator, SIM state, phone type, network type (4G/5G),
  data state, SIM slots.
- **Cameras** — each camera: front/back, megapixels, resolution, focal length,
  aperture, sensor size, flash.
- **Sensors** — full list with vendor and power draw.
- **Hardware features** — NFC, Bluetooth, fingerprint, GPS, gyroscope, barometer,
  USB-OTG, secure chip and more.
- **Installed apps** — total packages, user vs system counts, and the full list
  with versions.

Problems (worn battery, low storage, root) are flagged in red/orange/green, and
the **Share** / **Save file** buttons export the full report.

## Build from source

Requires the Android SDK (platform 34, build-tools 34.0.0) and JDK 17+.

```bash
./gradlew assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk
```

## Notes

- Some values Android deliberately hides from all apps (IMEI, hardware serial,
  battery design capacity); those are not shown because the OS blocks them.
- No third-party libraries — the app uses only the Android framework, so it's
  tiny (~30 KB) and needs no network to build beyond the SDK/Gradle.
