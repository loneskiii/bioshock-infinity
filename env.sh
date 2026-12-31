# source this in every shell that builds (zsh). A file local.sh beside it, which git ignores, may set any of these first
export APP=${${(%):-%x}:A:h}; [[ -f $APP/local.sh ]] && source $APP/local.sh
export WORK=${WORK:-$APP/work}   # engine/{infinite,bioshock1,bioshock2} (engine/get.sh), profiles/ and games/ with the same names: BUILDING.md
export E0=$WORK/engine/infinite E1=$WORK/engine/bioshock1 E2=$WORK/engine/bioshock2
export TURNIP=${TURNIP:-$WORK/turnip/libvulkan_freedreno.so} KEYSTORE=${KEYSTORE:-$WORK/app.keystore}
export ANDROID_HOME=${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools} JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}
export ANDROID_NDK_HOME=${ANDROID_NDK_HOME:-$WORK/tools/android-ndk-r27c} DOTNET_ROOT=${DOTNET_ROOT:-$WORK/tools/dotnet}
export NX2A_HOME=${NX2A_HOME:-$WORK/home} DOTNET_CLI_TELEMETRY_OPTOUT=1 DOTNET_NOLOGO=1
export PATH=${VENV:-$WORK/venv}/bin:$DOTNET_ROOT:$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/36.0.0:$PATH
export DM_HOST_CFLAGS=${DM_HOST_CFLAGS:-"-O3 -march=armv8.2-a+fp16+dotprod+crypto -mtune=cortex-x3"}
