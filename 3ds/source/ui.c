#include "ui.h"
#include "gfx.h"
#include <math.h>
#include <stdio.h>
#include <string.h>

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

enum { O_CONTROLLER, O_LETTERS, O_MOTION, O_SCREENS, O_MACROS, O_SHOULDERS };   // the last one only without ZL and ZR
static int options(const Ui *u) { return u->config.isNew ? 5 : 6; }

/** The option under the cursor, in plain words. */
static void hintTop(const Ui *u) {
	const OgConfig *c = &u->config;
	const int name[] = {CONTROLLER, LETTERS, MOTION, SCREENS, MACRO, SHOULDERS}, hint[] = {H_XBOX + c->playStation, H_POSITION + c->byLetter, H_STILL + c->motion, H_SCREENS_ALL + c->screens, H_MACRO, H_SHOULDERS};
	nub(NUB_OK, 0);
	title(SAY(name[u->row]), 58);
	const char *text = SAY(hint[u->row]);
	for (int y = 98; *text; y += 22) {
		char line[96];
		size_t size = strcspn(text, "\n");
		snprintf(line, sizeof line, "%.*s", (int)size, text);
		gfxText(24, y, T_SMALL, LEFT, INK, 222, line);
		text += size + (text[size] == '\n');
	}
	battery(u);
}

static uint32_t testColour(uint32_t key) { return key & (K_A | K_B | K_X | K_Y) ? SUN : PAPER; }

static const struct { uint32_t key; const char *name; int word; } KEYS[] = {
		{K_A, "A", JUMP}, {K_B, "B", DODGE}, {K_X, "X", HEADBUTT}, {K_Y, "Y", SPIN}, {K_L, "L", -1}, {K_R, "R", -1}, {K_ZL, "ZL", -1}, {K_ZR, "ZR", -1},
		{K_START, "START", -1}, {K_SELECT, "SELECT", -1}, {K_UP, "↑", -1}, {K_DOWN, "↓", -1}, {K_LEFT, "←", -1}, {K_RIGHT, "→", -1},
		{K_L3, "L3", -1}, {K_R3, "R3", -1}, {K_GUIDE, "Guide", -1}, {K_PAD, "Pad", -1},
};

/** What a macro presses, one after the other. */
static void spell(const OgMacro *m, bool isNew, char *out, size_t size) {
	static const char *const WAY[3][3] = {{"↙", "↓", "↘"}, {"←", "", "→"}, {"↖", "↑", "↗"}};
	OgStep before = {0};
	const char *way = "";
	size_t at = 0;
	out[0] = 0;
	for (int i = 0; i < m->count; before = m->steps[i++]) {
		const OgStep *s = &m->steps[i];
		const char *now = WAY[(s->y > 2) - (s->y < -2) + 1][(s->x > 2) - (s->x < -2) + 1];
		if (at + 28 > size) { strcpy(out + at, "…"); return; }
		if (now != way && *now) at += sprintf(out + at, "%s ", now);
		way = now;
		for (size_t k = 0; k < sizeof KEYS / sizeof *KEYS; k++)
			if (s->keys & ~before.keys & KEYS[k].key && at + 12 <= size) at += sprintf(out + at, "%s ", isNew || !(KEYS[k].key & (K_ZL | K_ZR)) ? KEYS[k].name : KEYS[k].key == K_ZL ? "L2" : "R2");
	}
}

