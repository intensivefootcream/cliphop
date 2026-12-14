<p align="center">
  <img src="docs/images/banner.png" alt="ClipHop: copy on your iPhone, paste on your Android phone or tablet" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Download APK" src="https://img.shields.io/badge/Download-APK-1FA68C?style=for-the-badge&logo=android&logoColor=white"></a>
  &nbsp;
  <a href="#compatibility"><img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-172B3A?style=for-the-badge"></a>
  &nbsp;
  <a href="#on-the-iphone-one-time-about-5-minutes"><img alt="iPhone: Shortcuts app" src="https://img.shields.io/badge/iPhone-Shortcuts%20app-172B3A?style=for-the-badge&logo=apple&logoColor=white"></a>
  &nbsp;
  <a href="#build-from-source"><img alt="Size about 100 KB" src="https://img.shields.io/badge/Size-~100%20KB-172B3A?style=for-the-badge"></a>
  &nbsp;
  <a href="#permissions"><img alt="ClipHop server: none" src="https://img.shields.io/badge/ClipHop%20server-none-2E9E5B?style=for-the-badge"></a>
</p>

<p align="center"><b>Copy something on your iPhone, tap once, and it's on your Android device's clipboard. No account with us, no server in between.</b></p>

---

## The problem

You find an address, a booking code or a link on your iPhone and you need it on your Android phone or tablet. Copy and paste should take a second. Across the two ecosystems it doesn't.

