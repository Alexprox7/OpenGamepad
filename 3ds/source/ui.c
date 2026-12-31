#include "ui.h"
#include "gfx.h"
#include <math.h>
#include <stdio.h>

#define SAY(w) WORD[w][u->lang]

static void box(float x, float y, float w, float h, uint32_t fill) {
	gfxRect(x + 3, y + 3, w, h, INK);
	gfxRect(x, y, w, h, INK);
	gfxRect(x + 2, y + 2, w - 4, h - 4, fill);
}
static void button(const OgBox *b, uint32_t fill, GfxSize size, const char *text) {
	box(b->x, b->y, b->w, b->h, fill);
	gfxText(b->x + b->w / 2.f, b->y + b->h / 2.f + (size == T_MID ? 6 : 5), size, CENTRE, INK, b->w - 10, text);
}
static void disc(float x, float y, float r, uint32_t fill) {
	gfxDisc(x + 2, y + 3, r, INK);
	gfxDisc(x, y, r, INK);
	gfxDisc(x, y, r - 2, fill);
}

// --- Upper screen

static void title(const char *text, float y) {
	char line[2][40] = {"", ""};
	int row = 0, at = 0;
	for (; *text; text++) {
		if (*text == '\n') row = 1, at = 0;
		else if (at < 39) line[row][at++] = *text;
	}
	gfxText(24, y, T_BIG, LEFT, INK, 196, line[0]);
	gfxText(24, y + 31, T_BIG, LEFT, INK, 196, line[1]);
}

static void battery(const Ui *u) {
	gfxRect(24, 197, 34, 17, INK);
	gfxRect(58, 202, 4, 7, INK);
	gfxRect(26, 199, 30, 13, PAPER);
	gfxRect(28, 201, 26 * u->battery / 100.f, 9, u->battery <= 20 ? CORAL : INK);
	char text[8];
	snprintf(text, sizeof text, "%d%%", u->battery);
	gfxText(70, 212, T_MID, LEFT, INK, 60, text);
}

static void nub(GfxSprite mood, float lean) {
	gfxNub(NUB_BASE, 306, 196, 1, 1, 0);
	gfxNub(mood, 306, 196, 1, 1, lean);
}

static uint32_t testColour(uint32_t key) { return key & (K_A | K_B | K_X | K_Y) ? SUN : PAPER; }

static void testTop(const Ui *u) {
	static const struct { uint32_t key; const char *name; int word; } KEYS[] = {
		{K_A, "A", JUMP}, {K_B, "B", DODGE}, {K_X, "X", HEADBUTT}, {K_Y, "Y", SPIN}, {K_L, "L", -1}, {K_R, "R", -1}, {K_ZL, "ZL", -1}, {K_ZR, "ZR", -1},
		{K_START, "START", -1}, {K_SELECT, "SELECT", -1}, {K_UP, "↑", -1}, {K_DOWN, "↓", -1}, {K_LEFT, "←", -1}, {K_RIGHT, "→", -1},
	};
	gfxRect(0, 196, 400, 44, SAND);
	gfxRect(0, 194, 400, 3, INK);
	float t = u->testKey ? (u->ms - u->testAt) / 450.f : 1, x = 246, y = 206, sx = .85f, sy = .85f;
	float lean = u->input.cx / 155.f * 22 + u->input.sx / 155.f * 22, wave = t < 1 ? sinf(t * 3.14159f) : 0;
	x += u->input.cx / 155.f * 30;
	if (t < 1) switch (u->testKey) {
		case K_A: y -= wave * 46; sy *= 1 + wave * .06f; break;
		case K_B: x -= wave * 90; lean -= wave * 24; break;
		case K_X: x += wave * 34; lean += wave * 58; break;
		case K_Y: sx *= .08f + .92f * fabsf(cosf(t * 6.28318f)); y -= wave * 14; break;
		default: sy *= 1 - wave * .18f; sx *= 1 + wave * .1f; break;
	}
	float shade = 34 - (206 - y) * .25f;
	gfxRect(x - shade, 208, shade * 2, 6, DUNE);
	gfxNub(t < 1 ? NUB_HAPPY : NUB_OK, x, y, sx, sy, lean);
	gfxText(382, 34, T_SMALL, RIGHT, INK, 150, SAY(TEST));
	if (!u->testKey) { gfxText(18, 36, T_MID, LEFT, INK, 210, SAY(PRESS)); return; }
	for (size_t i = 0; i < sizeof KEYS / sizeof *KEYS; i++) if (KEYS[i].key == u->testKey) {
		char text[48];
		snprintf(text, sizeof text, KEYS[i].word < 0 ? "%s" : "%s: %s", KEYS[i].name, KEYS[i].word < 0 ? "" : SAY(KEYS[i].word));
		OgBox b = {Z_NONE, 18, 16, KEYS[i].word < 0 ? 84 : 158, 36};
		button(&b, testColour(u->testKey), T_MID, text);
	}
}

