# Bioshock ∞

Bioshock ∞ is a project to recompile all three BioShock games from the Nintendo Switch so that they play natively on Android: **BioShock Remastered**, **BioShock 2 Remastered** and **BioShock Infinite: The Complete Edition**. It is not an emulator with a game list. The game's own code is prepared once for Android's arm64 processors, its shaders are translated to Vulkan, and each game then runs as a native program with its own menu for speed, picture and controls.

Everything comes in one small app of about 21 MB that **holds no game files**. You choose files from your own copy of a game, the app builds the playable version on your phone in roughly 10 to 15 minutes, and from then on you start it from the same app. You can install one game, two, or all three.

**[Download the app (APK)](https://github.com/loneskiii/bioshock-infinity/releases/latest)**

## Screenshots

| | |
|---|---|
| ![BioShock 2 being installed, with a progress bar](docs/screenshots/installing-bioshock-2.jpg) | ![The Extras page in the BioShock Infinite section](docs/screenshots/bioshock-infinite-extras.jpg) |
| ![Choosing the game files in the BioShock section](docs/screenshots/bioshock-game-files.jpg) | ![The graphics menu inside BioShock Infinite](docs/screenshots/in-game-graphics-menu.jpg) |

## Features

### In all three games

- **Frame rate caps and uncapped:** 30, 40, 60 or Max (no cap).
- **Dynamic resolution:** lowers the 3D picture while a scene is heavy, steered by the load on the graphics chip. It can be turned off.
- **Resolution setting:** 100, 90, 80 or 70 percent.
- **Frame generation:** 2x, 3x or 4x, with two generators to choose from:
  - a built-in one that needs nothing else
  - Lossless Scaling, from your own `Lossless.dll` (tested with version 3.3.0.0), in Fast, Balanced or Quality mode
  - an option that keeps subtitles and the health bar still in the added frames
- **Aspect ratios:** Auto, 16:9, 16:10, 18:9, 19:9, 19.5:9, 20:9 and 21:9. Auto fits your screen.
- **Field of view slider.**
- **Control schemes:** Nintendo, Xbox and PlayStation. This sets which button confirms and which goes back.
- **Touch controls:** an on-screen gamepad with adjustable opacity and a layout editor. Physical controllers and rumble work too.
- **Super resolution** with a sharpness setting, for a clearer picture on a larger screen.
- **Docked and handheld mode,** as on the console.
- **Performance counter:** frame rate, chip, battery, graphics driver and a frame graph. Each part can be shown or hidden, and you choose the corner, colour, outline and size.
- **In-game menu** drawn in the style of each game.
- **Save slots:** copy your saves out and back in from the menu.
- **Graphics driver choice:** the included Turnip driver for Snapdragon phones, or the phone's own.

### Differences between the games

| | BioShock | BioShock 2 | BioShock Infinite |
|---|---|---|---|
| Auto frame generation: runs up to 120 and adds frames only where the game falls short | | ✓ | |
| Uncapped frame generation: the game's own rate is not lowered to fit the multiple | ✓ | ✓ | |
| Dynamic resolution at the Max frame rate | | ✓ | ✓ |
| Simpler distant models, for speed | ✓ | ✓ | |
| Button pictures change with the control scheme | | | ✓ |
| Field of view range | 65 to 130 | 65 to 130 | 65 to 110 |

Graphics switches:

- **BioShock:** shadows, shadow quality, water ripples, reflections, anti-aliasing, bloom, post effects, distortion, detailed shaders.
- **BioShock 2:** shadows, shadow quality, water ripples, anti-aliasing, bloom, post effects, distortion, detailed shaders.
- **BioShock Infinite:** sun shadows, shadow quality, ambient shadows, anti-aliasing, bloom, light shafts, lens flares, distortion, decals. This port also removes a wait in the game's visibility checks, which raised one heavy scene from about 45 to 64 fps.

### The app

- A section for each game, with its own look, choices and saves.
- Takes extracted game files, or NSP and XCI files together with the keys from your own console.
- Installs to internal storage or an SD card.
- Copies the game files, or plays extracted ones from where they are, which needs no second copy.
- Progress bars for every step, and an interrupted setup goes on where it stopped.
- Works with a controller or by touch.

## What you need

- An Android phone or handheld with **Android 12 or newer** and a 64-bit ARM processor. A Snapdragon chip is strongly recommended.
- Your own copy of the game with its newest update. BioShock Infinite must be version 1.0.3. The app checks this and tells you if the files do not fit.
- Free space for the game files, plus about 2.5 GB of internal storage while the setup runs:

| Game | Size of the game files |
|---|---|
| BioShock Remastered | 13.8 GB |
| BioShock 2 Remastered | 11.5 GB |
| BioShock Infinite | 22.5 GB |

There are no game files, keys or `Lossless.dll` here, and requests for them will not be answered. Please dump games that you own.

## How to install

1. Download the APK from the [latest release](https://github.com/loneskiii/bioshock-infinity/releases/latest) and open it on your phone. Android asks you once to allow apps from that source.
2. Put your game files on the phone: either the extracted `ExeFS` and `RomFS` folders in one folder, or the game and its update as NSP or XCI files, with your `prod.keys`.
3. Open Bioshock ∞, choose a game at the top, and pick your files under **Game files**.
4. Choose internal storage or the SD card under **Storage**. The **Extras** page is optional.
5. Press **Install**, and **Play** when it is done.

In a game, the button at the top of the screen opens the menu.

## Tested, and not tested yet

This is an early version (0.4), so expect some rough edges.

**Tested** on a Retroid Pocket 6 (Snapdragon 8 Gen 2, Android 13), installing from extracted files to an SD card. All three games start and play.

**Not tested yet:**

- Any other phone or handheld, including ones without a Snapdragon chip.
- A complete install from real NSP or XCI files. The reader has only been tried with made-up test files.
- Installing to internal storage, and playing extracted files from where they are.
- Android versions other than 13, and long play sessions.
- The wide aspect ratios in BioShock and BioShock 2.
- Any of the games from start to finish.

If something goes wrong, please open an [issue](https://github.com/loneskiii/bioshock-infinity/issues) with your device's name, the game and what happened. Do not attach game files or keys.

## Source code

All of the app's own source is here, with the changes to the engine it is built on. [BUILDING.md](BUILDING.md) explains how to build it.

| Folder | What it is |
|---|---|
| `app/` | The Android app: pages, setup service, artwork, licences |
| `engine/` | The changes to nx2android for the three games, and each game's settings |
| `py/` | The steps that prepare a game on the phone |
| `native/`, `nx/`, `xlate/` | Python, the NSP and XCI reader, and the shader translator as Android programs |

## Credits

- [nx2android](https://github.com/shirai91/nx2android), the engine these ports are built on, and [nxnative](https://github.com/seedds/nxnative) by seedds, which it comes from
- [Ryujinx](https://ryujinx.app)'s shader translator, and [LibHac](https://github.com/Thealexbarney/LibHac)
- [TurnipZ](https://github.com/AlexSanz0902/turnip-sd865-z) by Charlie Sánz, a build of [Mesa](https://www.mesa3d.org)'s Turnip driver, with [libadrenotools](https://github.com/bylaws/libadrenotools)
- [lsfg-vk](https://github.com/PancakeTAS/lsfg-vk) and [DXVK](https://github.com/doitsujin/dxvk), for Lossless Scaling support
- Made by loneskiii with Claude

[app/NOTICE.txt](app/NOTICE.txt) lists the other parts. Every licence is also inside the app.

## Licence and legal

The source code is under the [MIT licence](LICENSE). Parts by others keep their own licences. The artwork (`app/art/`, the icon and the screenshots) is not covered by the MIT licence.

This is an unofficial fan project. It is not made, endorsed or supported by 2K, Take-Two Interactive, Irrational Games, Nintendo or the makers of Lossless Scaling. BioShock and all other names and trademarks belong to their owners.
