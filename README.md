# MyLab

An Android launcher for your self-hosted tools. Every tool gets an icon on a scrolling grid, opens in a mobile web view, and can sign you in automatically.

## Install

1. Open the [latest release](../../releases/latest) on your phone and download **MyLab.apk**.
2. Open the file. If Android asks, allow your browser to install unknown apps.
3. Each new build installs as an update over the old one, and your saved apps carry over.

A new APK is built automatically by GitHub Actions on every push to `main`.

## Using it

- **Add an app:** tap **+**. Enter a name, the URL, an optional username and password, and the project's GitHub URL so MyLab can find its logo.
- **Open an app:** tap its icon. Apps open in mobile layout.
- **Desktop layout:** in an open app, choose ⋮ → **Desktop site**. You can also long-press an icon and choose **Open desktop site**.
- **More options:** long-press an icon to edit, reorder, delete or pin it to your home screen.

### Logins

- Passwords are encrypted with a key in the Android Keystore and never leave the phone.
- MyLab fills in your login only on the app's own address. If **Sign in automatically** is on, it also presses the sign-in button once per visit.
- Sites protected by HTTP basic auth (for example behind an nginx password) are signed in automatically.
- For self-signed certificates, you'll be asked once. Choose **Always trust** or turn on **Trust self-signed certificate** for that app.

### Icons

MyLab tries these sources in order:

1. A direct image link, if you paste one into the GitHub field.
2. Logo or icon images in the repo, such as `logo.png` or `assets/icon.png`.
3. The GitHub owner's avatar, which is usually the project logo.
4. The app's own site icon.

If none of those works, it uses a colored letter tile.

## Building locally

Open the folder in Android Studio and press Run, or use:

```
gradle assembleRelease   # Gradle 8.14+
```

The signing key `app/mylab-shared.jks` is committed on purpose, so every build is signed the same way and installs as an update. It only signs this personal app; don't reuse it for anything published.
