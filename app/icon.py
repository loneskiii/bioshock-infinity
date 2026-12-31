"""The icon from the project's picture (icon-source.png), and the three backdrops from theirs (art/). The picture's black corners go: outside its golden frame it is transparent.
Adaptive layers are 108 dp, of which launchers show the middle 72 dp cut to their own shape: the picture inside its frame fills that, over a blurred copy to the edge."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageEnhance
A = Path(__file__).resolve().parent; im = Image.open(A / 'icon-source.png').convert('RGB'); n = im.width; res = A / 'res/mipmap-nodpi'; assets = Path(sys.argv[1])
s = 4; m = Image.new('L', (n, n)); big = Image.new('L', (n * 2, n * 2)); ImageDraw.Draw(big).rounded_rectangle((4, 4, 2 * n - 5, 2 * n - 5), 2 * 245, fill=255); m = big.resize((n, n), Image.LANCZOS)
plain = im.convert('RGBA'); plain.putalpha(m); plain.resize((192, 192), Image.LANCZOS).save(res / 'icon.png')
L, V = 432, 288; inner = im.crop((36, 36, n - 36, n - 36))   # inside the frame, whose corners a round launcher shape would cut unevenly
bg = Image.new('RGB', (L, L)); c = im.crop((150, 150, n - 150, n - 150)).resize((L, L), Image.LANCZOS).filter(ImageFilter.GaussianBlur(20)); c.save(res / 'icon_bg.png')
f = inner.resize((V + 8, V + 8), Image.LANCZOS)
# the plaque must stay whole in a circle of 72 dp: the picture a little smaller, its edges faded into the blurred copy
P = 330; f = im.resize((P, P), Image.LANCZOS).convert('RGBA'); k = Image.new('L', (P, P)); ImageDraw.Draw(k).rounded_rectangle((12, 12, P - 13, P - 13), 58, fill=255); f.putalpha(k)
P2 = 292; f = im.crop((30, 30, n - 30, n - 30)).resize((P2, P2), Image.LANCZOS).convert('RGBA'); k = Image.new('L', (P2, P2)); ImageDraw.Draw(k).rounded_rectangle((10, 10, P2 - 11, P2 - 11), 60, fill=255); f.putalpha(k.filter(ImageFilter.GaussianBlur(5)))
fg = Image.new('RGBA', (L, L)); fg.paste(f, ((L - P2) // 2,) * 2); fg.save(res / 'icon_fg.png')
for i, k in enumerate(('bioshock1', 'bioshock2', 'infinite')):   # the sections' backdrops, the project's pictures, soft and a little dark so that the panel stands out
    b = Image.open(A / f'art/back-{k}.png').convert('RGB').filter(ImageFilter.GaussianBlur(5)); ImageEnhance.Brightness(b).enhance(0.84).save(assets / f'back{i}.jpg', quality=86)
# what a round launcher shows, to look at
r = c.convert('RGBA'); r.alpha_composite(fg); r = r.crop((72, 72, 360, 360)); o = Image.new('L', (288, 288)); ImageDraw.Draw(o).ellipse((0, 0, 287, 287), fill=255); w = Image.new('RGB', (600, 300), 'white'); w.paste(r, (6, 6), o); q = Image.open(res / 'icon.png').resize((288, 288)); w.paste(q, (306, 6), q); w.save(sys.argv[2])
