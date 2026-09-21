#!/bin/bash
# Regenerate every launcher raster from ic_launcher_foreground.svg plus the two background
# band colours. Run it from anywhere; pass an output root to render somewhere else for
# review instead of overwriting the tree.
#
#   ./rasterize.sh                      # write into app/src/main/res
#   ./rasterize.sh /tmp/preview         # render a copy to look at first
#
# The background was the one part of the icon that lived nowhere but inside the PNGs. Its
# colours had to be recovered with a pixel histogram before they could be changed, which is
# why they are named constants here now.
#
# TOP is a light slate blue rather than the near black it was: the shell went gunmetal in
# "armour the egg" and dark grey on near black lost the separation the old cream egg had.
# Eggshell was tried first and read as washed out beside the teal; this is that value pulled
# toward grey-blue, which keeps the armour reading as metal instead of as a second colour.
# Picked off rendered swatches 2026-09-20.
#
# The legacy icons reuse the ALPHA of the icons already in the tree as their mask. The corner
# radius was never written down anywhere, and guessing it would change the silhouette as a
# side effect of a colour change. Copying the existing alpha cannot.
#
# Control, run before trusting any output of this script: rasterize with the pre-eggshell
# pair ('#1F2603' '#008079') and compare against git HEAD. The foreground must come back
# bit identical and the rest within about 2% RMSE, which is the one pixel band seam.
set -euo pipefail
TOP="${TOP:-#BFD3DE}"      # slate mist, the upper band
BOT="${BOT:-#008079}"      # Shelter's teal, the lower band, kept from upstream
SPLIT_NUM=255              # the seam sits SPLIT_NUM/432 of the way down, measured
SPLIT_DEN=432
REPO=$(cd "$(dirname "$0")/.." && pwd)
OUT="${1:-$REPO/app/src/main/res}"
SVG=$REPO/design/ic_launcher_foreground.svg
# density -> adaptive size : legacy size.
set -- "mdpi 108 48" "hdpi 162 72" "xhdpi 216 96" "xxhdpi 324 144" "xxxhdpi 432 192"
for row in "$@"; do
  set -- $row; d=$1; adaptive=$2; legacy=$3
  mkdir -p "$OUT/mipmap-$d"
  split=$(python3 -c "print(round($adaptive*$SPLIT_NUM/$SPLIT_DEN))")
  magick -size ${adaptive}x${split} xc:"$TOP" \
         -size ${adaptive}x$((adaptive-split)) xc:"$BOT" -append \
         "$OUT/mipmap-$d/ic_launcher_egg_background.png"
  lsplit=$(python3 -c "print(round($legacy*$SPLIT_NUM/$SPLIT_DEN))")
  magick -size ${legacy}x${lsplit} xc:"$TOP" \
         -size ${legacy}x$((legacy-lsplit)) xc:"$BOT" -append "$OUT/.bg_$d.png"
  rsvg-convert -w $legacy -h $legacy "$SVG" -o "$OUT/.fg_$d.png"
  magick "$OUT/.bg_$d.png" "$OUT/.fg_$d.png" -composite "$OUT/.flat_$d.png"
  for v in ic_launcher_egg ic_launcher_egg_round; do
    magick "$REPO/app/src/main/res/mipmap-$d/$v.png" -alpha extract "$OUT/.mask_${d}_$v.png"
    magick "$OUT/.flat_$d.png" "$OUT/.mask_${d}_$v.png" \
           -alpha off -compose copy_opacity -composite "$OUT/mipmap-$d/$v.png"
  done
  rsvg-convert -w $adaptive -h $adaptive "$SVG" -o "$OUT/mipmap-$d/ic_launcher_egg_foreground.png"
done
rm -f "$OUT"/.bg_*.png "$OUT"/.fg_*.png "$OUT"/.flat_*.png "$OUT"/.mask_*.png
