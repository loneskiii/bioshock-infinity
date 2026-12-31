#!/bin/zsh
# The shader translator (nx2android's dmsh_xlate, Ryujinx's shader compiler) as a native arm64 Android program: .NET NativeAOT for linux-bionic, linked with the NDK
source "${0:A:h}/../env.sh"; unset DOTNET_PROCESSOR_COUNT
OUT=${1:-$APP/build/xlate}; export ANDROID_NDK_ROOT=$ANDROID_NDK_HOME PATH=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/darwin-x86_64/bin:$PATH
# built from a copy: the engine's own obj/ folders are left alone
SRC=$APP/build/xlate-src; rm -rf $SRC; mkdir -p $SRC/dm/gfx/tools $SRC/dm/third_party $OUT
rsync -a --exclude obj --exclude bin $E0/nxnative/dm/gfx/tools/dmsh_xlate $SRC/dm/gfx/tools/
rsync -a --exclude obj --exclude bin $E0/nxnative/dm/third_party/ryujinx $SRC/dm/third_party/
cp ${0:A:h}/Directory.Build.targets $SRC/
dotnet publish $SRC/dm/gfx/tools/dmsh_xlate -c Release -r linux-bionic-arm64 -p:PublishAot=true -p:DisableUnsupportedError=true -p:PublishAotUsingRuntimePack=true \
  -p:InvariantGlobalization=true -p:StripSymbols=true -p:CppCompilerAndLinker=aarch64-linux-android31-clang -p:ObjCopyName=llvm-objcopy -p:SysRoot=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/darwin-x86_64/sysroot -o $OUT -nologo -v minimal
