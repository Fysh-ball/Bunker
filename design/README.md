# Icon source

`icon.py` generates the egg artwork from one definition. Run it from this
directory, then `./rasterize.sh` to write every PNG in `app/src/main/res`. Pass an
output root (`./rasterize.sh /tmp/preview`) to render a copy to look at first.

The two background band colours and the seam position live at the top of
`rasterize.sh`. They used to live nowhere at all: the background shipped only as
PNGs, so changing it meant recovering the colours from a pixel histogram.

Before trusting a rasterize run, rasterize with the previous colours and compare
against git HEAD. The foreground must come back bit identical, and the legacy and
background rasters within about 2% RMSE, which is the one pixel band seam that
the originals have and a flat two rect render does not.

It emits two things:

- `ic_launcher_foreground.svg`, the colour artwork, which relies on SVG clipPath
- `monochrome.xml`, the Android themed icon, which has no clip available

That difference is the thing to remember when editing. A VectorDrawable path
cannot clip, so anything crossing the shell edge has to be clipped in the
generator. `clip_to()` does it exactly, because the egg is convex.

Two traps already paid for:

- Arc flags. `a rx ry rot large-arc sweep dx dy` requires the two flags to be a
  single `0` or `1`. Passing them through a float formatter yields `1.00`, which
  is invalid path grammar, and the parser drops the rest of the path. Circles are
  emitted as cubic Beziers so this cannot recur.
- `aapt2 compile` does NOT validate path data. It accepted the broken arc above.
  Compiling is not evidence the icon draws. Render it and look at it.
