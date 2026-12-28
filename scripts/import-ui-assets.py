#!/usr/bin/env python3
"""Extract only licensed fonts/icons from the user-provided offline prototype.

No sample photos, video, routes, people or activity data are imported.
Requires Node.js to evaluate the self-contained Lucide icon definitions.
"""
from pathlib import Path
import base64
import html
import json
import re
import subprocess
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parent.parent
source = (ROOT / "Kinetra_UI.html").read_text()
res = ROOT / "android/app/src/main/res"
fonts = re.findall(r"@font-face\{font-family:Be;font-weight:(\d+);src:url\(data:font/ttf;base64,([^\)]+)", source)
assert {w for w, _ in fonts} == {"400", "500", "600", "700", "800"}
(res / "font").mkdir(parents=True, exist_ok=True)
for weight, data in fonts:
    (res / "font" / f"be_vietnam_pro_{weight}.ttf").write_bytes(base64.b64decode(data))

license_match = re.search(r'id="licenses"><pre[^>]*>(.*?)</pre>', source, re.S)
assert license_match
notice = html.unescape(license_match.group(1)).strip() + "\n"
assert "ISC License" in notice and "SIL OPEN FONT LICENSE Version 1.1" in notice
(res / "raw").mkdir(parents=True, exist_ok=True)
(res / "raw/ui_licenses.txt").write_text(notice)
(ROOT / "licenses").mkdir(exist_ok=True)
(ROOT / "licenses/PROTOTYPE_UI_LICENSES.txt").write_text(notice)

names = ["House", "CalendarDays", "Activity", "ChartNoAxesColumn", "UserRound", "Sun", "Moon",
    "Bell", "ChevronLeft", "ChevronRight", "ChevronDown", "ArrowLeft", "Map", "Volume2", "Camera",
    "LockKeyhole", "Square", "Pause", "Play", "History", "TrendingUp", "Footprints", "Bike",
    "Layers", "Share2", "Images", "Grid2x2", "Check", "Trophy", "ShieldCheck", "Info", "Crown", "PersonStanding",
    "Clock", "Target", "Download", "FileText", "Smartphone", "X", "Settings2", "Plus", "Navigation"]
lucide = next(s for s in re.findall(r"<script[^>]*>(.*?)</script>", source, re.S) if "@license lucide" in s)
runner = """const vm = require('vm');
const input = JSON.parse(require('fs').readFileSync(0, 'utf8'));
const icons = {}; vm.runInNewContext(input.source, {exports: icons, module: {}});
process.stdout.write(JSON.stringify(Object.fromEntries(input.names.map(n => {
  if (!icons[n]) throw new Error('Missing icon '+n); return [n, icons[n]];
}))));"""
icons = json.loads(subprocess.run(["node", "-e", runner], input=json.dumps({"source": lucide, "names": names}),
    text=True, capture_output=True, check=True).stdout)

def path_data(tag, a):
    if tag == "path": return a["d"]
    if tag == "line": return f'M{a["x1"]},{a["y1"]}L{a["x2"]},{a["y2"]}'
    if tag in ("polyline", "polygon"):
        numbers = re.findall(r"[-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?", a["points"])
        assert len(numbers) % 2 == 0
        pairs = [f"{x},{y}" for x,y in zip(numbers[::2],numbers[1::2])]
        return "M" + "L".join(pairs) + ("Z" if tag == "polygon" else "")
    if tag == "circle":
        x, y, r = map(float, (a["cx"], a["cy"], a["r"]))
        return f'M{x-r:g},{y:g}a{r:g},{r:g} 0,1 0,{2*r:g},0a{r:g},{r:g} 0,1 0,{-2*r:g},0'
    if tag == "rect":
        x, y = float(a.get("x", 0)), float(a.get("y", 0))
        w, h = float(a["width"]), float(a["height"])
        r = float(a.get("rx", 0))
        return (f'M{x+r:g},{y:g}h{w-2*r:g}a{r:g},{r:g} 0,0 1,{r:g},{r:g}'
            f'v{h-2*r:g}a{r:g},{r:g} 0,0 1,{-r:g},{r:g}h{-w+2*r:g}'
            f'a{r:g},{r:g} 0,0 1,{-r:g},{-r:g}v{-h+2*r:g}a{r:g},{r:g} 0,0 1,{r:g},{-r:g}Z')
    raise ValueError(f"Unsupported SVG element: {tag}")

for name, icon in icons.items():
    filename = re.sub(r"(?<!^)(?=[A-Z])", "_", name).lower()
    xml = ['<!-- Lucide v0.468.0, ISC. Notice: res/raw/ui_licenses.txt -->',
        '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">']
    for tag, attrs in icon[2]:
        d = escape(path_data(tag, attrs), {'"': '&quot;'})
        fill = "#FFFFFFFF" if name == "Play" else "#00000000"
        xml.append(f'<path android:pathData="{d}" android:fillColor="{fill}" android:strokeColor="#FFFFFFFF" android:strokeWidth="1.9" android:strokeLineCap="round" android:strokeLineJoin="round"/>')
    xml.append('</vector>')
    (res / "drawable" / f"ic_{filename}.xml").write_text("\n".join(xml) + "\n")
print(f"Imported {len(fonts)} original fonts, {len(icons)} icons, and complete notices. No sample media.")
