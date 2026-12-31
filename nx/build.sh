#!/bin/zsh
# The NSP / XCI reader (nx2android's nx_extract, LibHac) as a native arm64 Android program
source "${0:A:h}/../env.sh"; unset DOTNET_PROCESSOR_COUNT
OUT=$APP/build/nx; export ANDROID_NDK_ROOT=$ANDROID_NDK_HOME PATH=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/darwin-x86_64/bin:$PATH
SRC=$APP/build/nx-src; rm -rf $SRC; mkdir -p $SRC $OUT; rsync -a --exclude obj --exclude bin $E0/nxnative/dm/tools/nx_extract $SRC/
python3 - $SRC/nx_extract/Program.cs <<'P'
import sys
p = sys.argv[1]; s = open(p).read(); k = 'o.Write(buf, 0, (int)got); off += got;'; assert s.count(k) == 1   # a count of the bytes written, for the app's bar
s = s.replace(k, k + ' g_out += got; if (Environment.TickCount64 - g_told > 300) { g_told = Environment.TickCount64; Console.WriteLine($"progress: {g_out}"); }')
k = '    static void Write(IFile f, string op'; assert s.count(k) == 1; s = s.replace(k, '    static long g_out, g_told;\n' + k); open(p, 'w').write(s)
P
dotnet publish $SRC/nx_extract -c Release -r linux-bionic-arm64 -p:PublishAot=true -p:DisableUnsupportedError=true -p:PublishAotUsingRuntimePack=true \
  -p:InvariantGlobalization=true -p:StripSymbols=true -p:CppCompilerAndLinker=aarch64-linux-android31-clang -p:ObjCopyName=llvm-objcopy -p:SysRoot=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/darwin-x86_64/sysroot -o $OUT -nologo -v minimal
