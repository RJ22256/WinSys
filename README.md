<p align="center"><img src="app/src/main/res/drawable-nodpi/winsys_launcher_full.png" width="120" alt="WinSys"></p>

# WinSys

WinSys is a build of [Winlator Ludashi](https://github.com/StevenMXZ/Winlator-Ludashi) (Winlator Bionic) made for **16:10 Android tablets with Mali GPUs**, such as the Galaxy Tab S10 Ultra (MediaTek Dimensity 9300+, Immortalis-G720). It runs Windows games with Wine, Box64/FEXCore and DXVK, and it launches games from [GamePorter](https://github.com/RJ22256/GamePorter) apps.

## What's different from Winlator Ludashi

| | WinSys |
|---|---|
| **App ID** | `com.winsys`, so it installs alongside Winlator, Cmod and Ludashi |
| **Default resolution** | **1920 × 1200 (1200p)**, which fills a 16:10 screen with no black bars. 1280 × 800, 2340 × 1080, 2560 × 1600 and 2960 × 1848 are also in the list |
| **Texture cache** | BCn texture emulation caches what it decodes by default, so Mali GPUs don't redo that work every session |
| **Shader precompile** | Every game gets its own shader cache inside each container. From a game's second launch on, every shader it recorded is compiled while the game loads, on all CPU cores, instead of stuttering mid-game. The loading screen shows how many shaders are being precompiled |
| **GamePorter** | Game apps made by GamePorter launch straight into WinSys: pick the WinSys engine there |

### How shader precompile works

- **Where the caches live:** on each container's C: drive, in `C:\winsys-shaders\<game exe>-<hash>\`. It holds DXVK's pipeline state cache, the vkd3d-proton cache and Mesa's disk cache.
- **First launch:** shaders don't exist until the game creates them, so the first launch records them.
- **Every later launch:** DXVK compiles every recorded pipeline the moment the game loads its shaders, using every CPU core (`dxvk.numCompilerThreads`).
- **Which DXVK versions:** precompiling uses DXVK's state cache, which only exists in **DXVK 1.x**. 1.10.3 is the default on Mali GPUs. DXVK 2.x keeps the vkd3d and Mesa caches only.
- **Clearing a cache:** delete the game's folder. Deleting the container clears all of them.

## Install

Download `WinSys.apk` from the newest release on the [Releases page](https://github.com/RJ22256/WinSys/releases). GitHub Actions builds every push.

To make updates install over the old version, add two repository secrets:
- `WINSYS_KEYSTORE_B64`: a base64-encoded PKCS12 keystore with the alias `winsys`
- `WINSYS_KEYSTORE_PASSWORD`: its password

Without them, each build uses a temporary key and you have to uninstall WinSys before installing a newer build.

## Credits and licence

WinSys is free software under the **GNU GPL v3** (see `LICENSE`), like the projects it's built from:

- **Winlator** by brunodev85
- **Winlator Bionic** by Pipetto-crypto
- **Winlator Ludashi** by StevenMXZ
- **Winlator Cmod** by coffincolors

Third-party components are listed in `THIRD_PARTY_NOTICES.txt`.
