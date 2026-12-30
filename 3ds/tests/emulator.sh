# Runs OpenGamepad.3dsx in Azahar (unpacked in /tmp/squashfs-root) and takes pictures in shots/. Meant for the CI.
mkdir -p shots ~/.config/azahar-emu
cat > ~/.config/azahar-emu/qt-config.ini <<I
[Renderer]
graphics_api=0
graphics_api\\default=false
[Miscellaneous]
check_for_update_on_start=false
check_for_update_on_start\\default=false
[UI]
confirmClose=false
confirmClose\\default=false
[System]
is_new_3ds=true
is_new_3ds\\default=false
[Camera]
camera_outer_right_name=image
camera_outer_right_name\\default=false
camera_outer_right_config=$PWD/3ds/tests/qr.pgm
camera_outer_right_config\\default=false
I
openbox &
python3 3ds/tests/fake_pc.py > shots/pc.txt &
/tmp/squashfs-root/AppRun "$PWD/3ds/OpenGamepad.3dsx" > shots/azahar.txt 2>&1 &
shot() { sleep "${2:-2}"; import -window root "shots/$1.png"; }
key() { xdotool keydown "$1"; sleep .3; xdotool keyup "$1"; }
shot 1-found 25
xdotool search --name -- "Azahar" | tee shots/windows.txt
win=$(xdotool search --name -- "Azahar" | tail -1)
xdotool windowsize --sync "$win" 820 1010
sleep 2
# The lower screen is under the upper one, both as big as the window lets them, between the menu bar and the status bar.
tap() {
	eval "$(xdotool getwindowgeometry --shell "$win")"
	local high=$((HEIGHT - 50)) scale
	scale=$(awk "BEGIN {a = $WIDTH / 400; b = $high / 480; print a < b ? a : b}")
	xdotool mousemove "$(awk "BEGIN {print int($X + $WIDTH / 2 + ($1 - 160) * $scale)}")" "$(awk "BEGIN {print int($Y + 25 + $high / 2 + $2 * $scale)}")"
	xdotool mousedown 1; sleep .3; xdotool mouseup 1
}
shot 1-resized
tap 43 205
shot 2-qr .7
shot 2-play 8
key a; key s; key Up
xdotool keydown a; shot 3-held 1; xdotool keyup a
shot 4-later 3
cp ~/.local/share/azahar-emu/log/*.txt shots/ 2>/dev/null
cat shots/pc.txt
grep -q "state" shots/pc.txt