- **Apple's Universal Clipboard only works between Apple devices** that are signed in to the same Apple Account, with Bluetooth, Wi-Fi and Handoff on. An Android device can't take part. ([Apple](https://support.apple.com/102430))
- **Sending it to yourself** through a chat app or email works, but it's several taps, it fills your chats with notes to yourself, and the text sits on that service's servers.
- **Clipboard-sync services** need somewhere to pass your text through. Unless you run that server yourself, it's someone else's, and it sees what you copy: passwords, codes, addresses.
- **iOS protects the clipboard.** Since iOS 16, apps must ask before they paste from other apps, and nothing can quietly read your clipboard in the background. ([MacRumors](https://www.macrumors.com/2022/06/06/ios-16-require-apps-ask-users-access-clipboard), [MacRumors](https://macrumors.com/2022/10/17/ios-16-1-paste-from-other-apps-settings)) So any honest solution needs one tap on the iPhone.

## The fix

**ClipHop makes that one tap count.** A Shortcut on the iPhone reads the clipboard and sends it to the ClipHop app on your Android device, which puts it straight on its clipboard.

```mermaid
flowchart LR
    I["📱 iPhone<br/>tap “Hop to Android”"] -->|"Same Wi-Fi<br/><sub>direct, never leaves your network</sub>"| T["📋 ClipHop on Android"]
    I -->|"Anywhere<br/><sub>“Hop via Dropbox”</sub>"| D[("☁️ Your own Dropbox<br/>Apps/ClipHop")]
    D -->|"<sub>Android device is notified, downloads,<br/>then deletes the file</sub>"| T
    T --> C(["Paste in any Android app"])
```

| Mode | How the clip travels | What you need |
|---|---|---|
| **Same Wi-Fi** | iPhone → Android device, directly over your home network. Nothing goes to the internet. | Both on the same Wi-Fi |
| **Anywhere** | iPhone → a file in **your own** Dropbox (folder *Apps/ClipHop*) → Android device, which deletes it right away | A free Dropbox account |

There is no ClipHop server. Your Android device is the receiver, and in Anywhere mode the only cloud involved is your own Dropbox.

## What makes it different

| | Typical clipboard-sync app | **ClipHop** |
|---|---|---|
| Where your clips go | Through the service's servers | **Straight to your Android device, or through your own Dropbox only** |
| Account | Usually an account with the service | **None on Wi-Fi. Your own Dropbox for Anywhere** |
| Cost | Varies | **Free, open source** |
| iPhone side | A separate app to install | **A Shortcut you build once in Apple's Shortcuts app** |
| Dropbox access | n/a | **One folder only (App folder permission), not your other files** |
| Clip left behind in the cloud | Varies | **Deleted as soon as your Android device has it** |
| One-tap triggers | Varies | **Back Tap, Action button, Home Screen or Control Center** |
| App size on Android | Usually several MB | **About 100 KB, no third-party libraries** |

## Previews

<table>
  <tr>
    <td width="44%" valign="top"><img src="docs/images/preview-app.png" alt="ClipHop main screen on Android"><br><sub><b>The Android app:</b> status, the two modes, the setup QR code and recent clips (tap one to copy it again)</sub></td>
    <td valign="top">
      <img src="docs/images/preview-iphone-setup.png" alt="Setup page on the iPhone with Copy buttons" width="60%"><br><sub><b>iPhone setup page:</b> scan the QR code and your Android device serves the exact Shortcut steps, with your values and Copy buttons</sub>
      <br><br>
      <img src="docs/images/preview-notification.png" alt="ClipHop notifications on Android"><br><sub><b>Notifications:</b> each clip as it arrives, with <i>Copy again</i></sub>
    </td>
  </tr>
</table>

<sub>The Android previews are drawn from the app's own layout, colours and text. The iPhone setup page is the real page the app serves, rendered in a browser. Device screenshots will follow.</sub>

## Install

### On your Android phone or tablet

1. Download **`ClipHop.apk`** from the [latest release](../../releases/latest).
2. Open it. If Android asks, allow your browser or *My Files* to **install unknown apps**.
3. Open **ClipHop**, tap **Start receiving**, and go through the **One-time setup** list.
4. For Anywhere mode, tap **Connect Dropbox**, sign in and tap **Allow**, then switch back to ClipHop.

### On the iPhone (one time, about 5 minutes)

1. Open the **Camera** and point it at the QR code in ClipHop on your Android device. Tap the link. This works on **any network**.
2. A page opens with the steps and your own values. Build **Hop to Android** (Wi-Fi) in the **Shortcuts** app, and **Hop via Dropbox** (Anywhere) if you connected Dropbox. Use the **Copy** buttons.
3. Make it one tap: **Settings → Accessibility → Touch → Back Tap → Double Tap →** your Shortcut, or put it on the **Action button**, Home Screen or Control Center.

> 🔒 The setup page is a static page on GitHub Pages ([`docs/setup`](docs/setup/index.html)). Your codes travel in the link **after the `#`**, which browsers never send to any server, so GitHub only ever serves the empty page. Can't scan? Use **Share setup link** in the app and send it to yourself. On the same Wi-Fi, the app also serves the same page itself, with no internet needed.

<details>
<summary><b>The two Shortcuts, written out</b></summary>

**Hop to Android** (Same Wi-Fi)
1. **Get Clipboard**
2. **Get Contents of URL** → `http://<device address>:8765/clip`, Method **POST**, Header `X-ClipHop-Token` = *your pairing code*, Request Body **JSON** with a Text field `text` = **Clipboard**
3. *(optional)* **Show Notification** → **Contents of URL**

**Hop via Dropbox** (Anywhere)
1. **Get Contents of URL** → `https://api.dropboxapi.com/oauth2/token`, Method **POST**, Request Body **Form**: `grant_type` = `refresh_token`, `refresh_token` = *shown on the setup page*, `client_id` = *the app key*
2. **Get Dictionary Value** → `access_token` in **Contents of URL**
3. **Get Clipboard**
4. **Get Contents of URL** → `https://content.dropboxapi.com/2/files/upload`, Method **POST**, Headers `Authorization` = `Bearer ` + **Dictionary Value**, `Dropbox-API-Arg` = `{"path":"/clip.txt","mode":"add","autorename":true}`, `Content-Type` = `application/octet-stream`, Request Body **File** = **Clipboard**
5. *(optional)* **Show Notification** → "Sent to Android"

The setup page fills in the address, pairing code, refresh token and app key for you.
</details>

## Permissions

| Permission | Why | Needed? |
|---|---|---|
| **Internet / network state** | Runs the small receiver on your Wi-Fi (port 8765) and talks to your Dropbox | **Required** |
| **Notifications** | Shows each clip as it arrives, with *Copy again*, and the "ClipHop is ready" notification | Recommended |
| **Ignore battery optimisation** | Stops Android (and Samsung's One UI) from putting ClipHop to sleep while it waits for clips | Recommended |
| **Foreground service** | Keeps the receiver running while the app is in the background | Required (automatic) |
| **Run at startup** | Starts receiving again after a reboot, if it was on | Automatic |
| **Quick Settings tile** | The app's **Add** button puts the ClipHop on/off tile in your panel | Your choice |

> 🔒 **Privacy:** there is no ClipHop server and no analytics. On Wi-Fi, clips go straight from your iPhone to your Android device and are checked against a pairing code that only your devices know. In Anywhere mode, ClipHop can open **only** the *Apps/ClipHop* folder of your Dropbox, and deletes each clip as soon as it arrives. (Dropbox keeps deleted files in its own history for a while.) Your Dropbox sign-in is stored only on the tablet. Wi-Fi mode uses plain HTTP inside your local network, so use it on networks you trust, such as your home Wi-Fi.

## Usage

- **On the iPhone:** copy something, then run **Hop to Android** (at home) or **Hop via Dropbox** (anywhere). With Back Tap that's a double tap on the back of the phone.
- **On Android:** just paste. A notification shows what arrived. Tap **Copy again** if something else replaced it.
- **Recent clips:** the last 25 are listed in the app. Tap one to copy it again. **Clear** empties the list.
- **On or off:** the big button in the app, the **ClipHop** Quick Settings tile, or **Turn off** in the notification.

## Troubleshooting

<details>
<summary><b>The Wi-Fi Shortcut says it can't connect</b></summary>

- Check that both devices are on the **same Wi-Fi**, and that ClipHop shows **Ready for your iPhone**.
- On the iPhone: **Settings → Privacy & Security → Local Network → Shortcuts** must be on.
- The Android device's address may have changed. Compare it with the one in ClipHop and update the URL in the Shortcut. To stop it changing, reserve the device's address in your router's settings (often called *DHCP reservation*).
- Some guest or office networks block devices from talking to each other. Use **Hop via Dropbox** there.
</details>

<details>
<summary><b>"Wrong pairing code"</b></summary>

The code in the Shortcut doesn't match the Android device. Scan the QR code again and copy the code from the setup page into the `X-ClipHop-Token` header. If you tapped **New pairing code**, every Shortcut needs the new one.
</details>

<details>
<summary><b>The iPhone asks "Allow Paste?" every time</b></summary>

Go to **Settings → Apps → Shortcuts → Paste from Other Apps** and choose **Allow**.
</details>

<details>
<summary><b>Nothing arrives through Dropbox</b></summary>

- In ClipHop, check that it says **Dropbox: watching for clips**. If it says *signed out*, tap **Disconnect** and **Connect Dropbox** again, then update the refresh token in the Shortcut.
- Run the Shortcut and look in your Dropbox under **Apps/ClipHop**. If the file is there, the Android device hasn't picked it up yet: check that ClipHop is on and allowed to ignore battery optimisation. If it isn't there, the Shortcut stopped with an error: open it and run it from the Shortcuts app to see which step fails.
</details>

<details>
<summary><b>Signing in to Dropbox ends on a "can't reach localhost" page</b></summary>

Dropbox sends you back to `http://localhost:8765`, which is ClipHop itself. Switch back to ClipHop and tap **Connect Dropbox** again so it's ready, then finish the sign-in in the same browser tab.
</details>

<details>
<summary><b>Can it send pictures?</b></summary>

Not yet. ClipHop handles text, including links. A clip that isn't text is left untouched in Dropbox.
</details>

## Use your own Dropbox app key (optional)

ClipHop comes with its own Dropbox app key, which only identifies the app and stores nothing. If you'd rather not depend on it, create your own in two minutes:

1. Open [dropbox.com/developers/apps/create](https://www.dropbox.com/developers/apps/create), choose **Scoped access** and **App folder**, and give it any name.
2. On **Permissions**, tick `files.metadata.read`, `files.metadata.write`, `files.content.read` and `files.content.write`, then **Submit**.
3. On **Settings**, add the redirect URI `http://localhost:8765/dropbox`.
4. In ClipHop, tap **Use my own Dropbox app key**, paste the **App key**, and connect.

Your folder is then *Apps/<your app name>*, and the clip still goes to `/clip.txt` inside it.

## Build from source

Requires JDK 17+, Gradle 8.9+ and the Android SDK (platform 35).

```bash
gradle :app:assembleRelease
# → app/build/outputs/apk/release/app-release.apk
```

Every push to `main` is also built by GitHub Actions. The APK appears under **Actions → latest run → Artifacts**.

| Variable | Meaning |
|---|---|
| `CLIPHOP_KEYSTORE` | Path to the `.jks` file (default `app/keystore/cliphop.jks`) |
| `CLIPHOP_KEYSTORE_PASSWORD` | Keystore password. Without it, release builds use the standard debug key |
| `CLIPHOP_KEY_ALIAS` / `CLIPHOP_KEY_PASSWORD` | Optional; default `cliphop` / the keystore password |
| `CLIPHOP_KEYSTORE_BASE64` | *(GitHub secret)* the keystore file, base64-encoded |
| `CLIPHOP_DROPBOX_APP_KEY` | Optional; overrides `cliphopDropboxAppKey` in `gradle.properties` |
| `CLIPHOP_UNSIGNED=1` | Builds an unsigned APK, to sign afterwards with `apksigner` |
| `cliphopSetupPage` | *(gradle property)* URL of your own copy of the setup page, if you fork |

The iPhone setup page in [`docs/setup/index.html`](docs/setup/index.html) is served by GitHub Pages: **Settings → Pages → Deploy from a branch → `main` / `/docs`**.

### How the code is organised

| File | What it does |
|---|---|
| [`HopService.java`](app/src/main/java/app/cliphop/HopService.java) | Foreground service that keeps the receiver and the Dropbox watcher running |
| [`LocalServer.java`](app/src/main/java/app/cliphop/LocalServer.java) | Tiny HTTP server on port 8765: `/clip`, `/setup` and the Dropbox sign-in return |
| [`Dropbox.java`](app/src/main/java/app/cliphop/Dropbox.java) | Dropbox sign-in (OAuth with PKCE, no secret), long-poll watcher, download and delete |
| [`Clips.java`](app/src/main/java/app/cliphop/Clips.java) | Decodes what the iPhone sent and puts it on the clipboard, with a notification |
| [`SetupPage.java`](app/src/main/java/app/cliphop/SetupPage.java) | Builds the setup link for the QR code, and serves the same page locally on Wi-Fi |
| [`docs/setup/index.html`](docs/setup/index.html) | The iPhone setup page (static, reads your codes from the link's `#` part) |
| [`MainActivity.java`](app/src/main/java/app/cliphop/MainActivity.java) | Main screen: on/off, modes, QR code, recent clips, setup checklist |
| [`HopTileService.java`](app/src/main/java/app/cliphop/HopTileService.java) | The Quick Settings tile |
| [`io/nayuki/qrcodegen`](app/src/main/java/io/nayuki/qrcodegen) | QR code generator by Project Nayuki (MIT), included as source |

## Compatibility

Works on any Android **phone or tablet** with **Android 10 or newer**. It was designed on a **Galaxy Tab S11 Ultra** with **One UI 8 (Android 16)**, so it also handles Samsung DeX windows and Samsung's battery management. The iPhone side needs the **Shortcuts** app (built in since iOS 13).

**Tested so far:** the app compiles in CI, and the clip decoding and setup page were checked on a computer. **Not yet tested on a real Android device or iPhone,** and the Dropbox sign-in and upload haven't been tried end to end. Reports are welcome in [Issues](../../issues).

## Licence

[MIT](LICENSE). Free to use, change and share.

<p align="center"><img src="docs/images/logo-128.png" width="64" alt="ClipHop logo"></p>
