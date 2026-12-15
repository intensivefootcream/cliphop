<p align="center">
  <img src="docs/images/banner.png" alt="ClipHop: copy on your iPhone, paste on your Android phone or tablet" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Download APK" src="https://img.shields.io/badge/Download-APK-1FA68C?style=for-the-badge&logo=android&logoColor=white"></a>
  &nbsp;
  <a href="#compatibility"><img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-172B3A?style=for-the-badge"></a>
  &nbsp;
  <a href="#on-the-iphone-1-minute"><img alt="iPhone: Shortcuts app" src="https://img.shields.io/badge/iPhone-Shortcuts%20app-172B3A?style=for-the-badge&logo=apple&logoColor=white"></a>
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
| iPhone side | A separate app to install | **One shared Shortcut in Apple's Shortcuts app: tap Add, scan once** |
| Dropbox access | n/a | **One folder only (App folder permission), not your other files** |
| Clip left behind in the cloud | Varies | **Deleted as soon as your Android device has it** |
| One-tap triggers | Varies | **Back Tap, Action button, Home Screen or Control Center** |
| App size on Android | Usually several MB | **About 100 KB, no third-party libraries** |

## Previews

<table>
  <tr>
    <td width="44%" valign="top"><img src="docs/images/preview-app.png" alt="ClipHop main screen on Android"><br><sub><b>The Android app:</b> status, the two modes, the setup QR code and recent clips (tap one to copy it again)</sub></td>
    <td valign="top">
      <img src="docs/images/preview-shortcut-guide.png" alt="Picture guide for the iPhone Shortcut" width="60%"><br><sub><b>Shortcut guide:</b> one card per action, for building the shared Shortcut once</sub>
      <br><br>
      <img src="docs/images/preview-notification.png" alt="ClipHop notifications on Android"><br><sub><b>Notifications:</b> each clip as it arrives, with <i>Copy again</i></sub>
    </td>
  </tr>
</table>

<sub>The Android previews are drawn from the app's own layout, colours and text. The Shortcut guide is the real page, rendered in a browser. Device screenshots will follow.</sub>

## Install

### On your Android phone or tablet

1. Download **`ClipHop.apk`** from the [latest release](../../releases/latest).
2. Open it. If Android asks, allow your browser or *My Files* to **install unknown apps**.
3. Open **ClipHop**, tap **Start receiving**, and go through the **One-time setup** list.
4. For Anywhere mode, tap **Connect Dropbox**, sign in and tap **Allow**, then switch back to ClipHop.

### On the iPhone (1 minute)

| Step | In ClipHop | On the iPhone |
|:---:|---|---|
| **①** | Open **① Get the Shortcut** | Scan it with the **Camera**, tap **Add Shortcut** |
| **②** | Open **② Pair** | Run **Hop to Android**. It opens the camera: point it at the code. **Done** |

From then on: **copy → tap the Shortcut → paste on Android.** Put it on **Back Tap** (Settings → Accessibility → Touch → Back Tap) or the **Action button** for a one-tap send.

<sub>With Dropbox connected, the Shortcut always sends through Dropbox, so it works on any network. Without Dropbox it sends over your Wi-Fi. The pairing code is saved on the iPhone in *iCloud Drive › Shortcuts › ClipHop.txt*.</sub>

<details>
<summary><b>Build the Shortcut yourself</b></summary>