static void testTop(const Ui *u) {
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
	if (!u->cameraError) gfxCamera();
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
	if (u->screen == S_OPTIONS && u->net != NET_LOST) { hintTop(u); return; }
	if (u->screen == S_MACROS || u->screen == S_RECORD) {
		char name[4] = {'M', '1' + u->picked, 0};
		bool record = u->screen == S_RECORD;
		nub(u->recording.count && record ? NUB_HAPPY : NUB_OK, 0);
		title(record ? name : SAY(MACRO), 58);
		gfxText(24, 122, T_SMALL, LEFT, INK, 222, SAY(record ? RECORD : MACRO_HINT));
		if (record) gfxText(24, 142, T_SMALL, LEFT, INK, 222, SAY(RECORD_EMPTY));
		battery(u);
		return;
	}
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
static const OgBox HALF[2] = {{Z_NONE, 14, 184, 138, 42}, {Z_NONE, 162, 184, 138, 42}};
static OgBox optionBox(int i, int n) { return n > 5 ? (OgBox){Z_NONE, 10, 6 + i * 30, 296, 25} : (OgBox){Z_NONE, 10, 8 + i * 36, 296, 29}; }
static bool in(const OgBox *b, int x, int y) { return x >= b->x && x < b->x + b->w && y >= b->y && y < b->y + b->h; }

static bool linked(const Ui *u) { return u->net == NET_ON || u->net == NET_LOST || u->net == NET_CONNECTING; }

static void optionsBottom(const Ui *u) {
	const OgConfig *c = &u->config;
	const char *name[] = {SAY(CONTROLLER), SAY(LETTERS), SAY(MOTION), SAY(SCREENS), SAY(MACRO), SAY(SHOULDERS)};
	char macros[12] = "";
	for (int i = 0; i < OG_MACROS; i++) if (c->macros >> i & 1) sprintf(macros + strlen(macros), " M%d", i + 1);
	const char *value[] = {
		c->playStation ? "PlayStation" : "Xbox", SAY(c->byLetter ? BY_LETTER : BY_POSITION), SAY(MOTION_NO + c->motion),
		SAY(SCREENS_ALL + c->screens), c->macros ? macros + 1 : SAY(EMPTY), c->shouldersAreTriggers ? "L2, R2" : "L1, R1",
	};
	for (int i = 0; i < options(u); i++) {
		OgBox b = optionBox(i, options(u));
		int y = b.y + b.h / 2 + 6;
		box(b.x, b.y, b.w, b.h, u->row == i ? SUN : PAPER);
		gfxText(b.x + 10, y, T_SMALL, LEFT, INK, 96, name[i]);
		gfxText(b.x + b.w - 10, y, T_SMALL, RIGHT, INK, 176, value[i]);
	}
	button(THIRD, PAPER, T_SMALL, SAY(BACK));
	button(THIRD + 1, PAPER, T_SMALL, SAY(TEST));
	if (linked(u)) button(THIRD + 2, CORAL, T_SMALL, SAY(DISCONNECT));
}

static void ring(float x, float y, uint32_t fill) {
	gfxDisc(x, y, 10, INK);
	gfxDisc(x, y, 7, fill);
	gfxDisc(x, y, 4, INK);
}

static void macrosBottom(const Ui *u) {
	char text[48];
	if (u->screen == S_RECORD) {
		spell(&u->recording, u->config.isNew, text, sizeof text);
		box(14, 20, 286, 54, u->recording.count ? SUN : PAPER);
		gfxText(157, 53, T_MID, CENTRE, INK, 266, text);
		int n;
		const OgBox *b = ogExtras(&u->config, &n);
		const OgStep *last = u->recording.count ? &u->recording.steps[u->recording.count - 1] : NULL;
		for (int i = 0; i < n; i++, b++) {
			uint32_t fill = last && !last->ms && last->keys & ogZoneKey(b->zone) ? SUN : PAPER;
			const char *name = b->zone == Z_L2 ? "L2" : b->zone == Z_R2 ? "R2" : b->zone == Z_L3 ? "L3" : b->zone == Z_R3 ? "R3" : b->zone == Z_PAD ? SAY(TOUCHPAD) : "";
			button(b, fill, b->zone == Z_PAD ? T_SMALL : T_MID, name);
			if (b->zone == Z_GUIDE) ring(b->x + b->w / 2.f, b->y + b->h / 2.f, fill);
		}
		button(HALF, PAPER, T_MID, SAY(CANCEL));
		button(HALF + 1, SUN, T_MID, SAY(SAVE));
		return;
	}
	for (int i = 0; i < OG_MACROS; i++) {
		OgBox b = rowBox(i);
		char name[4] = {'M', '1' + i, 0};
		spell(&u->macros[i], u->config.isNew, text, sizeof text);
		box(b.x, b.y, b.w, b.h, u->row == i ? SUN : PAPER);
		gfxText(b.x + 12, b.y + 23, T_MID, LEFT, INK, 40, name);
		gfxText(b.x + b.w - 12, b.y + 22, T_SMALL, RIGHT, INK, 216, *text ? text : SAY(EMPTY));
	}
	button(&WIDE, PAPER, T_MID, SAY(BACK));
}

static void playBottom(const Ui *u) {
	int n;
	const OgBox *b = ogBoxes(&u->config, &n);
	for (int i = 0; i < n; i++, b++) {
		if (!ogShown(&u->config, b->zone)) continue;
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
				ring(cx, cy, fill);
				break;
			case Z_STICK:
				gfxDisc(cx, cy, b->w / 2.f, INK);
				disc(cx + u->finger.rx * 40, cy - u->finger.ry * 40, 28, SUN);
				break;
			case Z_PAD:
				box(b->x, b->y, b->w, b->h, held ? SUN : PAPER);
				gfxText(cx, cy + 6, T_MID, CENTRE, INK, 260, SAY(u->playStation ? TOUCHPAD : RIGHT_STICK));
				break;
			case Z_M1: button(b, fill, T_MID, "M1"); break;
			case Z_M2: button(b, fill, T_MID, "M2"); break;
			case Z_M3: button(b, fill, T_MID, "M3"); break;
			case Z_NONE: break;
		}
	}
}

