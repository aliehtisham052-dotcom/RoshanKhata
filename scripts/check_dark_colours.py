#!/usr/bin/env python3
"""
Dark-mode colour guard (26 Sep 2026).

A colour repainted in values-night must keep one job. The owner found two
ways this broke on a phone:
  - a colour used as header TEXT (section_*_soft subtitles) was repainted
    dark at night and vanished into the dark green header;
  - ink, a TEXT colour that turns light at night, was also the FILL of the
    dark "Add Party / Add Entry" pills, so the pill turned light and its
    white label vanished.

This reads every layout, drawable and theme, classifies each @color use as
text/icon or fill by the attribute it sits in, and fails if a colour that is
light at night is used as a fill, or one that is dark at night is used as
text. Colour-state lists in res/color are judged by how they are used.
"""
import glob, re, sys

RES = "app/src/main/res"
night = dict(re.findall(r'<color name="([^"]+)">([^<]+)</color>', open(f"{RES}/values-night/colors.xml").read()))

def lum(h):
    h = h.lstrip("#")[-6:]
    r, g, b = (int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))
    f = lambda c: c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b)

TEXT = {"android:textColor", "android:textColorHint", "app:tint", "android:tint", "app:iconTint",
        "app:drawableTint", "android:drawableTint", "app:titleTextColor", "app:subtitleTextColor",
        "app:navigationIconTint", "app:hintTextColor", "android:textColorLink", "app:chipIconTint",
        "app:buttonTint", "android:buttonTint", "app:itemTextColor", "app:itemIconTint"}
FILL = {"android:background", "app:backgroundTint", "android:backgroundTint", "app:cardBackgroundColor",
        "android:popupBackground", "app:chipBackgroundColor", "app:boxBackgroundColor",
        "android:fillColor", "android:drawable", "android:startColor", "android:endColor", "android:centerColor"}
THEME_FILL = {"colorPrimary", "colorPrimaryVariant", "colorSecondary", "colorSecondaryVariant",
              "colorSurface", "android:colorBackground", "android:windowBackground",
              "android:statusBarColor", "android:navigationBarColor", "backgroundTint",
              "windowSplashScreenBackground", "android:windowSplashScreenBackground"}
# Outlines are neither text nor fill. A divider or a card edge may be faint, but the edge of a text
# box or an outlined button is a control edge and must reach 3:1 (see the stroke check at the end).
STROKE = {"strokeColor", "app:strokeColor", "app:boxStrokeColor"}
# Data marks drawn as a shape (the month bars of the twelve-month chart, 22 Dec 2026, RK-124): a mark
# on the page is judged like text, so it must be a colour that stays light at night, not a header fill.
GRAPHIC_MARKS = {"bg_month_bar.xml", "bg_month_bar_selected.xml"}

# The chosen green (2 Jan 2027, BC-3960): a light FILL by day and by night, whose words are accent_ink. accent_edge is its line and a small mark.
ACCENT = {"button_green", "accent_foot", "accent_edge"}
PALE = {"white", "gold_on_dark", "header_on_dark"}

uses = []  # (colour, kind, where)
csl = {}   # res/color list -> colours inside it
for f in glob.glob(f"{RES}/color/*.xml"):
    csl[f.split("/")[-1][:-4]] = re.findall(r'android:color="@color/(\w+)"', open(f).read())

for f in glob.glob(f"{RES}/layout/*.xml") + glob.glob(f"{RES}/drawable*/*.xml"):
    t = open(f, encoding="utf-8").read()
    # A shape's <stroke> is an outline, like strokeColor above: neither text
    # nor fill, so a light ring at night is the intent (the chosen trade card).
    t = re.sub(r"<stroke\b[^>]*/>", "", t)
    for a, kind_src, c in re.findall(r'([\w:]+)="@(color)/(\w+)"', t):
        where = f"{f.split('/')[-1]} {a}"
        # fi_* are the two tones of a Home tile icon (6 Oct): glyph colours
        # drawn on a tinted square, so they are judged as icons, not fills.
        glyph = a == "android:fillColor" and c.startswith("fi_")
        mark = a == "android:color" and f.split("/")[-1] in GRAPHIC_MARKS
        kind = "text" if (a in TEXT or glyph or mark) else "fill" if (a in FILL or (a == "android:color" and "/drawable" in f)) else None
        if not kind:
            continue
        for col in (csl[c] if c in csl else [c]):
            uses.append((col, kind, where + (f" (via {c})" if c in csl else "")))
