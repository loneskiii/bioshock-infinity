#!/bin/zsh
# The setup app → build/BioShockInfinite-Setup.apk. Before it: native/build.sh, xlate/build.sh, nx/build.sh, host.sh, py/stage.py
# PKG=<another package> builds one to try beside the installed app (its own data, no signing difference)
source "${0:A:h}/../env.sh"; set -e; PKG=${PKG:-org.nx2a.bioshockinfinite}; A=$APP; B=$A/build; W=$B/apk; DM=$E0/nxnative/dm; PLAT=$ANDROID_HOME/platforms/android-36/android.jar
rm -rf $W; mkdir -p $W/{assets/overlay,assets/licenses,classes,java,lib/arm64-v8a,gen}; L=$W/lib/arm64-v8a; NB=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/darwin-x86_64/bin
# native
$NB/aarch64-linux-android31-clang -O3 -shared -fPIC -fvisibility=hidden -Wall -s -Wl,-z,max-page-size=16384 -Wl,--build-id=none -ffile-prefix-map=$APP=/bs -I$DM/android $A/app/native/ui.c -ljnigraphics -lm -o $L/libsetupui.so
cp $B/jni/{libpyrun,libpython3.14,libcrypto_python,libssl_python,libcapstone}.so $L/; cp $B/xlate/dmsh_xlate $L/libxlate.so; cp $B/nx/nx_extract $L/libnxextract.so
cp $B/host/*.so $L/; for n in 1 2; do cp $B/host$n/libdmhost.so $L/libdmhost$n.so; for f in $B/host$n/*.so; do [[ $f == */libdmhost.so ]] || cmp $f $B/host/${f:t}; done; done   # the helper libraries are the same for all engines
cp $TURNIP $L/; for f in $L/*.so; do $NB/llvm-strip --strip-unneeded $f; done
python - $L ${E0:A} ${E1:A} ${E2:A} $APP <<'P'
import sys, pathlib   # source paths that assertions hold (libvpx, capstone) name this computer's folders: cut to the same length
P = sorted({p.encode() for x in sys.argv[2:] for p in (x, str(pathlib.Path(x).parent))}, key=len, reverse=True)   # (the longer names first)
for f in pathlib.Path(sys.argv[1]).glob('*.so'):
    d = o = f.read_bytes()
    for a in P: d = d.replace(a, b'/bs'.ljust(len(a), b'/'))
    if d != o: f.write_bytes(d)
P
# assets: the engine's gamepad theme and overlay font with their licences, the setup's Python, the backdrop
(cd $E0 && DM_GAMES_DIR=$WORK/profiles/infinite python $A/app/assets.py $W/assets); cp $B/pyhome.zip $W/assets/; python $A/app/icon.py $W/assets $B/icon-look.png
T=$DM/third_party; O=$W/assets/licenses   # every part's licence
cp $E0/nxnative/LICENSE $O/nx2android-nxnative.txt; for x in ryujinx libadrenotools libvpx zstd stb_vorbis bcdec dxvk-dxbc lsfg-vk; do cp $T/$x/LICENSE* $O/$x.txt; done
cp $B/py/dist/prefix/lib/python3.14/LICENSE.txt $O/python.txt; cat $B/src/capstone-5.0.9/LICENSE.TXT $B/src/capstone-5.0.9/src/LICENSE_LLVM.TXT > $O/capstone.txt; cp $B/src/lz4-4.4.5/LICENSE $O/lz4.txt; cp $B/font/OFL-varelaround.txt $O/varela-round.txt; cat $A/app/fonts/COPYRIGHT.txt $A/app/fonts/OFL.txt > $O/setup-fonts.txt; cp $A/app/NOTICE.txt $A/app/licenses/*.txt $O/; cp $E2/nxnative/dm/android/shaders/sgsr1.LICENSE $O/snapdragon-gsr.txt
# java, resources, package
ROM=$(awk -F'\t' '{s+=$1} END {printf "%.0f", s}' $B/pyhome/romfs_files.tsv); ROM1=$(awk -F'\t' '{s+=$1} END {printf "%.0f", s}' $B/pyhome/bs1/romfs_files.tsv); ROM2=$(awk -F'\t' '{s+=$1} END {printf "%.0f", s}' $B/pyhome/bs2/romfs_files.tsv); mkdir -p $W/java/org/nx2a/setup; for f in $A/app/java/org/nx2a/setup/*.java; do sed "s/@ROM_BYTES@/$ROM/; s/@ROM1_BYTES@/$ROM1/; s/@ROM2_BYTES@/$ROM2/" $f > $W/java/org/nx2a/setup/${f:t}; done
javac -encoding UTF-8 -nowarn -source 11 -target 11 -classpath $PLAT -d $W/classes $W/java/org/nx2a/setup/*.java 2>&1 | grep -v '^warning\|^Note\|^[0-9] warn' || true
d8 --release --min-api 31 --lib $PLAT --output $W $W/classes/org/nx2a/setup/*.class
sed "s/package=\"org.nx2a.bioshockinfinite\"/package=\"$PKG\"/" $A/app/AndroidManifest.xml > $W/AndroidManifest.xml; aapt2 compile --dir $A/app/res -o $W/res.zip; aapt2 link -o $W/base.apk -I $PLAT --manifest $W/AndroidManifest.xml $W/res.zip -A $W/assets -0 png -0 zip
(cd $W && zip -q -9 -X base.apk classes.dex lib/arm64-v8a/*.so); O=$B/BioShockInfinite-Setup.apk; [[ $PKG == org.nx2a.bioshockinfinite ]] || O=$B/try.apk; rm -f $O; zipalign -p 4 $W/base.apk $O
K=$KEYSTORE; [[ -f $K ]] || { head -c 24 /dev/urandom | base64 | tr -d '/+=\n' > $K.pass; chmod 600 $K.pass; keytool -genkeypair -keystore $K -storetype PKCS12 -storepass:file $K.pass -alias app -keyalg RSA -keysize 3072 -validity 10950 -dname "CN=NX2A Setup" 2>/dev/null; chmod 600 $K; }
apksigner sign --ks $K --ks-pass file:$K.pass --v1-signing-enabled false $O; rm -f $O.idsig; ls -la $O
