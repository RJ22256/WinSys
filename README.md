<p align="center">
  <img src="docs/banner.png" alt="WinSys: Windows games on 16:10 Android tablets" width="100%">
</p>

<p align="center">
  <a href="https://github.com/RJ22256/WinSys/releases"><img src="https://img.shields.io/github/v/release/RJ22256/WinSys?label=latest&style=for-the-badge&color=5b3fe0" alt="Latest release"></a>
  <a href="https://github.com/RJ22256/WinSys/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/RJ22256/WinSys/build.yml?style=for-the-badge&label=build" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-9%2B%20%C2%B7%20arm64-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 9+, arm64">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue?style=for-the-badge" alt="GPL-3.0"></a>
</p>

<p align="center">
  <b><a href="https://github.com/RJ22256/WinSys/releases">Download</a></b> ·
  <a href="#the-home-screen">Home screen</a> ·
  <a href="#install">Install</a> ·
  <a href="#shader-precompile">Shader precompile</a> ·
  <a href="#play-from-your-home-screen-with-gameporter">GamePorter</a> ·
  <a href="#troubleshooting">Troubleshooting</a>
</p>

---

**WinSys** runs Windows PC games on Android tablets. It's built on [Winlator Ludashi](https://github.com/StevenMXZ/Winlator-Ludashi) (Wine + Box64/FEXCore + DXVK) and tuned for **16:10 tablets with Mali GPUs**, such as the Samsung Galaxy Tab S10 Ultra (MediaTek Dimensity 9300+, Immortalis-G720).

## Why WinSys

<table>
<tr>
<td width="50%" valign="top">

### 🖥️ 1200p out of the box
New containers start at **1920 × 1200**, which fills a 16:10 screen with no black bars or stretching. 1280 × 800, 2560 × 1600 and the Tab S10 Ultra's native 2960 × 1848 are one tap away.

</td>
<td width="50%" valign="top">

### ⚡ Shader precompile
Every game gets its **own shader cache in each container**. From the second launch on, every recorded shader is compiled on all CPU cores **while the game loads**, so it doesn't stutter mid-game.

</td>
</tr>
<tr>
<td valign="top">

### 🎨 Mali-tuned textures
Mali GPUs can't use the BCn texture format PC games rely on, so WinSys converts them. It now **saves those conversions** by default, so each texture is converted once instead of every session.

</td>
<td valign="top">

### 📱 Its own app
App ID `com.winsys`, so it installs **alongside** Winlator, Cmod and Ludashi without replacing them. Your containers stay separate.

</td>
</tr>
<tr>
<td valign="top">

