# Draws Nub (the shapes of android/.../ui/home/Nub.kt) as nub_*.svg; the PNG files are those pages at 162 x 168.
import pathlib
L = 'fill="none" stroke="#1d2b4f" stroke-width="4" stroke-linecap="round"'
EYES = '<circle cx="46" cy="52" r="5.5" fill="#1d2b4f"/><circle cx="74" cy="52" r="5.5" fill="#1d2b4f"/>'
FACE = {
    'ok': EYES + f'<path d="M53 63q7 6 14 0" {L}/>',
    'happy': f'<path d="M39 54q7-9 13 0M68 54q7-9 13 0" {L}/><path d="M52 61h16q-1 9-8 9t-8-9z" fill="#1d2b4f"/>',
    'sleeps': f'<path d="M39 53q7 5 13 0M68 53q7 5 13 0M57 64h6" {L}/>',
    'sorry': f'<path d="m41 47 10 10M51 47 41 57M69 47l10 10M79 47 69 57M53 66q7-5 14 0" {L}/>',
}
HEAD = ('<path d="M51 60h18v36q0 7-9 7t-9-7z" fill="#1d2b4f"/><path d="M20 55c0-23 17-35 40-35s40 12 40 35c0 11-8 16-15 17H35c-7-1-15-6-15-17z" fill="#ff7a3d"/>'
        '<path d="M20 55c0 11 8 16 15 17h50c7-1 15-6 15-17 0 6-8 9-15 9H35c-7 0-15-3-15-9z" fill="#d9622b"/><ellipse cx="60" cy="31" rx="23" ry="6.5" fill="#ffa379"/>')
BASE = '<ellipse cx="60" cy="106" rx="34" ry="11" fill="#1d2b4f"/><ellipse cx="60" cy="103" rx="25" ry="7" fill="#0f1830"/>'
def svg(body): return f'<svg xmlns="http://www.w3.org/2000/svg" width="162" height="168" viewBox="0 0 120 124.44">{body}</svg>'
if __name__ == '__main__':
    here = pathlib.Path(__file__).parent
    for name, face in FACE.items(): (here / f'nub_{name}.svg').write_text(svg(HEAD + face))
    (here / 'nub_base.svg').write_text(svg(BASE))
