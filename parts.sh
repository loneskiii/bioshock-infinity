#!/bin/zsh
# The parts of other projects that go into the app, each held to its checksum: Python for Android, capstone and lz4 (sources), Varela Round for the button letters, the Turnip driver.
# Into build/ and, for the driver, $TURNIP
source "${0:A:h}/env.sh"; set -e; B=$APP/build; D=$WORK/downloads; mkdir -p $D $B/{py/dist,src,font}
get() { [[ -f $D/$1 ]] || curl -fL --retry 3 -o $D/$1 $3; echo "$2  $D/$1" | shasum -a 256 -c -; }
get python-android.tar.gz 7d4ee7897a964d7045a4f0938d19491583a5e747165d69ad25dfa038189e8ab4 https://www.python.org/ftp/python/3.14.11/python-3.14.11-aarch64-linux-android.tar.gz
get capstone-5.0.9.tar.gz 0429af292ddc604d3c9344696807e281d5e728db029f00e6a4ea9e3bff1aac9e https://files.pythonhosted.org/packages/39/01/6516910f546fbb996068207b9dd0229b14bc8dae223114d5e0e27d3cad11/capstone-5.0.9.tar.gz
get lz4-4.4.5.tar.gz 5f0b9e53c1e82e88c10d7c180069363980136b9d7a8306c4dca4f760d60c39f0 https://files.pythonhosted.org/packages/57/51/f1b86d93029f418033dddf9b9f79c8d2641e7454080478ee2aab5123173e/lz4-4.4.5.tar.gz
get VarelaRound.ttf e1e47eb66dbc2ddc106661338e712d9176c9e83c669a82fde155324823d03aa2 https://github.com/google/fonts/raw/main/ofl/varelaround/VarelaRound-Regular.ttf
get OFL-varelaround.txt 45446732635812510428bf1bad902a8b133f3c7348ad8593ecca90895595b278 https://github.com/google/fonts/raw/main/ofl/varelaround/OFL.txt
tar xf $D/python-android.tar.gz -C $B/py/dist; tar xf $D/capstone-5.0.9.tar.gz -C $B/src; tar xf $D/lz4-4.4.5.tar.gz -C $B/src; cp $D/{VarelaRound.ttf,OFL-varelaround.txt} $B/font/
python $E0/nxnative/dm/tools/make_ext_font.py $B/font/nintendo_ext.ttf $B/font/VarelaRound.ttf   # the controller buttons in the games' text, drawn here
if [[ ! -f $TURNIP ]]; then
  get TurnipZ-0.5.0.zip fc60f2012aae6dfafcb6f122641f86e24224d347b37ec00962b81729a8cbeed7 https://github.com/AlexSanz0902/turnip-sd865-z/releases/download/v0.5.0/TurnipZ-0.5.0.zip
  mkdir -p ${TURNIP:h}; unzip -o -q -j $D/TurnipZ-0.5.0.zip '*libvulkan_freedreno.so' -d ${TURNIP:h}
fi
