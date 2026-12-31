#!/bin/zsh
# The three games' engines: release builds of the hosts with each game's profile, into build/host (BioShock Infinite), build/host1 (BioShock) and build/host2 (BioShock 2).   host.sh [0 | 1 | 2]
source "${0:A:h}/env.sh"; export DM_GAMES_FIRST=1 DM_TARGET=android PYTHONDONTWRITEBYTECODE=1; F=$DM_HOST_CFLAGS
one() { local e=${2:A}; (export DM_GAMES_DIR=$WORK/profiles/$3 DM_HOST_CFLAGS="$F -ffile-prefix-map=${e%% *}=/bs"; cd $e; python nxnative/dm/android/build.py --game $1 --out $APP/build/$4 --lib --release --adrenotools --jobs ${JOBS:-5}) }   # (the flags are split at spaces: of a path with one, the part before it is enough)
[[ -n $1 && $1 != 0 ]] || one 0100D560102C8000 $E0 infinite host || exit 1
[[ -n $1 && $1 != 1 ]] || one 0100AD10102B2000 $E1 bioshock1 host1 || exit 1
[[ -n $1 && $1 != 2 ]] || one 01002620102C6000 $E2 bioshock2 host2
