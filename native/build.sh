#!/bin/zsh
# Python's launcher, capstone and lz4 for arm64 Android, into build/jni (lib*.so) and build/pyext (what goes beside the standard library)
source "${0:A:h}/../env.sh"; set -e
A=$APP; B=$A/build; PY=$B/py/dist/prefix; S=$B/src; J=$B/jni; X=$B/pyext
CC="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/darwin-x86_64/bin/aarch64-linux-android29-clang"; ST=${CC:h}/llvm-strip
F=(-O2 -fPIC -w -Wl,-z,max-page-size=16384 -Wl,--gc-sections -ffunction-sections -s)
rm -rf $J $X; mkdir -p $J $X/lz4/block $X/capstone/lib
$CC $F -pie -I$PY/include/python3.14 $A/native/pyrun.c -L$PY/lib -lpython3.14 -Wl,-rpath,'$ORIGIN' -o $J/libpyrun.so
for l in libpython3.14.so libcrypto_python.so libssl_python.so; do cp $PY/lib/$l $J/; $ST $J/$l; done
L=$S/lz4-4.4.5
$CC $F -shared -I$PY/include/python3.14 -I$L/lz4libs $L/lz4/_version.c $L/lz4libs/lz4.c -L$PY/lib -lpython3.14 -DPYLZ4_USE_SYSTEM_ZZ -o $X/lz4/_version.so
$CC $F -shared -I$PY/include/python3.14 -I$L/lz4libs $L/lz4/block/_block.c $L/lz4libs/lz4.c $L/lz4libs/lz4hc.c -L$PY/lib -lpython3.14 -o $X/lz4/block/_block.so
cp $L/lz4/__init__.py $X/lz4/; cp $L/lz4/block/__init__.py $X/lz4/block/; echo "version = __version__ = '4.4.5'" > $X/lz4/version.py
C=$S/capstone-5.0.9; K=(-DCAPSTONE_HAS_ARM64 -DCAPSTONE_USE_SYS_DYN_MEM)
$CC $F -shared $K -I$C/src/include -I$C/src $C/src/*.c $C/src/arch/AArch64/*.c -o $J/libcapstone.so
cp $C/capstone/*.py $X/capstone/
ls -la $J $X/lz4 $X/lz4/block
