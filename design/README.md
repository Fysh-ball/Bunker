# Icon source

`icon.py` generates every launcher asset from one definition. Run it from this
directory, then regenerate the PNGs with rsvg-convert at 108/162/216/324/432 for
the adaptive foreground and 48/72/96/144/192 for the legacy icons.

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
