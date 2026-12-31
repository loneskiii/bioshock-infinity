#!/bin/zsh
# The three looks, drawn on the computer over their pictures → build/look.png
source "${0:A:h}/../env.sh"; cd $APP; clang -O2 -DLOOK -Wall -I$E0/nxnative/dm/android app/native/ui.c -lm -o build/look || exit 1
for i in 0 1 2; do build/look $i build/look$i.raw || exit 1; done
python - <<'E'
from PIL import Image
o = Image.new('RGB', (1920, 3240))
for i, n in enumerate(('infinite', 'bioshock1', 'bioshock2')):
    b = Image.open(f'app/art/back-{n}.png').convert('RGB').resize((1920, 1081)); p = Image.frombytes('RGBa', (1420, 1048), open(f'build/look{i}.raw', 'rb').read()).convert('RGBA'); b.paste(p, (250, 16), p); o.paste(b.crop((0, 0, 1920, 1080)), (0, 1080 * i))
o.save('build/look.png')
E
rm -f build/look?.raw
