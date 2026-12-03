<div align="center">

<img src="docs/icon.svg" width="96" alt="MyLab icon">

# MyLab

**All your self-hosted tools, one tap away.**

An Android launcher for your homelab: each tool gets an icon, opens in a mobile-friendly view, and can sign you in automatically.

[![Latest release](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Ftylertneal%2Fmylab%2Fmain%2Fdocs%2Fbadges%2Frelease.json)](https://github.com/tylertneal/mylab/releases/latest)
[![Build](https://github.com/tylertneal/mylab/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/tylertneal/mylab/actions/workflows/build.yml)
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
| 🧩 **One home for every tool** | A scrolling grid of icons for all your services, with 3 to 6 apps per row. Long-press to edit, reorder, delete or pin to your phone's home screen. |
| 🔎 **Icon search** | Search for any app's logo by name, right inside MyLab, from a library of thousands of self-hosted app icons and GitHub projects. Or skip it, and MyLab picks one automatically. |
| 📱 **Mobile view first** | Every tool opens in a clean, full-screen mobile view. Switch to the **desktop site** only when you want it. |
| 🔐 **Automatic sign-in** | Saves your username and password, fills them in for you, and can press the sign-in button too. Works with HTTP basic auth as well. |
| 🔒 **Optional app lock** | Unlock with your fingerprint, face, phone screen lock, or a separate MyLab password. Showing or copying a saved password asks again, and screenshots are blocked. |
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
    <td align="center"><img src="docs/screenshots/icon_search.png" width="230" alt="Icon search"><br><sub><b>Search for any app's icon</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/settings.png" width="230" alt="App lock settings"><br><sub><b>Optional app lock</b></sub></td>
    <td></td>
    <td></td>
  </tr>
</table>

<sub>Screenshots are taken automatically from the real app in an Android emulator on every change (see <a href=".github/workflows/screenshots.yml">screenshots.yml</a>). They use public demo sites, plus a local demo login page for the auto-fill example.</sub>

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
| **Icon** | Tap **Search icons** | Type the app's name and tap a logo. If you skip this, MyLab picks one automatically when you save. |
| **GitHub or image link** | `https://github.com/jellyfin/jellyfin` | Optional. Uses that project's logo, or a direct image link. |

Then tap ✓ to save.

### 3. Use it

- **Tap** an icon to open the tool in mobile view.
- In an open tool, use **⋮** for **Desktop site**, **Fill in login**, **Copy password**, **Open in browser** and more.
- **Long-press** an icon to open the desktop site directly, edit, reorder, delete, or add it to your home screen.
- **Change how many apps fit per row** in ⋮ → **Settings** → **Apps per row**.
- **Lock the app** in ⋮ → **Settings** → **App lock**.

## How it works

<details>
<summary><b>Password security and app lock</b></summary>

**How passwords are stored**
- Passwords are encrypted with AES-256-GCM using a key that is created and kept in the **Android Keystore**, which is secure hardware on most phones. The key can't be read out, not even by MyLab.
- The encrypted passwords live in MyLab's private storage, which other apps can't access. App backups are turned off, so they're never copied off the phone.
- Your login is filled in **only on the tool's own address**. If a page redirects somewhere else, MyLab doesn't fill anything there. With **Sign in automatically** on, MyLab presses the sign-in button at most once per visit.
- Sites behind **HTTP basic auth** (for example an nginx or Traefik password prompt) get your saved login automatically.

**App lock** (optional, in ⋮ → Settings)
- Unlock with **fingerprint, face or your phone's screen lock**, or with a **separate MyLab password**, which can also allow fingerprint.
- Choose when MyLab locks again after you leave it: immediately, after 1 minute or after 5 minutes.
- With the lock on, **showing or copying a saved password** needs an unlock within the last minute, and **screenshots and the recent-apps preview** of MyLab are blocked.
- A MyLab password is never stored. Only a salted PBKDF2-SHA256 hash is kept, and after 5 wrong attempts MyLab makes you wait, longer each time.

**Good to know**
- On plain `http://` addresses, your password travels over the network unencrypted, just as it would in a browser. Use `https://` where you can.
- Once a password is filled into a page, scripts on that page can read it. That's true for every password manager's auto-fill.

</details>

<details>
<summary><b>How icons are found</b></summary>

**Search icons** looks in two places:

- The **icon library**: the open-source [dashboard-icons](https://github.com/homarr-labs/dashboard-icons) collection, with thousands of icons for self-hosted apps. The list is cached on your phone for a week.
- **GitHub projects** matching the name. Picking one uses that project's logo.

If you don't pick an icon, MyLab chooses one when you save:

1. If you pasted a **GitHub or image link**: a direct image link is used as is. For a repo, MyLab looks for logo files such as `logo.png` or `icon.png` in the repo (skipping test and screenshot folders), then uses the GitHub owner's avatar.
2. Otherwise, an **icon library** icon whose name matches the app's name.
3. The tool's **own website icon** (apple-touch-icon or favicon).
4. If none of those works, a colored **letter tile**.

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
No. Every release is signed with the same private key, so new versions install as updates and keep your data. Uninstalling MyLab does delete them.

**Why did 0.4.0 ask me to uninstall first?**
Releases before 0.4.0 were signed with a key that was public in this repo. From 0.4.0 on, they're signed with a private key, so Android sees 0.4.0 as a different app. Uninstall the old version once, install 0.4.0, and add your apps again. Later updates install normally.

**The wrong logo was picked. How do I fix it?**
Edit the app and tap **Search icons** to choose another one, or paste a direct link to the image you want.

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

### Signing key

Releases are signed with a private key stored as GitHub Actions secrets. It's never committed to the repo. A release can't be published without it, so every release is signed the same way and installs as an update.

| Secret | Contains |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | The keystore file, base64-encoded |
| `SIGNING_STORE_PASSWORD` | The keystore password |
| `SIGNING_KEY_ALIAS` | The key name (`mylab`) |
| `SIGNING_KEY_PASSWORD` | The key password |

Keep a backup of the keystore in a password manager. If it's lost, future updates can't install over existing copies of MyLab. Local and check builds without the secrets use Android's throwaway debug key.