bool uiLowBattery(const Ui *u) { return u->battery <= 10 && !u->charging; }

static void qrTop(const Ui *u) {
	if (!u->noCamera) gfxCamera();
	for (int i = 0; i < 4; i++) {
		float x = i & 1 ? 284 : 116, y = i & 2 ? 204 : 36, dx = i & 1 ? -30 : 0, dy = i & 2 ? -30 : 0;
		gfxRect(x + dx - 4, y - 4, 38, 8, INK);
		gfxRect(x - 4, y + dy - 4, 8, 38, INK);
		gfxRect(x + dx - 2, y - 2, 34, 4, SUN);
		gfxRect(x - 2, y + dy - 2, 4, 34, SUN);
	}
}

void uiTop(const Ui *u) {
	bool low = uiLowBattery(u);
	gfxRect(0, 0, 400, 240, low && u->screen != S_TEST ? CORAL : SKY);
	if (u->screen == S_TEST) { testTop(u); return; }
	if (u->screen == S_QR) { qrTop(u); return; }
	if (u->net == NET_LOST) {
		nub(NUB_SORRY, -12);
		title(SAY(LOST), 58);
		gfxText(24, 122, T_SMALL, LEFT, INK, 222, SAY(RETRYING));
		gfxText(24, 142, T_SMALL, LEFT, INK, 222, SAY(PC_ON));
	} else if (low) {
		nub(NUB_SLEEPS, 0);
		title(SAY(LOW), 58);
		gfxText(24, 122, T_SMALL, LEFT, INK, 222, SAY(CHARGE));
	} else if (u->net == NET_ON || u->net == NET_CONNECTING) {
		nub(NUB_OK, 0);
		title(u->host.name[0] ? u->host.name : u->host.ip, 58);
		gfxText(24, 84, T_MID, LEFT, INK, 222, SAY(u->net == NET_ON ? CONNECTED : CONNECTING));
		if (u->net == NET_ON && u->player >= 0) {
			char text[32];
			snprintf(text, sizeof text, SAY(PLAYER), u->player + 1);
			OgBox b = {Z_NONE, 24, 106, 130, 38};
			button(&b, SUN, T_MID, text);
		}
	} else if (u->net == NET_NO_WIFI) {
		nub(NUB_SLEEPS, 0);
		title(SAY(NO_WIFI), 58);
		gfxText(24, 122, T_SMALL, LEFT, INK, 222, SAY(NO_WIFI_HINT));
	} else {
		nub(u->hostCount ? NUB_HAPPY : NUB_OK, 0);
		if (u->hostCount) title("OpenGamepad", 58);
		else {
			title(SAY(SEARCHING), 58);
			gfxText(24, 122, T_SMALL, LEFT, INK, 222, SAY(OPEN_COMPANION));
			gfxText(24, 142, T_SMALL, LEFT, INK, 222, SAY(SAME_NETWORK));
		}
	}
	battery(u);
}

// --- Lower screen

static const OgBox WIDE = {Z_NONE, 14, 184, 286, 42}, HOME[3] = {{Z_NONE, 12, 184, 50, 42}, {Z_NONE, 71, 184, 146, 42}, {Z_NONE, 226, 184, 78, 42}},
	THIRD[3] = {{Z_NONE, 10, 192, 74, 36}, {Z_NONE, 93, 192, 104, 36}, {Z_NONE, 206, 192, 100, 36}};
static OgBox rowBox(int i) { return (OgBox){Z_NONE, 14, 12 + i * 42, 286, 34}; }
static OgBox optionBox(int i) { return (OgBox){Z_NONE, 10, 8 + i * 36, 296, 29}; }
static bool in(const OgBox *b, int x, int y) { return x >= b->x && x < b->x + b->w && y >= b->y && y < b->y + b->h; }

