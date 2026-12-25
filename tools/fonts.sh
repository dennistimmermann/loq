#!/bin/sh
# Writes the site's fonts (docs/assets/*.woff2, Latin subsets) and their OFL texts beside them. Runs on the build VM
# (ssh host "compute"), which has fontTools and brotli; the VM folder is removed afterwards. Instrument Serif is the
# app's own file, Instrument Sans comes from github.com/google/fonts.
set -e
root=$(cd "$(dirname "$0")/.." && pwd)
dir=build/$(basename "$root")-fonts
from=https://raw.githubusercontent.com/google/fonts/main/ofl
# Basic Latin and Latin-1, en dash, curly quotes, ellipsis, minus.
latin=U+0020-007E,U+00A0-00FF,U+2013,U+2018-201D,U+2026,U+2212
trap 'ssh compute "rm -rf ~/$dir"' EXIT
ssh compute "mkdir -p ~/$dir"
scp -q "$root/app/src/main/res/font/instrumentserif.ttf" "compute:$dir/instrumentserif.ttf"
scp -q "$root/app/src/main/res/raw/ofl.txt" "compute:$dir/instrumentserif-OFL.txt"
ssh compute "set -e; cd ~/$dir
curl -fsSL -o sans.ttf '$from/instrumentsans/InstrumentSans%5Bwdth%2Cwght%5D.ttf' -o instrumentsans-OFL.txt $from/instrumentsans/OFL.txt
# The weights the stylesheet uses: 400 to 600 at normal width.
python3 -m fontTools varLib.instancer -q sans.ttf wdth=100 wght=400:600 -o instrumentsans.ttf
for f in instrumentserif instrumentsans; do
 python3 -m fontTools subset \$f.ttf --unicodes=$latin --flavor=woff2 --output-file=\$f.woff2
done"
mkdir -p "$root/docs/assets"
scp -q "compute:$dir/*.woff2" "compute:$dir/*-OFL.txt" "$root/docs/assets/"
ls -l "$root/docs/assets"
