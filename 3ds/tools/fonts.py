# The letters of the app as 3DS fonts: Archivo, and Noto Sans CJK for what it lacks, cut down to the characters in lang.c.
# fonts.py <build folder> <romfs folder> <NotoSansCJK-Bold.ttc>
import pathlib, re, subprocess, sys
from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

build, romfs, noto = map(pathlib.Path, sys.argv[1:4])
here = pathlib.Path(__file__).parent.parent
SIZES = {'big': 21, 'mid': 12.75, 'small': 10.5}  # points at 96 dpi: 28, 17 and 14 pixels
rows = re.findall(r'^\s*\[\w+\] = \{(.*)\},$', (here / 'source/lang.c').read_text('utf-8'), re.M)
words = [[bytes(w, 'utf-8').decode('utf-8').replace('\\n', '') for w in re.findall(r'"((?:[^"\\]|\\.)*)"', r)] for r in rows]
assert words and all(len(w) == 8 for w in words), 'lang.c does not have eight languages everywhere'
ASCII = {chr(c) for c in range(32, 127)} | set('↑↓←→↖↗↘↙…')


def cut(font, chars, path):
    options = subset.Options(layout_features=[], hinting=False, notdef_outline=True)
    tool = subset.Subsetter(options)
    tool.populate(text=''.join(chars))
    tool.subset(font)
    font.save(path)


latin = instancer.instantiateVariableFont(TTFont(here.parent / 'android/app/src/main/res/font/archivo.ttf'), {'wght': 800, 'wdth': 100})
has = {chr(c) for c in latin.getBestCmap()}
everything = set(''.join(w for r in words for w in r)) | ASCII
cut(latin, everything & has, build / 'archivo.ttf')
for name, columns, face in (('latin', range(5), 0), ('sc', [5], 2), ('tc', [6], 3), ('ja', [7], 0)):
    need = (ASCII | set(''.join(r[c] for r in words for c in columns))) - has
    cjk = TTFont(noto, fontNumber=face)
    lacking = need - {chr(c) for c in cjk.getBestCmap()}
    assert not lacking, f'{name}: no font has {lacking}'
    cut(cjk, need, build / f'{name}.otf')
    for size, points in SIZES.items():
        subprocess.run(['mkbcfnt', '-s', str(points), '-o', romfs / f'{name}_{size}.bcfnt', build / 'archivo.ttf', build / f'{name}.otf'], check=True)
print('fonts ready')
