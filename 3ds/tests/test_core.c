// make -C 3ds test
#include "../source/core.h"
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static int done;
static void check(bool ok, const char *what) {
	if (!ok) { printf("FAILED: %s\n", what); exit(1); }
	done++;
}
static bool near(float a, float b) { return fabsf(a - b) < .02f; }

static OgState map(OgConfig c, OgInput in, int tx, int ty) {
	OgFinger f = {0};
	OgState s;
	if (tx) in.touch = true, in.tx = tx, in.ty = ty;
	ogFinger(&f, &c, &in, 1000);
	ogMap(&c, &in, &f, &s);
	return s;
}

int main(void) {
	uint8_t p[64];
	size_t n = ogHello(p, 3, 0x0102030405060708ull, true);
	const uint8_t hello[] = {20, 0, 1, 9, 3, 0, 0, 1, 2, 3, 4, 5, 6, 7, 8, 'O', 'G', 'P', 1, 1};
	check(n == sizeof hello && !memcmp(p, hello, n), "hello: id big-endian, marker, controller");

	OgState s = {0x1234, -2, 32767, -32768, 5, 200, 7};
	n = ogState(p, 258, &s);
	const uint8_t state[] = {19, 0, 1, 9, 2, 1, 1, 0x34, 0x12, 0xFE, 0xFF, 0xFF, 0x7F, 0, 0x80, 5, 0, 200, 7};
	check(n == sizeof state && !memcmp(p, state, n), "state");

	n = ogMotion(p, 0, 0x01020304, (OgVec){0, 0, 1}, (OgVec){-1.5f, 0, 5000});
	const uint8_t motion[] = {23, 0, 1, 9, 0, 0, 17, 4, 3, 2, 1, 0, 0, 0, 0, 0xE8, 3, 0xF1, 0xFF, 0, 0, 0xFF, 0x7F};
	check(n == sizeof motion && !memcmp(p, motion, n), "motion: mg and tenths of a degree, no overflow");

	n = ogTouch(p, 0, &(OgPad){true, true, 1919, 941});
	const uint8_t touch[] = {12, 0, 1, 9, 0, 0, 24, 3, 0x7F, 7, 0xAD, 3};
	check(n == sizeof touch && !memcmp(p, touch, n), "touchpad");

	const uint8_t reply[] = {13, 0, 1, 22, 0, 0x34, 0x12, 1, 'O', 'G', 'P', 1, 1, 8, 0};
	OgMessage m;
	check(ogRead(reply, sizeof reply, &m) == 13 && m.type == 0 && m.size == 8 && m.data[1] == 0x12, "a reply is read");
	check(ogRead(reply, 12, &m) == 0 && ogRead(reply, 1, &m) == 0, "half a message waits");
	check(ogRead((uint8_t[]){4, 0, 1, 22, 0}, 5, &m) == -1, "an impossible length is refused");
	check(ogRead((uint8_t[]){0, 9, 1, 22, 0}, 5, &m) == -1, "and one longer than any message");

	int port;
	char name[12];
	check(ogHere("OGP-HERE 47800 PC-SALA", 22, &port, name, sizeof name) && port == 47800 && !strcmp(name, "PC-SALA"), "the PC answers");
	check(ogHere("OGP-HERE 1 Nintendo Switch", 26, &port, name, sizeof name) && !strcmp(name, "Nintendo Sw"), "a long name is cut");
	check(!ogHere("OGP-HERE 99999 X", 16, &port, name, sizeof name) && !ogHere("OGP-DISCOVER", 12, &port, name, sizeof name)
		&& !ogHere("OGP-HERE 47800", 14, &port, name, sizeof name), "other packets are not answers");

	char ips[4][16];
	check(ogQr("opengamepad://connect?c=192.168.1.20_10.0.0.5_47800", ips, 4, &port) == 2 && port == 47800 && !strcmp(ips[0], "192.168.1.20")
		&& !strcmp(ips[1], "10.0.0.5"), "the companion's QR code: every address, then the port");
	check(ogQr("opengamepad://connect?c=1.1.1.1_2.2.2.2_3.3.3.3_4.4.4.4_5.5.5.5_80", ips, 4, &port) == 4 && port == 80, "no more than there is room for");
	const char *const wrong[] = {"https://example.com", "opengamepad://connect?c=47800", "opengamepad://connect?c=pc.local_47800", "opengamepad://connect?c=1.2.3.4_0",
		"opengamepad://connect?c=1.2.3.400_47800", "opengamepad://connect?c=1.2.3.4_47800x", "opengamepad://connect?c=1.2.3.4", "opengamepad://connect?c=", ""};
	for (size_t i = 0; i < sizeof wrong / sizeof *wrong; i++) check(ogQr(wrong[i], ips, 4, &port) == 0, "any other code is refused");

	OgConfig old = {0}, new3 = {.isNew = true};
	s = map(old, (OgInput){.keys = K_B | K_UP | K_START | K_L}, 0, 0);
	check(s.buttons == (X_A | X_UP | X_START | X_LB) && !s.lt, "the lower button is A");
	s = map((OgConfig){.byLetter = true}, (OgInput){.keys = K_A | K_X}, 0, 0);
	check(s.buttons == (X_A | X_X), "or by letter");
	s = map((OgConfig){.shouldersAreTriggers = true}, (OgInput){.keys = K_L | K_R}, 0, 0);
	check(s.lt == 255 && s.rt == 255 && !s.buttons, "L and R as triggers");
	s = map(new3, (OgInput){.keys = K_L | K_ZR}, 0, 0);
	check(s.buttons == X_LB && s.rt == 255, "ZL and ZR are the triggers");
	s = map((OgConfig){.isNew = true, .shouldersAreTriggers = true}, (OgInput){.keys = K_L}, 0, 0);
	check(s.buttons == X_LB && !s.lt, "a setting of the old console changes nothing on a New 3DS");

	s = map(old, (OgInput){.cx = 10, .cy = -8}, 0, 0);
	check(!s.lx && !s.ly, "a stick at rest is still");
	s = map(old, (OgInput){.cx = 155}, 0, 0);
	check(s.lx == 32767 && !s.ly, "all the way");
	s = map(old, (OgInput){.cx = -120, .cy = -120}, 0, 0);
	check(s.lx < -23000 && s.lx == s.ly, "corners stay on the circle");
	s = map(new3, (OgInput){.sy = 155}, 0, 0);
	check(s.ry == 32767, "C-Stick, up is positive");

	int count;
	for (int k = 0; k < 4; k++) {
		OgConfig c = {.isNew = k & 1, .macros = k & 2 ? 7 : 0};
		const OgBox *b = ogBoxes(&c, &count);
		for (int i = 0; i < count; i++) {
			check(b[i].x >= 0 && b[i].y >= 0 && b[i].x + b[i].w <= 320 && b[i].y + b[i].h <= 240, "boxes are on the screen");
			check(b[i].w >= 36 && b[i].h >= 32, "and wide enough for a thumb");
			for (int j = 0; j < i; j++)
				check(b[i].x >= b[j].x + b[j].w || b[j].x >= b[i].x + b[i].w || b[i].y >= b[j].y + b[j].h || b[j].y >= b[i].y + b[i].h, "never one over another");
			s = map(c, (OgInput){0}, b[i].x + b[i].w / 2, b[i].y + b[i].h / 2);
			OgZone z = b[i].zone;
			check((z == Z_L3) == !!(s.buttons & X_L3) && (z == Z_R3) == !!(s.buttons & X_R3) && (z == Z_GUIDE) == !!(s.buttons & X_GUIDE)
				&& (z == Z_L2) == (s.lt == 255) && (z == Z_R2) == (s.rt == 255), "each box does its own thing");
		}
	}

	const OgBox *b = ogBoxes(&old, &count);
	while (b->zone != Z_STICK) b++;
	OgFinger f = {0};
	OgInput in = {.touch = true, .tx = b->x + b->w - 2, .ty = b->y + b->h / 2};
	ogFinger(&f, &old, &in, 0);
	check(near(f.rx, 1) && near(f.ry, 0), "the finger at the edge pushes the right stick");
	in.tx = 0;
	ogFinger(&f, &old, &in, 10);
	check(f.zone == Z_STICK && near(f.rx, -1), "it keeps the stick when it slides out");
	in.touch = false;
	ogFinger(&f, &old, &in, 20);
	check(f.zone == Z_NONE && f.rx == 0, "and lets it go");

	OgConfig ps = {.isNew = true, .playStation = true};
	OgPad t;
	f = (OgFinger){0};
	in = (OgInput){.touch = true, .tx = 160, .ty = 87};
	ogFinger(&f, &new3, &in, 0);
	check(f.rx == 0, "the aim area starts where the finger lands");
	in.ty -= 30;
	ogFinger(&f, &new3, &in, 10);
	check(f.ry > .5f, "and goes up with it");
	f = (OgFinger){0};
	ogFinger(&f, &ps, &in, 100);
	ogTouchpad(&ps, &f, false, 100, &t);
	ogMap(&ps, &in, &f, &s);
	check(t.down && !t.click && abs(t.x - 960) < 20 && !s.rx && !s.ry, "with a PlayStation controller it is the touchpad");
	in.touch = false;
	ogFinger(&f, &ps, &in, 200);
	ogTouchpad(&ps, &f, false, 200, &t);
	check(t.down && t.click, "a tap presses it");
	ogTouchpad(&ps, &f, false, 400, &t);
	check(!t.down && !t.click, "for a moment");
	in = (OgInput){.touch = true, .tx = 60, .ty = 87};
	ogFinger(&f, &ps, &in, 1000);
	in.tx = 200;
	ogFinger(&f, &ps, &in, 1050);
	in.touch = false;
	ogFinger(&f, &ps, &in, 1100);
	ogTouchpad(&ps, &f, false, 1100, &t);
	check(!t.down && !t.click, "a swipe does not");

	OgVec a = ogAccel(0, -512, 0);
	check(near(a.z, 1) && near(a.x, 0) && near(a.y, 0), "flat on the table gravity pushes up through the screen");
	a = ogAccel(0, 0, -512);
	check(near(a.y, 1), "upright, through the top edge");
	OgGyro g = {0};
	OgVec v = ogTurn(&g, 144, 1438, 0, 14.375f, .005f);
	check(near(v.x, -10.02f) && near(v.z, 100.03f) && near(v.y, 0), "turns: left becomes right, out stays out");
	for (int i = 0; i < 2000; i++) v = ogTurn(&g, 30, -20, 10, 14.375f, .005f);
	check(fabsf(v.x) < .1f && fabsf(v.y) < .1f && fabsf(v.z) < .1f, "a console that rests stops drifting");
	v = ogTurn(&g, 30, -20 + 1438, 10, 14.375f, .005f);
	check(fabsf(v.z - 100) < .5f, "and a real turn still counts in full");
	for (int i = 0; i < 2000; i++) v = ogTurn(&g, 0, 600, 0, 14.375f, .005f);
	check(v.z > 40, "a long steady turn is not taken for rest");

	s = (OgState){0};
	ogAim(&s, (OgVec){0, 0, -40}, (OgVec){0, 0, 1});
	check(!s.rx && !s.ry, "aim waits for L2");
	s.lt = 255;
	ogAim(&s, (OgVec){0, 0, -40}, (OgVec){0, 0, 1});
	check(s.rx > 32767 * .39f && s.rx < 32767 * .41f && abs(s.ry) < 10, "held flat, turning clockwise looks right");
	s = (OgState){.lt = 255};
	ogAim(&s, (OgVec){0, -40, 0}, (OgVec){0, 1, 0});
	check(s.rx > 32767 * .39f, "held upright too");
	s = (OgState){.lt = 255, .rx = 32767};
	ogAim(&s, (OgVec){500, 0, -500}, (OgVec){0, 0, 1});
	check(s.rx == 32767 && s.ry > 15000, "added to the stick, never past its end");

	// START + SELECT
	OgCombo k = {0};
	uint32_t got = 0;
	int combos = 0;
#define KEYS(from, to, held) for (uint32_t ms = from; ms < to; ms += 4) { in = (OgInput){.keys = held}; combos += ogCombo(&k, &in, ms); got |= in.keys; }
	KEYS(1000, 1030, K_START) KEYS(1030, 1300, K_START | K_SELECT | K_A) KEYS(1300, 1400, K_SELECT) KEYS(1400, 1600, 0)
	check(combos == 1 && got == K_A, "START + SELECT is for the app, once: the game sees neither");
	got = 0;
	KEYS(2000, 2040, K_START)
	check(!got, "START alone waits a moment");
	KEYS(2040, 2070, 0)
	check(got == K_START, "a quick tap is not lost");
	KEYS(2070, 2120, 0)
	check(!in.keys, "nor held");
	KEYS(3000, 3100, K_SELECT)
	check(in.keys == K_SELECT, "a long one arrives while it is held");
	KEYS(3100, 3200, K_SELECT | K_START)
	check(combos == 2 && !in.keys, "START can come later than SELECT");

	// Backlights
	OgLight l = {0};
	OgConfig dim = {.screens = SCREENS_OFF}, low = {.screens = SCREENS_BOTTOM}, on = {0};
	check(ogLight(&l, &dim, false, false, false, false, 90000) == 3, "in the menus always on");
	check(ogLight(&l, &dim, true, false, false, false, 94000) == 3 && ogLight(&l, &dim, true, false, false, false, 95000) == 0, "off after five seconds of play");
	check(ogLight(&l, &dim, true, true, false, false, 96000) == 3 && ogLight(&l, &dim, true, false, false, false, 100000) == 3, "a touch lights them");
	check(ogLight(&l, &dim, true, false, true, false, 100100) == 0 && ogLight(&l, &dim, true, false, true, false, 100200) == 3, "START + SELECT off, and on");
	check(ogLight(&l, &on, true, false, true, false, 200000) == 0 && ogLight(&l, &on, true, false, false, false, 900000) == 0, "whatever the setting, until asked again");
	check(ogLight(&l, &on, true, false, false, true, 900000) == 1, "the upper one alone when there is something to say");
	check(ogLight(&l, &low, true, true, false, false, 900001) == 2, "only the lower one");

	// Macros
	OgRecorder r = {0};
	ogRecord(&r, &(OgInput){0}, 1000);
	check(!ogRecorded(&r, 1500)->count, "nothing pressed, nothing recorded");
	ogRecord(&r, &(OgInput){.cy = -150, .keys = 1u << 20}, 2000);
	ogRecord(&r, &(OgInput){.cy = -146}, 2050);
	ogRecord(&r, &(OgInput){.cx = 110, .cy = -110}, 2100);
	ogRecord(&r, &(OgInput){.cx = 150, .keys = K_Y}, 2150);
	ogRecord(&r, &(OgInput){0}, 2230);
	OgMacro ms3[OG_MACROS] = {[1] = *ogRecorded(&r, 9000)};
	check(ms3[1].count == 3 && ms3[1].steps[0].y == -8 && ms3[1].steps[0].ms == 100 && !ms3[1].steps[0].keys && ms3[1].steps[2].keys == K_Y && ms3[1].steps[2].ms == 80,
		"a quarter circle and Y, with their times, without the wait before and after");
	FILE *file = tmpfile();
	ogMacrosSave(file, ms3);
	fputs("4 1 0 0 10\n1 1 9 0 10\n1 1 0 0 0\n", file);
	rewind(file);
	OgMacro back[OG_MACROS];
	check(ogMacrosLoad(file, back) == 2 && !memcmp(back[1].steps, ms3[1].steps, 3 * sizeof(OgStep)) && back[1].count == 3 && !back[0].count, "saved and read again, nonsense refused");
	fclose(file);
	OgPlayer play = {0};
	f = (OgFinger){.zone = Z_M2, .since = 5000};
#define AT(ms) (in = (OgInput){.keys = K_L}, ogPlay(&play, back, &f, &in, ms), in)
	check(AT(5000).cy == -155 && AT(5099).keys == K_L && AT(5100).cx > 90, "played with the same times, together with what is held");
	f.zone = Z_NONE;
	check(AT(5160).keys == (K_L | K_Y) && AT(5160).cx == 155, "to the end even if the finger leaves");
	check(AT(5231).keys == K_L && AT(5280).keys == K_L && !play.macro, "then it stops");
	f = (OgFinger){.zone = Z_M2, .since = 6000};
	(void)AT(6000), (void)AT(6235);
	check(AT(6275).keys == K_L && !AT(6300).cy && !play.macro, "a tap plays it once, even if the finger is slow to leave");
	check(AT(6500).cy == -155, "again and again under a finger that stays");
	play = (OgPlayer){0};
	f.since = 8000;
	in = (OgInput){.cx = 120, .keys = K_B};
	ogPlay(&play, back, &f, &in, 8000);
	check(in.cx == 120 && !in.cy && in.keys == K_B, "the player's own stick comes first");
	in = (OgInput){.cx = 120, .keys = K_B};
	ogPlay(&play, back, &f, &in, 8160);
	check(in.cx == 120 && in.keys == (K_B | K_Y), "and buttons are added to the player's");
	in = (OgInput){.cx = -9, .cy = 5};
	ogPlay(&play, back, &f, &in, 8170);
	check(in.cx == 155, "a stick at rest leaves it to the macro");
	f.zone = Z_M1;
	play = (OgPlayer){0};
	check(AT(7000).keys == K_L && !play.macro, "an empty one does nothing");
	r = (OgRecorder){0};
	ogRecord(&r, &(OgInput){.keys = K_A}, 100);
	ogRecord(&r, &(OgInput){0}, 200);
	check(!r.made.count, "the button that opened the recording is not part of it");
	for (int i = 0; i < 300; i++) ogRecord(&r, &(OgInput){.keys = i & 1 ? K_A : K_B}, 1000 + i * 10);
	check(ogRecorded(&r, 9000)->count == OG_STEPS && r.made.steps[OG_STEPS - 1].ms == 10, "a long one stops at its limit");
	OgConfig one = {.isNew = true, .macros = 2};
	check(ogShown(&one, Z_M2) && !ogShown(&one, Z_M1) && ogShown(&one, Z_PAD), "only the macros that exist have a button");
	f = (OgFinger){0};
	ogFinger(&f, &one, &(OgInput){.touch = true, .tx = 50, .ty = 140}, 0);
	check(f.zone == Z_NONE, "and only they answer");

	// A worn stick that rests off its centre is not a step that lasts until Save.
	r = (OgRecorder){0};
	ogRecord(&r, &(OgInput){.cx = 18}, 100);
	ogRecord(&r, &(OgInput){.cx = 18, .keys = K_A}, 200);
	ogRecord(&r, &(OgInput){.cx = 18}, 250);
	check(ogRecorded(&r, 4000)->count == 1 && r.made.steps[0].ms == 50 && !r.made.steps[0].x, "only what was pressed is recorded");

	// The buttons the console does not have
	OgConfig sony = {.isNew = true, .playStation = true};
	int extras;
	ogExtras(&old, &extras), check(extras == 5, "five on a 3DS: L2, L3, Guide, R3, R2");
	ogExtras(&new3, &extras), check(extras == 3, "ZL and ZR exist on the New one");
	const OgBox *x = ogExtras(&sony, &extras);
	check(extras == 4 && x[3].zone == Z_PAD, "the press of the touchpad with the PlayStation controller");
	check(ogExtra(&sony, &(OgInput){.touch = true, .tx = x[0].x + 5, .ty = x[0].y + 5}) == K_L3 && !ogExtra(&sony, &(OgInput){.tx = x[0].x + 5, .ty = x[0].y + 5})
		&& !ogExtra(&sony, &(OgInput){.touch = true, .tx = 160, .ty = 230}), "under the finger, and only there");
	s = map(new3, (OgInput){.keys = K_L3 | K_GUIDE}, 0, 0);
	check(s.buttons == (X_L3 | X_GUIDE), "from a macro they reach the game");
	s = map((OgConfig){.shouldersAreTriggers = true}, (OgInput){.keys = K_R3 | K_ZL}, 0, 0);
	check(s.buttons == X_R3 && s.lt == 255 && !s.rt, "L2 too on a 3DS, however L and R are set");
	ogTouchpad(&sony, &(OgFinger){0}, true, 100, &t);
	check(t.down && t.click && abs(t.x - 960) < 20, "the touchpad is pressed in its middle");
	ogTouchpad(&sony, &(OgFinger){0}, false, 100, &t);
	check(!t.down && !t.click, "and only then");
	OgMacro wide[OG_MACROS] = {{1, {{K_PAD | K_GUIDE | K_ZR, 0, 0, 30}}}};
	file = tmpfile();
	ogMacrosSave(file, wide);
	rewind(file);
	check(ogMacrosLoad(file, back) == 1 && back[0].steps[0].keys == (K_PAD | K_GUIDE | K_ZR), "saved with the others");
	fclose(file);

	printf("ok, %d checks\n", done);
	return 0;
}
