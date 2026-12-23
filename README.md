# Klip

**A seamless bridge for text and images.**

A little clipboard sync app, built with Jetpack Compose. Local network only, no cloud, no account.

<p align="center">
  <img src="docs/screenshots/home.png" width="280" alt="Klip home screen with the paired laptop and clipboard history">
  &nbsp;&nbsp;
  <img src="docs/screenshots/intro.png" width="280" alt="Klip intro screen">
</p>

## Looks

Material 3 with **dynamic color**, so Klip picks up your wallpaper's colors (Android 12+) and follows light or dark mode.

Big collapsing title, soft rounded cards, swipe between history filters, and gentle haptics. The UI talks in casual Indonesian.

## Features

- Scan a QR code once, and it reconnects on its own
- Syncs both ways between phone and laptop
- New screenshots are sent without copying them first
- Clipboard history you can filter, expand and copy again
- A card tells you when a new version is out

## What's supported

| | |
| --- | --- |
| Content | Text and images |
| Phone | Android 10+, arm64 |
| Laptop | Linux with X11 (tested on Linux Mint 22, Cinnamon) |
| Auto copy | Root (KernelSU, Magisk) or a one-time ADB grant |
| Not yet | Wayland, multiple devices |

## Install

You need both halves: the app on your phone and Klip Desktop on your laptop.

| Device | Download | File |
| --- | --- | --- |
| Android phone | [**Get the APK**](https://github.com/naheeju/klip/releases/latest) | `klip-<version>.apk` |
| Linux laptop | [**Get the .deb**](https://github.com/naheeju/klip-desktop/releases/latest) | `klip_<version>_amd64.deb` |

1. On the laptop, install the package from your Downloads folder:

   ```bash
   sudo apt install ./klip_*_amd64.deb
   ```

2. On the phone, open the APK and allow the install if Android asks.
3. Open **Klip** on both. Click **Sambungkan HP** on the laptop, then tap **Scan kode QR** on the phone.

To send what you copy on the phone, turn on auto copy in the app: tap **Aktifin pakai root**, or follow the ADB steps in its help sheet.