void uiBottom(const Ui *u) {
	gfxRect(0, 0, 320, 240, SKY);
	if (u->screen == S_OPTIONS) { optionsBottom(u); return; }
	if (u->screen == S_MACROS || u->screen == S_RECORD) { macrosBottom(u); return; }
	if (u->screen == S_TEST) { button(&WIDE, PAPER, T_MID, SAY(BACK)); return; }
	if (u->screen == S_QR) {
		gfxText(160, 96, T_SMALL, CENTRE, INK, 290, SAY(u->cameraError ? NO_CAMERA : QR_HINT));
		char code[12];
		snprintf(code, sizeof code, "%08lX", (unsigned long)u->cameraError);
		if (u->cameraError) gfxText(160, 122, T_SMALL, CENTRE, INK, 290, code);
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
		case O_CONTROLLER:
			c->playStation = !c->playStation;
			if (!c->playStation && c->motion == MOTION_SENSOR) c->motion = MOTION_OFF; // an Xbox controller has none
			return ACT_CONTROLLER;
		case O_LETTERS: c->byLetter = !c->byLetter; break;
		case O_MOTION:
			c->motion = (c->motion + 1) % 3;
			if (c->motion == MOTION_SENSOR && !c->playStation) { c->playStation = true; return ACT_CONTROLLER; }
			break;
		case O_SCREENS: c->screens = (c->screens + 1) % 3; break;
		case O_MACROS: return go(u, S_MACROS);
		case O_SHOULDERS: c->shouldersAreTriggers = !c->shouldersAreTriggers; break;
	}
	return ACT_CHANGED;
}

static Action record(Ui *u, int which) {
	u->picked = which;
	u->screen = S_RECORD;
	memset(&u->recording, 0, sizeof u->recording);
	return ACT_RECORD;
}

Action uiTap(Ui *u, int x, int y) {
	if (u->screen == S_MACROS) {
		for (int i = 0; i < OG_MACROS; i++) {
			OgBox b = rowBox(i);
			if (in(&b, x, y)) return record(u, i);
		}
		return in(&WIDE, x, y) ? go(u, S_OPTIONS) : ACT_NONE;
	}
	if (u->screen == S_RECORD) {
		bool save = in(HALF + 1, x, y);
		if (!save && !in(HALF, x, y)) return ACT_NONE;
		go(u, S_MACROS);
		u->row = u->picked;
		return save ? ACT_SAVE : ACT_NONE;
	}
	if (u->screen == S_OPTIONS) {
		for (int i = 0; i < options(u); i++) {
			OgBox b = optionBox(i, options(u));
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
	if (u->screen == S_RECORD) return ACT_NONE; // they are being recorded
	int rows = u->screen == S_OPTIONS ? options(u) : u->screen == S_MACROS ? OG_MACROS : linked(u) ? 0 : u->hostCount;
	if (rows && down & K_DOWN) u->row = (u->row + 1) % rows;
	if (rows && down & K_UP) u->row = (u->row + rows - 1) % rows;
	if (u->screen == S_OPTIONS) {
		if (down & K_B) return go(u, S_HOME);
		return down & (K_A | K_LEFT | K_RIGHT) ? change(u, u->row) : ACT_NONE;
	}
	if (u->screen == S_MACROS) return down & K_B ? go(u, S_OPTIONS) : down & K_A ? record(u, u->row) : ACT_NONE;
	if (u->net == NET_ON) return ACT_NONE; // they belong to the game
	if (linked(u)) return down & K_B ? ACT_STOP : ACT_NONE;
	if (down & K_START) return ACT_EXIT;
	if (rows && down & K_A) { u->picked = u->row; return ACT_CONNECT; }
	return ACT_NONE;
}
