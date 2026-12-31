#!/bin/zsh
# The three engines: nx2android at the commit these ports started from, and this project's changes, into $WORK/engine/{infinite,bioshock1,bioshock2}
# (one line of work: BioShock's has Infinite's changes too, BioShock 2's has both)
source "${0:A:h}/../env.sh"; set -e; P=$APP/engine; C=edb8b502185bb4a67af652296adb93d1d669654f; U=${UPSTREAM:-https://github.com/shirai91/nx2android.git}
get() { local d=$WORK/engine/$1; shift; [[ ! -e $d ]] || { echo "$d is there already"; return; }
  mkdir -p $d; git -C $d init -q; git -C $d fetch -q --depth 1 $U $C; git -C $d checkout -q FETCH_HEAD; for p in $@; do git -C $d apply --whitespace=nowarn $P/$p; done; echo "$d" }
get infinite 1-infinite.patch
get bioshock1 1-infinite.patch 2-bioshock.patch
get bioshock2 1-infinite.patch 2-bioshock.patch 3-bioshock2.patch