### 🚀 Home-screen games
Works with [GamePorter](https://github.com/RJ22256/GamePorter): turn any game into **its own app icon** that launches straight into WinSys.

</td>
<td valign="top">

### 🧰 Everything from Ludashi
Steam client, Box64/FEXCore, DXVK and VKD3D, Turnip and system Vulkan drivers, frame generation and the controller editor all come with it.

</td>
</tr>
</table>

## The home screen

WinSys uses an **Atrium-style home** in landscape: one glowing night-blue screen with text tabs across the top.

| Tab | What's there |
|---|---|
| **Library** | Your games as a cover carousel. The selected cover lifts, a blurred backdrop of its art fills the screen, and the **Play** button takes its colour from the cover. **Options** and **Details** sit next to it |
| **All games** | Every game as a cover grid. Tap one to bring it up in the Library |
| **Containers** | *"Which container?"*: pick a container like a profile to see only its games, or **All** |
| **Essentials** | Chip, battery, display and storage at a glance, plus shortcuts to files, controls, Steam, containers and settings |

Launching a game shows the same look: the cover card in the middle of a blurred backdrop, with the shader precompile status underneath. The **Atrium** colour theme is the default, so settings and every other screen match. Other themes are still in Settings.

## Install

1. Download **`WinSys.apk`** from the [latest release](https://github.com/RJ22256/WinSys/releases). It's about 560 MB, because it carries Wine's system files.
2. Open it and allow your browser or file manager to install apps when Android asks.
3. Open **WinSys**, let it finish its first-time setup, then give it **All files access** when asked.
4. Put your games in your **Download** folder (drive **D:**) or anywhere on internal storage (drive **F:**).

> [!TIP]
> To test a game, add it as a shortcut on the WinSys home screen. That's also where you set options for one game only.

### Recommended settings for a Galaxy Tab S10 Ultra

| Setting | Value | Why |
|---|---|---|
| Screen size | **1920 × 1200** (default) | Fills the 16:10 screen and is light enough for a steady 30 fps in older games |
| DXVK version | **1.10.3** (default on Mali) | The version precompile and the frame-rate cap rely on |
| BCn texture cache | **On** (default) | Each texture is converted once instead of every session |
| Frame-rate cap | **30** in DXVK settings or in GamePorter | Steadier frame pacing on a 120 Hz screen |
| Higher resolutions | 2560 × 1600 → 2960 × 1848 | Step up only once 1200p holds its frame rate |

## Shader precompile

```mermaid
flowchart LR
    A([Launch a game]) --> B{Has this game<br/>run in this<br/>container before?}
    B -- "No: first launch" --> C[Record every shader<br/>the game creates]
    B -- "Yes" --> D[Precompile all cached shaders<br/>on every CPU core<br/>while the game loads]
    C --> E([Play])
    D --> E
```

- **Per game, per container:** caches live on each container's C: drive at `C:\winsys-shaders\<game exe>-<hash>\`. Each one holds DXVK's pipeline state cache, the vkd3d-proton cache and Mesa's disk cache.
- **During loading:** the loading screen shows *"Precompiling N cached shaders for …"*, and a per-game `dxvk.conf` lets DXVK use every core.
- **DXVK versions:** shaders only exist once a game has loaded them, which is why the first launch records them. Precompile uses DXVK's state cache, which exists in **DXVK 1.x**. On DXVK 2.x the vkd3d and Mesa caches are still kept.
- **Reset a game's cache:** delete its folder inside `C:\winsys-shaders\`. Deleting the container removes all of them.

## Play from your home screen with GamePorter

```mermaid
flowchart LR
    G[GamePorter] -- builds --> H["Tomb Raider app<br/>(own icon and name)"]
    H -- "tap" --> W[WinSys]
    W --> P([Game starts])
```

1. Install [GamePorter](https://github.com/RJ22256/GamePorter/releases) and pick **WinSys** as the engine (it's the recommended one on Mali tablets).
2. Choose the game's `.exe`, a name and an icon, then tap **Build & install**.
3. The new app sits in your app drawer. Tapping it starts the game in WinSys straight away.

GamePorter's per-game options (resolution, DirectX translation, frame-rate cap, environment variables) are passed to WinSys at launch.

## Troubleshooting

<details>
<summary><b>A GamePorter game app flashes WinSys and closes</b></summary>

WinSys closes straight away when the container number doesn't exist, or when it can't read the launch file in `Download/GamePorter/`. Give WinSys **All files access** and check the container's number. The game app's help screen has buttons for both.
</details>

<details>
<summary><b>The first launch stutters</b></summary>

That's expected: shaders can only be recorded while the game runs. Play for a while, quit, and launch again. The loading screen should then show the precompile message.
</details>

<details>
<summary><b>Black textures or missing models</b></summary>

Keep the graphics driver on **Wrapper → System** with BCn emulation on, and use DXVK **1.10.3**. If a DirectX 9 game still misbehaves, try **WineD3D**.
</details>

<details>
<summary><b>"App not installed" when updating</b></summary>

Builds made without the signing secrets (below) each use a different key. Export your containers, uninstall WinSys, then install the new build.
</details>

## Building

Every push is built by [GitHub Actions](.github/workflows/build.yml), and the APK is attached to a `winsys-build-N` release.

To keep one signing key across builds, so updates install over the old version, add two repository secrets under **Settings → Secrets and variables → Actions**:
- `WINSYS_KEYSTORE_B64`: a base64-encoded PKCS12 keystore with the alias `winsys`
- `WINSYS_KEYSTORE_PASSWORD`: its password

Local builds need JDK 17, the Android SDK with NDK `29.0.14206865`, and Rust with the `aarch64-linux-android` target:

```sh
git clone --recursive https://github.com/RJ22256/WinSys.git
cd WinSys && ./gradlew assembleRelease
```

## Credits and licence

WinSys is free software under the **[GNU GPL v3](LICENSE)**, like the projects it's built on:

- [**Winlator**](https://github.com/brunodev85/winlator) by brunodev85
- [**Winlator Bionic**](https://github.com/Pipetto-crypto/winlator) by Pipetto-crypto
- [**Winlator Ludashi**](https://github.com/StevenMXZ/Winlator-Ludashi) by StevenMXZ
- [**Winlator Cmod**](https://github.com/coffincolors/winlator) by coffincolors

Third-party components and their licences are listed in [`THIRD_PARTY_NOTICES.txt`](THIRD_PARTY_NOTICES.txt).
