"""The engine's own assets for the app: the gamepad theme's pack, the overlay font, and every licence the app's parts ask for"""
import shutil, sys
from pathlib import Path
sys.path[:0] = ['.', 'nxnative/dm/android/tools']; from porter.pipeline import ui_font_assets, android_profile
o = Path(sys.argv[1]); pack = android_profile.theme('0100D560102C8000')
for f in ['theme.tsv'] + [f'{l}.png' for l in android_profile.LAYOUTS]: shutil.copyfile(pack / f, o / 'overlay' / f)
for n, f in ui_font_assets().items(): (o / n).parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(f, o / n)
print('theme', pack)
