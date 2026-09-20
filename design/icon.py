import math

W = 432.0
CX, CY = 216.0, 214.0
TOP, BOT = 126.0, 306.0
HW = 76.0                      # half width at the widest point

# ---- egg outline, sampled so the shadow can be derived from the real shape ----
def egg_points(n=180):
    """Egg: an ellipse whose upper half is narrower than its lower half."""
    pts = []
    for i in range(n):
        t = 2 * math.pi * i / n
        x = math.sin(t)
        y = -math.cos(t)                    # -1 at top, +1 at bottom
        taper = 0.83 + 0.17 * (y + 1) / 2   # narrow at the top, full width low down
        px = CX + HW * x * taper
        py = CY + ((BOT - CY) if y > 0 else (CY - TOP)) * y
        pts.append((px, py))
    return pts

def path_from(pts):
    d = "M %.2f %.2f " % pts[0]
    d += " ".join("L %.2f %.2f" % p for p in pts[1:])
    return d + " Z"

# ---- long shadow: convex hull of the egg and the egg pushed down-right ----
def hull(points):
    pts = sorted(set(points))
    def half(seq):
        out = []
        for p in seq:
            while len(out) >= 2:
                (ax, ay), (bx, by) = out[-2], out[-1]
                if (bx-ax)*(p[1]-ay) - (by-ay)*(p[0]-ax) <= 0:
                    out.pop()
                else:
                    break
            out.append(p)
        return out
    return half(pts)[:-1] + half(reversed(pts))[:-1]

egg = egg_points()
OFF = 620.0
shadow = hull([(round(x,2), round(y,2)) for x, y in egg] +
              [(round(x+OFF,2), round(y+OFF,2)) for x, y in egg])

# ---- the zigzag band: same jagged read as the original crack ----
def zigzag(y_hi, y_lo, x0, x1, teeth, phase=0):
    """A band whose top and bottom edges are both saw-toothed."""
    top, bot = [], []
    step = (x1 - x0) / teeth
    for i in range(teeth + 1):
        x = x0 + i * step
        up = (i + phase) % 2 == 0
        top.append((x, y_hi - 7.5 if up else y_hi + 7.5))
        bot.append((x, y_lo - 7.5 if up else y_lo + 7.5))
    return path_from(top + list(reversed(bot)))

band = zigzag(199.0, 223.0, 124.0, 308.0, 9)

# ---- armour plating ----
SEAM_X = [CX - 41, CX + 41]
RIVET_Y = [152.0, 176.0, 248.0, 272.0]

# Three plates, each its own tone, so the shell reads as bolted sections rather
# than as one blob with lines drawn on it.
plates = (
    '<rect x="100" y="100" width="%.1f" height="240" fill="#5C6673"/>' % (SEAM_X[0] - 100) +
    '<rect x="%.1f" y="100" width="%.1f" height="240" fill="#727E8B"/>' % (SEAM_X[0], SEAM_X[1] - SEAM_X[0]) +
    '<rect x="%.1f" y="100" width="%.1f" height="240" fill="#57616E"/>' % (SEAM_X[1], 332 - SEAM_X[1])
)
seams = "".join(
    '<path d="M %.1f 100 L %.1f 340" stroke="#3A434E" stroke-width="3" fill="none"/>' % (x, x)
    for x in SEAM_X
)
belt = ''
rivets = "".join(
    '<circle cx="%.1f" cy="%.1f" r="4.2" fill="#9BA6B2"/>'
    '<circle cx="%.1f" cy="%.1f" r="1.7" fill="#6E7884"/>' % (x, y, x, y - 0.5)
    for x in SEAM_X for y in RIVET_Y
)

svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 432 432">
  <defs>
    <clipPath id="egg"><path d="{path_from(egg)}"/></clipPath>
    <clipPath id="lower"><rect x="0" y="252" width="432" height="180"/></clipPath>
    <clipPath id="canvas"><rect x="0" y="0" width="432" height="432"/></clipPath>
  </defs>

  <!-- 45 degree long shadow, derived from the egg outline rather than drawn by hand -->
  <g clip-path="url(#canvas)">
    <path d="{path_from(shadow)}" fill="#000000" fill-opacity="0.07"/>
  </g>

  <!-- gunmetal shell -->
  <path d="{path_from(egg)}" fill="#6A7683"/>
  <g clip-path="url(#egg)">
    <!-- armour plating: three bolted plates -->
    {plates}{seams}{rivets}
    <!-- a darker rim along the BOTTOM only, as in the original. Stroking the whole
         outline rings the top as well and reads as an unintended outline. -->
    <g clip-path="url(#lower)">
      <path d="{path_from(egg)}" fill="none" stroke="#404A55" stroke-width="8" stroke-opacity="0.6"/>
    </g>
    <!-- the crack, unchanged in character -->
    <path d="{band}" fill="#E9B23C"/>
    <ellipse cx="196" cy="212" rx="5.4" ry="7.4" fill="#1A1A1A"/>
    <ellipse cx="238" cy="212" rx="5.4" ry="7.4" fill="#1A1A1A"/>
  </g>
