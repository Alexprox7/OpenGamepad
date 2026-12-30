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
	for (int k = 0; k < 2; k++) {
		const OgBox *b = ogBoxes(k, &count);
		for (int i = 0; i < count; i++) {
			check(b[i].x >= 0 && b[i].y >= 0 && b[i].x + b[i].w <= 320 && b[i].y + b[i].h <= 240, "boxes are on the screen");
			check(b[i].w >= 36 && b[i].h >= 32, "and wide enough for a thumb");
			for (int j = 0; j < i; j++)
				check(b[i].x >= b[j].x + b[j].w || b[j].x >= b[i].x + b[i].w || b[i].y >= b[j].y + b[j].h || b[j].y >= b[i].y + b[i].h, "never one over another");
			s = map((OgConfig){.isNew = k}, (OgInput){0}, b[i].x + b[i].w / 2, b[i].y + b[i].h / 2);
			OgZone z = b[i].zone;
			check((z == Z_L3) == !!(s.buttons & X_L3) && (z == Z_R3) == !!(s.buttons & X_R3) && (z == Z_GUIDE) == !!(s.buttons & X_GUIDE)
				&& (z == Z_L2) == (s.lt == 255) && (z == Z_R2) == (s.rt == 255), "each box does its own thing");
		}
	}

	const OgBox *b = ogBoxes(false, &count);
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
	ogTouchpad(&f, 100, &t);
	ogMap(&ps, &in, &f, &s);
	check(t.down && !t.click && abs(t.x - 960) < 20 && !s.rx && !s.ry, "with a PlayStation controller it is the touchpad");
	in.touch = false;
	ogFinger(&f, &ps, &in, 200);
	ogTouchpad(&f, 200, &t);
	check(t.down && t.click, "a tap presses it");
	ogTouchpad(&f, 400, &t);
	check(!t.down && !t.click, "for a moment");
	in = (OgInput){.touch = true, .tx = 60, .ty = 87};
	ogFinger(&f, &ps, &in, 1000);
	in.tx = 200;
	ogFinger(&f, &ps, &in, 1050);
	in.touch = false;
	ogFinger(&f, &ps, &in, 1100);
	ogTouchpad(&f, 1100, &t);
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

	printf("ok, %d checks\n", done);
	return 0;
}