for m in re.finditer(r'<item name="([^"]+)"[^>]*>@color/(\w+)<', open(f"{RES}/values/themes.xml").read()):
    a, c = m.groups()
    if a in STROKE:
        continue
    uses.append((c, "fill" if a in THEME_FILL else "text", f"themes.xml {a}"))

bad = []
# White or gold words on the chosen green cannot be read (1.4:1): every view and style that wears it says its own dark ink.
ON_ACCENT = {n for n, cols in csl.items() if "button_green" in cols} | {"button_green"}
for f in glob.glob(f"{RES}/layout*/*.xml"):
    for el in re.findall(r"<[A-Za-z][\w.]*\s[^<>]*>", open(f, encoding="utf-8").read()):
        who = (re.search(r"@\+id/(\w+)", el) or [0, "a view"])[1]
        # By night brand_green_text is the chosen green: a figure of money never wears it (BC-3960).
        if re.search(r"(Amount|Total|Result|Owes|Owed|Balance|Figure|NisabValue)$", who) and 'textColor="@color/brand_green_text"' in el:
            bad.append(f"{who} in {f.split('/')[-1]} is a figure in brand_green_text: use figure_text, ink or a money colour")
        fill = re.search(r':backgroundTint="@color/(\w+)"', el)
        if not fill or fill.group(1) not in ON_ACCENT:
            continue
        inks = re.findall(r':(textColor|iconTint|drawableTint|tint)="@color/(\w+)"', el)
        if "Button" in el.split()[0] and not any(a == "textColor" for a, _ in inks):
            bad.append(f"{who} in {f.split('/')[-1]} wears {fill.group(1)} with no textColor: the theme's white is 1.4:1 on it")
        if "app:icon=" in el and not any(a == "iconTint" for a, _ in inks):
            bad.append(f"{who} in {f.split('/')[-1]} wears {fill.group(1)} with an icon and no iconTint: the theme's white is 1.4:1 on it")
        for a, c in inks:
            if c in PALE:
                bad.append(f"{who} in {f.split('/')[-1]} has {a} {c} on {fill.group(1)}: use accent_ink")
for col, kind, where in uses:
    if kind == "text" and col in ("button_green", "accent_foot"):
        bad.append(f"{col} is a fill, 1.4:1 as words on a pale ground, but is TEXT in {where}")
    if col not in night or (kind == "fill" and col in ACCENT):
        continue
    # Translucent overlays (hairlines, scrims) take the colour of what is
    # under them; their luminance alone says nothing.
    if len(night[col].lstrip("#")) == 8 and int(night[col].lstrip("#")[:2], 16) < 0x80:
        continue
    L = lum(night[col])
    if kind == "fill" and L > 0.35:
        bad.append(f"{col} is light at night ({night[col]}) but is a FILL in {where}")
    if kind == "text" and L < 0.2:
        bad.append(f"{col} is dark at night ({night[col]}) but is TEXT in {where}")

# Control edges (RK-107, 22 Dec 2026): a text box or an outlined button must show its edge, 3:1 (WCAG 1.4.11)
# against the page and the card, by day and by night. The old check asked 2:1 and only at night.
day = dict(re.findall(r'<color name="([^"]+)">\s*(#[0-9A-Fa-f]{6,8})', open(f"{RES}/values/colors.xml").read()))
def ratio(a, b):
    x, y = sorted((lum(a) + 0.05, lum(b) + 0.05), reverse=True)
    return x / y
for mode, pal in (("day", day), ("night", {**day, **night})):
    for edge in ("editor_field_stroke", "control_stroke"):
        for ground in ("page_bg", "surface"):
            r = ratio(pal[edge], pal[ground])
            if r < 3.0:
                bad.append(f"{edge} {pal[edge]} is {r:.2f}:1 on {ground} by {mode}, a control edge needs 3:1")

if bad:
    print("Dark-mode colour conflicts:")
    print("\n".join("  " + b for b in sorted(set(bad))))
    sys.exit(1)
print(f"dark colours OK: {len(uses)} colour uses checked against {len(night)} night colours, no text/fill conflicts")
