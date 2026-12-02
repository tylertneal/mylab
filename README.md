<div align="center">

<img src="docs/icon.svg" width="96" alt="MyLab icon">

# MyLab

**All your self-hosted tools, one tap away.**

An Android launcher for your homelab: each tool gets an icon, opens in a mobile-friendly view, and can sign you in automatically.

[![Latest release](https://img.shields.io/github/v/release/tylertneal/mylab?include_prereleases&label=release&color=3949AB)](https://github.com/tylertneal/mylab/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/tylertneal/mylab/build.yml?branch=main&label=build)](https://github.com/tylertneal/mylab/actions/workflows/build.yml)
![Status](https://img.shields.io/badge/status-alpha-orange)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white)

[**Download the latest APK**](https://github.com/tylertneal/mylab/releases/latest) · [Features](#features) · [Screenshots](#screenshots) · [Getting started](#getting-started) · [FAQ](#faq)

</div>

---

## Why MyLab?

If you self-host, you probably have a dozen bookmarks like `http://192.168.1.10:8096`, a password manager full of logins, and a browser that keeps showing you the desktop layout. MyLab replaces all of that with one home screen made for your homelab.

> [!NOTE]
> MyLab is in **alpha**. It works, but expect rough edges. See [Versioning](#versioning) for how releases are numbered.

## Features

| | |
|---|---|
| 🧩 **One home for every tool** | A scrolling grid of icons for all your services. Long-press to edit, reorder, delete or pin to your phone's home screen. |
| 🖼️ **Logos found for you** | Paste the project's GitHub link and MyLab finds the logo: from the repo's own files, the project's GitHub avatar, or the site's icon. |
| 📱 **Mobile view first** | Every tool opens in a clean, full-screen mobile view. Switch to the **desktop site** only when you want it. |
| 🔐 **Automatic sign-in** | Saves your username and password, fills them in for you, and can press the sign-in button too. Works with HTTP basic auth as well. |
| 🛡️ **Private by design** | Passwords are encrypted with a key in the Android Keystore. No accounts, no cloud, no tracking. Your data never leaves the phone. |
| 🏠 **Made for home servers** | Plain `http://` and LAN IPs work, and self-signed certificates can be trusted per app. File uploads, downloads and full-screen video work too. |
| 🎨 **Material You** | Follows your wallpaper colors and dark mode on Android 12+. |

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="230" alt="Home grid"><br><sub><b>All your tools in one grid</b></sub></td>
    <td align="center"><img src="docs/screenshots/home_dark.png" width="230" alt="Home grid in dark mode"><br><sub><b>Dark mode</b></sub></td>
    <td align="center"><img src="docs/screenshots/app_menu.png" width="230" alt="Long-press menu"><br><sub><b>Long-press for options</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/edit.png" width="230" alt="Add or edit an app"><br><sub><b>Add an app in seconds</b></sub></td>
    <td align="center"><img src="docs/screenshots/web_mobile.png" width="230" alt="Mobile view"><br><sub><b>Opens in mobile view</b></sub></td>
    <td align="center"><img src="docs/screenshots/web_desktop.png" width="230" alt="Desktop view"><br><sub><b>Desktop site when you need it</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/web_menu.png" width="230" alt="In-app menu"><br><sub><b>Quick actions in every app</b></sub></td>
    <td align="center"><img src="docs/screenshots/autofill.png" width="230" alt="Login filled in automatically"><br><sub><b>Your login, filled in for you</b></sub></td>
    <td></td>
  </tr>
</table>

<sub>Screenshots are taken automatically from the real app in an Android emulator on every change (see <a href=".github/workflows/screenshots.yml">screenshots.yml</a>), using public demo sites.</sub>

## Getting started

### 1. Install

1. On your phone, open the [**latest release**](https://github.com/tylertneal/mylab/releases/latest) and download the `.apk` file.
2. Open the file. If Android asks, allow your browser to install unknown apps.
3. Later releases install as updates over the old one, and your saved apps carry over.

Requires **Android 8.0 or newer**.

### 2. Add your first tool

Tap **+** in the top-right corner and fill in:

| Field | Example | Notes |
|---|---|---|
| **Name** | `Jellyfin` | Shown under the icon. |
| **URL** | `http://192.168.1.10:8096` | If you leave out `http://` or `https://`, MyLab picks one: `http://` for LAN addresses, `https://` for everything else. |
| **Username / Password** | | Optional. Used to sign you in. |
| **Sign in automatically** | on / off | When on, MyLab also presses the sign-in button for you. |
| **GitHub URL** | `https://github.com/jellyfin/jellyfin` | Used to find the logo. A direct link to an image also works. |

Tap **Find icon** to preview the logo, then save.

### 3. Use it

- **Tap** an icon to open the tool in mobile view.
- In an open tool, use **⋮** for **Desktop site**, **Fill in login**, **Copy password**, **Open in browser** and more.
- **Long-press** an icon to open the desktop site directly, edit, reorder, delete, or add it to your home screen.

## How it works

<details>
<summary><b>Sign-in and password security</b></summary>

- Passwords are encrypted with AES-256-GCM using a key that is created and stored in the **Android Keystore**. The key never leaves the phone's secure hardware.
- App backups are turned off, so your logins can't be copied off the phone by Android backup.
- Your login is filled in **only on the tool's own address**. If a page redirects somewhere else, MyLab doesn't fill anything there.
- With **Sign in automatically** on, MyLab presses the sign-in button at most once per visit, so a wrong password can't cause a login loop.
- Sites behind **HTTP basic auth** (for example an nginx or Traefik password prompt) get your saved login automatically.

</details>

<details>
<summary><b>How icons are found</b></summary>

MyLab tries these sources in order and uses the first image that looks like an icon:

1. **A direct image link**, if you paste one into the GitHub field.
2. **Logo files in the repo.** MyLab lists the repo's files with the GitHub API and ranks names like `logo.png`, `icon.png` and `apple-touch-icon.png`. It skips test, screenshot and vendor folders.
3. **The GitHub owner's avatar**, which is the project logo for most projects.
4. **The tool's own website icon** (apple-touch-icon or favicon).

If none of those works, MyLab shows a colored letter tile.

</details>

<details>
<summary><b>Mobile and desktop view</b></summary>

Tools open with your phone's normal mobile browser identity, so responsive sites show their phone layout. **Desktop site** switches to a desktop Chrome identity and forces a 1280-pixel-wide page, so even responsive sites show their full desktop layout. Pinch to zoom works in both views.

</details>

<details>
<summary><b>Home server friendly</b></summary>

- Plain `http://` addresses and LAN IPs work.
- **Self-signed certificates:** MyLab asks before continuing. Choose **Always trust** or turn on **Trust self-signed certificate** for that tool.
- Certificates from your own CA work if the CA is installed on the phone (*Settings → Security → Encryption & credentials*).
- **File uploads** (for example Nextcloud or Immich), **downloads** (saved to *Downloads*) and **full-screen video** (for example Jellyfin) all work.

</details>

## FAQ

**Is this on the Play Store?**
Not yet. During the alpha, install it from [Releases](https://github.com/tylertneal/mylab/releases).

**Does MyLab work outside my home network?**
MyLab opens whatever URL you give it. To reach your tools away from home, use a VPN such as WireGuard or Tailscale, or a reverse proxy, and enter that address.

**Will updating delete my apps?**
No. Every build is signed with the same key, so new versions install as updates and keep your data. Uninstalling MyLab does delete them.

**The wrong logo was picked. How do I fix it?**
Edit the app and paste a direct link to the image you want into the GitHub field, for example a `raw.githubusercontent.com/...png` link.

## Versioning

MyLab is in **alpha** and uses [semantic versioning](https://semver.org): `MAJOR.MINOR.PATCH`.

| Change | Example | When |
|---|---|---|
| **Patch** | `0.3.0` → `0.3.1` | Bug fixes and small tweaks |
| **Minor** | `0.3.1` → `0.4.0` | New features |
| **Major** | `0.9.0` → `1.0.0` | First stable release |

### Publishing a release

The current version is in the [`VERSION`](VERSION) file. To publish a release, change that number and push to `main`. GitHub Actions builds the APK, tags it `v<version>` and publishes it with a list of changes since the last release.

Pushes that don't change `VERSION` still build the app to check it compiles, but they don't publish anything.

## Building from source

The project uses Kotlin and Android Views (minSdk 26, targetSdk 35).

```bash
git clone https://github.com/tylertneal/mylab.git
cd mylab
gradle assembleRelease      # Gradle 8.14+, JDK 17
# APK: app/build/outputs/apk/release/app-release.apk
```

You can also open the folder in **Android Studio** and press **Run**.

| Path | What's there |
|---|---|
| `app/src/main/java/com/mylab/launcher/` | App code: grid (`MainActivity`), add/edit (`EditAppActivity`), web view (`WebAppActivity`), icon lookup (`IconFetcher`), encryption (`Crypto`) |
| `VERSION` | The current version. Change it to publish a release |
| `.github/workflows/build.yml` | Builds the APK on every app change and publishes a release when `VERSION` changes |
| `.github/workflows/screenshots.yml` + `scripts/` | Runs the app in an emulator and updates the screenshots |

> [!IMPORTANT]
> The signing key `app/mylab-shared.jks` is committed on purpose, so every build is signed the same way and installs as an update. It's only for this personal project. Don't reuse it for anything you publish.
