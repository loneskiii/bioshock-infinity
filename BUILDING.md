# Building Bioshock ∞

The scripts are written for zsh on an Apple silicon Mac. On another system, change the NDK's `darwin-x86_64` folder name in them.

## Tools

- Android command line tools with platform 36 and build-tools 36.0.0, and Android NDK r27c
- JDK 21, .NET SDK 10, zsh, rsync
- Python 3.13 in a virtual environment with `numpy`, `pillow` and `fonttools`

[env.sh](env.sh) shows where each is expected. To change a place, write it into a file `local.sh` beside it, which git ignores:

```
ANDROID_NDK_HOME=/path/to/android-ndk-r27c
DOTNET_ROOT=/path/to/dotnet
VENV=/path/to/venv
```

## Your own game files

The packing step (`py/stage.py`) lists the names and sizes of each game's files, and which of them hold shaders, so a build needs your own extracted copy of all three games. Nothing of their contents goes into the app.

1. Run `engine/get.sh`. It fetches [nx2android](https://github.com/shirai91/nx2android) at the commit these ports started from and applies the patches in `engine/`, once per game, into `work/engine/`.
2. Put each game's `ExeFS` and `RomFS` into `work/games/infinite`, `work/games/bioshock1` and `work/games/bioshock2`.
3. Copy `engine/profiles/<game>/game.tsv` and `android.tsv` to `work/profiles/<game>/<title id>/`. The title id is inside `game.tsv`.
4. Each of those folders also needs a `shader_map.tsv`. nx2android's porter makes it from your files during its shader split step (see its documentation). It stays on your computer and must not be published.

## Building

```
./parts.sh                        # Python, capstone, lz4, the font, the Turnip driver (checksums are checked)
native/build.sh                   # Python and its modules for Android
xlate/build.sh                    # the shader translator
nx/build.sh                       # the NSP and XCI reader
./host.sh                         # the three engines
source ./env.sh && python py/stage.py build/pyhome
app/build.sh                      # build/BioShockInfinite-Setup.apk
```

The first `app/build.sh` makes a signing key in `work/`. Keep it: an update must have the same signer. An app signed with your key cannot be installed over the one from the releases page, so build it beside that one with `PKG=org.example.mybuild app/build.sh`.

`test/look.sh` draws the menus on the computer, and `test/make_nsp.py` makes a test NSP with made-up keys and contents.
