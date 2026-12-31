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
azahar() { /tmp/squashfs-root/AppRun "$@" >> shots/azahar.txt 2>&1 & app=$!; }
shot() { sleep "${2:-1}"; import -window root "shots/$1.png"; }
key() { xdotool keydown "$1"; sleep .3; xdotool keyup "$1"; sleep .2; }
window() {
	win=$(xdotool search --sync --name -- "Azahar.*OpenGamepad" | tail -1)
	xdotool windowsize --sync "$win" 820 1010 windowmove "$win" 0 0
	sleep "$1"
}
# The lower screen is under the upper one, both as big as the window lets them, between the menu bar and the status bar.
tap() {
	eval "$(xdotool getwindowgeometry --shell "$win")"
	local high=$((HEIGHT - 50)) scale
	scale=$(awk "BEGIN {a = $WIDTH / 400; b = $high / 480; print a < b ? a : b}")
	xdotool mousemove "$(awk "BEGIN {print int($X + $WIDTH / 2 + ($1 - 160) * $scale)}")" "$(awk "BEGIN {print int($Y + 25 + $high / 2 + $2 * $scale)}")"
	xdotool mousedown 1; sleep .15; xdotool mouseup 1; sleep .3
}
openbox &
python3 3ds/tests/fake_pc.py > shots/pc.txt &
pc=$!

azahar "$PWD/3ds/OpenGamepad.3dsx"
window 5
shot 01-home
tap 37 205                       # QR
shot 02-qr .5
shot 03-play 7
key a; key s; key Up             # A, B, the Circle Pad
tap 43 200                       # L3
tap 270 200                      # Menu
tap 150 22                       # PlayStation controller
tap 150 94; tap 150 94           # the gyroscope for the games
shot 04-options 2
tap 150 210                      # button test
xdotool keydown a; shot 05-test .2; xdotool keyup a
tap 150 205; tap 50 210          # back, back
tap 150 80                       # the touchpad
shot 06-playstation
kill $pc
shot 07-lost 2
tap 150 205                      # stop
shot 08-stopped
kill $app; wait $app 2>/dev/null

# The .cia, installed, in a language the console does not have.
sd=~/.local/share/azahar-emu/sdmc
cp $sd/3ds/OpenGamepad/settings.txt shots/
echo "language ja" >> $sd/3ds/OpenGamepad/settings.txt
app_file="$sd/Nintendo 3DS/00000000000000000000000000000000/00000000000000000000000000000000/title/00040000/0f475000/content/00000000.app"
azahar -i "$PWD/3ds/OpenGamepad.cia" "$app_file"
window 5
shot 09-cia
tap 260 205
shot 10-cia-options
kill $app; wait $app 2>/dev/null
find "$sd" -name "*.app" > shots/installed.txt
cp ~/.local/share/azahar-emu/log/*.txt shots/ 2>/dev/null
cat shots/pc.txt
grep -q "type 24" shots/pc.txt && [ -s shots/10-cia-options.png ] && [ -s shots/installed.txt ]