enum { O_CONTROLLER, O_LETTERS, O_MOTION, O_SCREENS, O_SHOULDERS };   // the last one only without ZL and ZR
static int options(const Ui *u) { return u->config.isNew ? 4 : 5; }
static bool linked(const Ui *u) { return u->net == NET_ON || u->net == NET_LOST || u->net == NET_CONNECTING; }

static void optionsBottom(const Ui *u) {
	const OgConfig *c = &u->config;
	const char *name[] = {SAY(CONTROLLER), SAY(LETTERS), SAY(MOTION), SAY(SCREENS), SAY(SHOULDERS)};
	const char *value[] = {
		c->playStation ? "PlayStation" : "Xbox", SAY(c->byLetter ? BY_LETTER : BY_POSITION), SAY(MOTION_NO + c->motion),
		SAY(SCREENS_ALL + c->screens), c->shouldersAreTriggers ? "L2, R2" : "L1, R1",
	};
	for (int i = 0; i < options(u); i++) {
		OgBox b = optionBox(i);
		box(b.x, b.y, b.w, b.h, u->row == i ? SUN : PAPER);
		gfxText(b.x + 10, b.y + 20, T_SMALL, LEFT, INK, 96, name[i]);
		gfxText(b.x + b.w - 10, b.y + 20, T_SMALL, RIGHT, INK, 176, value[i]);
	}
	button(THIRD, PAPER, T_SMALL, SAY(BACK));
	button(THIRD + 1, PAPER, T_SMALL, SAY(TEST));
	if (linked(u)) button(THIRD + 2, CORAL, T_SMALL, SAY(DISCONNECT));
}

static void playBottom(const Ui *u) {
	int n;
	const OgBox *b = ogBoxes(u->config.isNew, &n);
	for (int i = 0; i < n; i++, b++) {
		bool held = u->finger.zone == b->zone;
		uint32_t fill = held ? SUN : PAPER;
		float cx = b->x + b->w / 2.f, cy = b->y + b->h / 2.f;
		switch (b->zone) {
			case Z_L2: button(b, fill, T_MID, "L2"); break;
			case Z_R2: button(b, fill, T_MID, "R2"); break;
			case Z_MENU: button(b, PAPER, T_SMALL, SAY(MENU)); break;
			case Z_L3: case Z_R3:
				if (u->config.isNew) box(b->x, b->y, b->w, b->h, fill);
				else disc(cx, cy, b->w / 2.f, fill);
				gfxText(cx, cy + 6, T_MID, CENTRE, INK, b->w - 8, b->zone == Z_L3 ? "L3" : "R3");
				break;
			case Z_GUIDE:
				if (u->config.isNew) box(b->x, b->y, b->w, b->h, fill);
				else disc(cx, cy, b->w / 2.f, fill);
				gfxDisc(cx, cy, 10, INK);
				gfxDisc(cx, cy, 7, fill);
				gfxDisc(cx, cy, 4, INK);
				break;
			case Z_STICK:
				gfxDisc(cx, cy, b->w / 2.f, INK);
				disc(cx + u->finger.rx * 40, cy - u->finger.ry * 40, 28, SUN);
				break;
			case Z_PAD:
				box(b->x, b->y, b->w, b->h, held ? SUN : PAPER);
				gfxText(cx, cy + 6, T_MID, CENTRE, INK, 260, SAY(u->playStation ? TOUCHPAD : RIGHT_STICK));
				break;
			case Z_NONE: break;
		}
	}
}

void uiBottom(const Ui *u) {
	gfxRect(0, 0, 320, 240, SKY);
	if (u->screen == S_OPTIONS) { optionsBottom(u); return; }
	if (u->screen == S_TEST) { button(&WIDE, PAPER, T_MID, SAY(BACK)); return; }
	if (u->screen == S_QR) {
		gfxText(160, 96, T_SMALL, CENTRE, INK, 290, SAY(u->noCamera ? NO_CAMERA : QR_HINT));
		button(&WIDE, PAPER, T_MID, SAY(BACK));
		return;
	}
	if (u->net == NET_ON) { playBottom(u); return; }
	if (linked(u)) { button(&WIDE, PAPER, T_MID, SAY(STOP)); return; }
	for (int i = 0; i < u->hostCount; i++) {
		OgBox b = rowBox(i);
		box(b.x, b.y, b.w, b.h, u->row == i ? SUN : PAPER);
		gfxText(b.x + 12, b.y + 23, T_MID, LEFT, INK, 160, u->hosts[i].name);
		gfxText(b.x + b.w - 12, b.y + 22, T_SMALL, RIGHT, INK, 104, u->hosts[i].ip);
	}
	if (!u->hostCount) gfxText(160, 96, T_SMALL, CENTRE, INK, 280, SAY(EXIT_HINT));
	button(HOME, PAPER, T_MID, "QR");
	button(HOME + 1, PAPER, T_SMALL, SAY(WRITE_ADDRESS));
	button(HOME + 2, PAPER, T_SMALL, SAY(OPTIONS));
}