Follow the [picture guide](https://intensivefootcream.github.io/cliphop/shortcut/) ([source](docs/shortcut/index.html)): 15 actions, one card each, with Copy buttons. It holds no personal codes, so its iCloud link can be shared with anyone.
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
<summary><b>“The file ClipHop.txt doesn't exist” on the first run</b></summary>

Open the Shortcut, tap the **˅** arrow on the first action (**Get File from Folder**) and turn **Error If Not Found** off. Run it again: it asks you to scan the **② Pair** code.

</details>

<details>
<summary><b>It opens the camera every time</b></summary>

The Shortcut can't find its saved pairing code. Shortcuts saves text as **.txt**, so the file name must be **ClipHop.txt** in both the first action (**Get File from Folder**) and **Save File**. In **Files → iCloud Drive → Shortcuts**, delete any old *ClipHop.json* files, then run it and scan **② Pair** once more.

</details>

<details>
<summary><b>Pair again (new Wi-Fi address, new pairing code, Dropbox reconnected)</b></summary>

1. On the iPhone, open **Files → iCloud Drive → Shortcuts** and delete **ClipHop.txt**.
2. Run **Hop to Android** and scan **② Pair** in ClipHop again.
</details>

<details>
<summary><b>It says it can't connect (Same Wi-Fi)</b></summary>

- Both devices must be on the **same Wi-Fi**, and ClipHop must show **Ready for your iPhone**.
- On the iPhone: **Settings → Privacy & Security → Local Network → Shortcuts** must be on.
- The Android device's address may have changed: **pair again** (above). To stop it changing, reserve the device's address in your router (often called *DHCP reservation*). Or connect Dropbox, which works on any network.
- Some guest or office networks block devices from talking to each other. Use Dropbox there.
</details>

<details>
<summary><b>"❌ The pairing code changed"</b></summary>

Someone tapped **New pairing code** in ClipHop. **Pair again** (above).
</details>

<details>
<summary><b>The iPhone asks "Allow Paste?" every time</b></summary>

Go to **Settings → Apps → Shortcuts → Paste from Other Apps** and choose **Allow**.
</details>

<details>
<summary><b>Nothing arrives through Dropbox</b></summary>

- In ClipHop, check that it says **Dropbox: watching for clips**. If it says *signed out*, tap **Disconnect** and **Connect Dropbox** again, then **pair again**.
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
4. In ClipHop, under **How clips arrive**, tap **Advanced: use my own Dropbox app key**, paste the **App key**, and connect.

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
| `cliphopShortcutUrl` | *(gradle property)* iCloud link of the shared Shortcut, shown in step ① |
| `cliphopShortcutGuide` | *(gradle property)* URL of the build guide, shown in step ① while there's no link yet |

The Shortcut guide in [`docs/shortcut/index.html`](docs/shortcut/index.html) is served by GitHub Pages: **Settings → Pages → Deploy from a branch → `main` / `/docs`**.

### How the code is organised

| File | What it does |
|---|---|
| [`HopService.java`](app/src/main/java/app/cliphop/HopService.java) | Foreground service that keeps the receiver and the Dropbox watcher running |
| [`LocalServer.java`](app/src/main/java/app/cliphop/LocalServer.java) | Tiny HTTP server on port 8765: `/clip` and the Dropbox sign-in return |
| [`Dropbox.java`](app/src/main/java/app/cliphop/Dropbox.java) | Dropbox sign-in (OAuth with PKCE, no secret), long-poll watcher, download and delete |
| [`Clips.java`](app/src/main/java/app/cliphop/Clips.java) | Decodes what the iPhone sent and puts it on the clipboard, with a notification |
| [`SetupPage.java`](app/src/main/java/app/cliphop/SetupPage.java) | Makes the pairing code (JSON) shown as QR code ② |
| [`docs/shortcut/index.html`](docs/shortcut/index.html) | Picture guide for building the shared Shortcut |
| [`MainActivity.java`](app/src/main/java/app/cliphop/MainActivity.java) | Main screen: on/off, modes, 2-step iPhone setup, recent clips, setup checklist |
| [`HopTileService.java`](app/src/main/java/app/cliphop/HopTileService.java) | The Quick Settings tile |
| [`io/nayuki/qrcodegen`](app/src/main/java/io/nayuki/qrcodegen) | QR code generator by Project Nayuki (MIT), included as source |

## Compatibility

Works on any Android **phone or tablet** with **Android 10 or newer**. It was designed on a **Galaxy Tab S11 Ultra** with **One UI 8 (Android 16)**, so it also handles Samsung DeX windows and Samsung's battery management. The iPhone side needs the **Shortcuts** app (built in since iOS 13).

**Tested so far:** the app compiles in CI, and the clip decoding, pairing code and Shortcut guide were checked on a computer. **Not yet tested on a real Android device or iPhone,** and the Dropbox sign-in and upload haven't been tried end to end. Reports are welcome in [Issues](../../issues).

## Licence

[MIT](LICENSE). Free to use, change and share.

<p align="center"><img src="docs/images/logo-128.png" width="64" alt="ClipHop logo"></p>
