"""The two Rapture fonts cut to the setup's letters, as C headers: Kaisei Decol Bold (BioShock) and Josefin Sans at weight 600 (BioShock 2). Both OFL 1.1.
The copies carry no font name: "Josefin Sans" is reserved, a changed copy may not use it."""
import io, sys
from pathlib import Path
from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
A = Path(__file__).resolve().parent; L = [*range(0x20, 0x7f), *range(0xa0, 0x250)]
for src, var, name in (('KaiseiDecol-Bold.ttf', 'UI_FONT_KAISEI', 'ui_font_kaisei.h'), ('JosefinSans.ttf', 'UI_FONT_JOSEFIN', 'ui_font_josefin.h')):
    f = TTFont(A / src)
    if 'fvar' in f: f = instancer.instantiateVariableFont(f, {'wght': 600})
    print(name, [str(n) for n in f['name'].names if n.nameID in (0, 13)][:2])
    o = subset.Options(); o.layout_features = ['kern']; o.hinting = False; o.legacy_kern = True; o.notdef_outline = True; o.name_IDs = [0, 13, 14]
    s = subset.Subsetter(o); s.populate(unicodes=L); s.subset(f); b = io.BytesIO(); f.save(b); b = b.getvalue()
    (A.parent / 'native' / name).write_text(f'// Made by app/fonts/make.py from {src} (OFL 1.1): do not edit.\nstatic const unsigned char {var}[{len(b)}] = {{\n' + '\n'.join(','.join(map(str, b[i:i + 40])) + ',' for i in range(0, len(b), 40)) + '\n};\n'); print(len(b))