// --- Touches and buttons

bool uiMoves(const Ui *u) { return u->screen == S_TEST || u->screen == S_QR; }

void uiNet(Ui *u) {
	if (u->screen == S_QR && linked(u)) u->screen = S_HOME;
	if (u->screen == S_HOME && u->net == NET_ON) u->screen = S_PLAY;
	if (u->screen == S_PLAY && !linked(u)) u->screen = S_HOME;
	if (u->screen == S_HOME && u->row >= u->hostCount) u->row = 0;
}

static Action go(Ui *u, Screen s) { u->screen = s; u->row = 0; u->testKey = 0; uiNet(u); return ACT_NONE; }

static Action change(Ui *u, int option) {
	OgConfig *c = &u->config;
	switch (option) {
		case O_CONTROLLER: c->playStation = !c->playStation; return ACT_CONTROLLER;
		case O_LETTERS: c->byLetter = !c->byLetter; break;
		case O_MOTION: c->motion = (c->motion + 1) % 3; break;
		case O_SCREENS: c->screens = (c->screens + 1) % 3; break;
		case O_SHOULDERS: c->shouldersAreTriggers = !c->shouldersAreTriggers; break;
	}
	return ACT_CHANGED;
}

Action uiTap(Ui *u, int x, int y) {
	if (u->screen == S_OPTIONS) {
		for (int i = 0; i < options(u); i++) {
			OgBox b = optionBox(i);
			if (in(&b, x, y)) { u->row = i; return change(u, i); }
		}
		if (in(THIRD, x, y)) return go(u, S_HOME);
		if (in(THIRD + 1, x, y)) return go(u, S_TEST);
		if (linked(u) && in(THIRD + 2, x, y)) { go(u, S_HOME); return ACT_STOP; }
		return ACT_NONE;
	}
	if (u->screen == S_TEST) return in(&WIDE, x, y) ? go(u, S_OPTIONS) : ACT_NONE;
	if (u->screen == S_QR) return in(&WIDE, x, y) ? go(u, S_HOME) : ACT_NONE;
	if (u->net == NET_ON) return u->finger.zone == Z_MENU ? go(u, S_OPTIONS) : ACT_NONE;
	if (linked(u)) return in(&WIDE, x, y) ? ACT_STOP : ACT_NONE;
	for (int i = 0; i < u->hostCount; i++) {
		OgBox b = rowBox(i);
		if (in(&b, x, y)) { u->picked = u->row = i; return ACT_CONNECT; }
	}
	if (in(HOME, x, y)) return go(u, S_QR);
	if (in(HOME + 1, x, y)) return ACT_ADDRESS;
	return in(HOME + 2, x, y) ? go(u, S_OPTIONS) : ACT_NONE;
}

Action uiKeys(Ui *u, uint32_t down) {
	if (!down) return ACT_NONE;
	if (u->screen == S_TEST) {
		u->testKey = down & -down;
		u->testAt = u->ms;
		return ACT_NONE;
	}
	if (u->screen == S_QR) return down & K_B ? go(u, S_HOME) : ACT_NONE;
	int rows = u->screen == S_OPTIONS ? options(u) : linked(u) ? 0 : u->hostCount;
	if (rows && down & K_DOWN) u->row = (u->row + 1) % rows;
	if (rows && down & K_UP) u->row = (u->row + rows - 1) % rows;
	if (u->screen == S_OPTIONS) {
		if (down & K_B) return go(u, S_HOME);
		return down & (K_A | K_LEFT | K_RIGHT) ? change(u, u->row) : ACT_NONE;
	}
	if (u->net == NET_ON) return ACT_NONE; // they belong to the game
	if (linked(u)) return down & K_B ? ACT_STOP : ACT_NONE;
	if (down & K_START) return ACT_EXIT;
	if (rows && down & K_A) { u->picked = u->row; return ACT_CONNECT; }
	return ACT_NONE;
}