</svg>
'''
open("fg.svg", "w").write(svg)
print("wrote fg.svg, shadow hull points:", len(shadow))

# ---------------------------------------------------------------------------
# Themed (monochrome) icon. Android tints this with ONE colour, so it must be a
# true single-colour silhouette: the previous file used four fill colours, which
# a themed launcher flattens into an unreadable blob.
#
# Everything is one evenOdd path. Layer parity does the work: the egg is one
# layer (filled), the crack band is two (a hole), and an eye inside the band is
# three (filled again), so the eyes reappear inside the gap with no extra path.
def circle_path(cx, cy, r):
    """Four cubic Beziers, never an elliptical arc.

    An arc's large-arc-flag and sweep-flag must each be a single '0' or '1'.
    Emitting them through a float formatter produces "1.00", which is invalid
    path grammar: the parser rejects the rest of the path, so every circle after
    the first silently disappeared and the themed icon lost its eyes and rivets.
    A cubic has no flag fields, so it cannot be broken this way."""
    k = r * 0.5523
    return ("M %.2f %.2f C %.2f %.2f %.2f %.2f %.2f %.2f "
            "C %.2f %.2f %.2f %.2f %.2f %.2f "
            "C %.2f %.2f %.2f %.2f %.2f %.2f "
            "C %.2f %.2f %.2f %.2f %.2f %.2f Z") % (
        cx, cy - r,
        cx + k, cy - r, cx + r, cy - k, cx + r, cy,
        cx + r, cy + k, cx + k, cy + r, cx, cy + r,
        cx - k, cy + r, cx - r, cy + k, cx - r, cy,
        cx - r, cy - k, cx - k, cy - r, cx, cy - r)

def rect_path(x0, y0, x1, y1):
    return "M %.2f %.2f L %.2f %.2f L %.2f %.2f L %.2f %.2f Z" % (x0, y0, x1, y0, x1, y1, x0, y1)


def _signed_area(poly):
    return sum((poly[i][0]*poly[(i+1) % len(poly)][1] - poly[(i+1) % len(poly)][0]*poly[i][1])
               for i in range(len(poly))) / 2.0

def clip_to(subject, clip):
    """Sutherland-Hodgman: clip a polygon against a CONVEX one.

    The colour artwork gets this free from an SVG clipPath. A VectorDrawable path
    has no clip, so anything crossing the shell edge (the crack band, the plate
    seams) hangs outside the egg unless it is clipped here. The egg is convex, so
    this is exact rather than an approximation."""
    if _signed_area(clip) < 0:
        clip = clip[::-1]
    out = list(subject)
    for i in range(len(clip)):
        a, b = clip[i], clip[(i + 1) % len(clip)]
        inp, out = out, []
        if not inp:
            break
        def inside(p):
            return (b[0]-a[0])*(p[1]-a[1]) - (b[1]-a[1])*(p[0]-a[0]) >= 0
        def inter(p, q):
            x1,y1 = p; x2,y2 = q; x3,y3 = a; x4,y4 = b
            den = (x1-x2)*(y3-y4) - (y1-y2)*(x3-x4)
            if den == 0: return q
            t = ((x1-x3)*(y3-y4) - (y1-y3)*(x3-x4)) / den
            return (x1 + t*(x2-x1), y1 + t*(y2-y1))
        prev = inp[-1]
        for cur in inp:
            if inside(cur):
                if not inside(prev): out.append(inter(prev, cur))
                out.append(cur)
            elif inside(prev):
                out.append(inter(prev, cur))
            prev = cur
    return out

def poly_points(d):
    import re as _re
    pts, toks = [], _re.split(r'([A-Za-z])', d)
    for i in range(1, len(toks), 2):
        if toks[i] in 'ML':
            v = [float(x) for x in _re.findall(r'-?\d+\.?\d*', toks[i+1])]
            pts += list(zip(v[0::2], v[1::2]))
    return pts

MINX, MINY = 140.0, 126.0
VW, VH = 152.0, 180.0

def shift(d):
    """Move a path into the egg's own viewport, so the themed icon fills its box."""
    out, nums = [], []
    import re as _re
    def repl(m):
        nums.append(m.group(0))
        return m.group(0)
    toks = _re.split(r'([A-Za-z])', d)
    res = ''
    for i in range(1, len(toks), 2):
        cmd, args = toks[i], toks[i + 1]
        vals = [float(v) for v in _re.findall(r'-?\d+\.?\d*', args)]
        if cmd in 'MLC':
            vals = [v - (MINX if j % 2 == 0 else MINY) for j, v in enumerate(vals)]
        res += cmd + ' ' + ' '.join('%.2f' % v for v in vals) + ' '
    return res.strip()

# The colour artwork clips the seams with a clipPath. A flat vector has no clip,
# so the seams must be cut to the shell here or they hang off the top and bottom.
parts = [shift(path_from(egg)), shift(path_from(clip_to(poly_points(band), egg)))]
for x in SEAM_X:
    seam = [(x - 1.3, 100.0), (x + 1.3, 100.0), (x + 1.3, 340.0), (x - 1.3, 340.0)]
    parts.append(shift(path_from(clip_to(seam, egg))))
for x in SEAM_X:
    for y in RIVET_Y:
        parts.append(shift(circle_path(x, y, 4.2)))
# eyes: a third layer inside the band hole, so evenOdd fills them again
parts.append(shift(circle_path(196, 211, 7.6)))
parts.append(shift(circle_path(238, 211, 7.6)))

mono = '''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{vw}dp"
    android:height="{vh}dp"
    android:viewportWidth="{vw}"
    android:viewportHeight="{vh}">
    <path
        android:fillColor="#ffffff"
        android:fillType="evenOdd"
        android:pathData="{d}"/>
</vector>
'''.format(vw=VW, vh=VH, d=" ".join(parts))
open("monochrome.xml", "w").write(mono)
print("wrote monochrome.xml")
