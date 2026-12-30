# Runs OpenGamepad.3dsx in Azahar (unpacked in /tmp/squashfs-root) and takes pictures in shots/. Meant for the CI.
mkdir -p shots ~/.config/azahar-emu
cat > ~/.config/azahar-emu/qt-config.ini <<'I'
[Renderer]
graphics_api=0
graphics_api\default=false
[Miscellaneous]
check_for_update_on_start=false
check_for_update_on_start\default=false
[UI]
confirmClose=false
confirmClose\default=false
[System]
is_new_3ds=true
is_new_3ds\default=false
I
openbox &
python3 3ds/tests/fake_pc.py > shots/pc.txt &
/tmp/squashfs-root/AppRun "$PWD/3ds/OpenGamepad.3dsx" > shots/azahar.txt 2>&1 &
shot() { sleep "${2:-2}"; import -window root "shots/$1.png"; }
key() { xdotool keydown "$1"; sleep .3; xdotool keyup "$1"; }
shot 1-found 25
xdotool search --name -- "Azahar" | tee shots/windows.txt
xdotool mousemove 500 300 click 1
key a
shot 2-play
key a; key s; key Up
xdotool keydown a; shot 3-held 1; xdotool keyup a
shot 4-later 3
cp ~/.local/share/azahar-emu/log/*.txt shots/ 2>/dev/null
cat shots/pc.txt
grep -q "state" shots/pc.txt
