"""Packs the render test's screenshots into one small contact sheet and prints it as base64 between markers,
so the result can be read from the job log."""
import base64, glob, io, os, sys
from PIL import Image

files = sorted(f for f in glob.glob(os.path.join(sys.argv[1], "**", "*.png"), recursive=True) if "screenshots" in f and "anim_" not in os.path.basename(f) or ("screenshots" in f and "anim_" in f))
print("screenshots:", files)
if not files:
    sys.exit(0)
tiles = []
for el in ["light", "fire", "water", "death", "darkness", "lightning", "ice", "blood"]:
    for side in ["front", "back"]:
        hit = [f for f in files if f"aura_{el}_{side}" in os.path.basename(f)]
        tiles.append(Image.open(hit[-1]).convert("RGB") if hit else Image.new("RGB", (16, 9), (255, 0, 255)))
W, H = 200, 112
sheet = Image.new("RGB", (W * 4, H * 4))
for i, t in enumerate(tiles):
    t = t.resize((W, H))
    sheet.paste(t, ((i % 4) * W, (i // 4) * H))
buf = io.BytesIO()
sheet.save(buf, "JPEG", quality=45)
data = base64.b64encode(buf.getvalue()).decode()
print("SHEET-BEGIN")
for i in range(0, len(data), 4000):
    print(data[i:i + 4000])
print("SHEET-END")

# One small looping GIF per element from the animation frames, each between its own markers.
for el in ["light", "fire", "water", "death", "darkness", "lightning", "ice", "blood"]:
    frames = [f for f in files if f"anim_{el}_" in os.path.basename(f)]
    if not frames:
        continue
    imgs = [Image.open(f).convert("RGB").resize((320, 180)) for f in frames]
    buf = io.BytesIO()
    imgs[0].save(buf, "GIF", save_all=True, append_images=imgs[1:], duration=100, loop=0)
    data = base64.b64encode(buf.getvalue()).decode()
    print(f"GIF-{el}-BEGIN")
    for i in range(0, len(data), 4000):
        print(data[i:i + 4000])
    print(f"GIF-{el}-END")
