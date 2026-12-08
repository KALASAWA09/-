"""Turns the skill capture screenshots into one small looping GIF per skill and prints each as base64 between
markers, so the previews can be read from the job log as well as downloaded."""
import base64, glob, io, os, sys
from PIL import Image

root = sys.argv[1]
files = sorted(f for f in glob.glob(os.path.join(root, "**", "*.png"), recursive=True) if "screenshots" in f)
print("screenshots:", len(files))
os.makedirs(os.path.join(root, "gifs"), exist_ok=True)
for skill in ["fire", "light", "water", "death", "darkness", "lightning", "ice", "blood", "king"]:
    frames = [f for f in files if os.path.basename(f).split(".")[0].rsplit("_", 1)[0].endswith("skill_" + skill)]
    if not frames:
        continue
    size = (400, 225) if skill == "king" else (320, 180)
    imgs = [Image.open(f).convert("RGB").resize(size) for f in frames]
    imgs = [i.quantize(colors=96, method=Image.Quantize.MEDIANCUT) for i in imgs]
    buf = io.BytesIO()
    imgs[0].save(buf, "GIF", save_all=True, append_images=imgs[1:], duration=150 if skill != "king" else 200, loop=0)
    with open(os.path.join(root, "gifs", skill + ".gif"), "wb") as out:
        out.write(buf.getvalue())
    data = base64.b64encode(buf.getvalue()).decode()
    print(f"GIF-{skill}-BEGIN")
    for i in range(0, len(data), 4000):
        print(data[i:i + 4000])
    print(f"GIF-{skill}-END")
