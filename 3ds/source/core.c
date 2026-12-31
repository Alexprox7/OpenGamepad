#include "core.h"
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

// --- Messages

static uint8_t *put16(uint8_t *p, int v) { p[0] = v; p[1] = v >> 8; return p + 2; }
static int16_t whole(float v) { return v > 32767 ? 32767 : v < -32768 ? -32768 : (int16_t)lroundf(v); }

static uint8_t *begin(uint8_t *out, uint16_t seq, uint8_t type) {
	out[2] = 1;
	out[3] = 9;
	put16(out + 4, seq);
	out[6] = type;
	return out + 7;
}
static size_t end(uint8_t *out, uint8_t *p) { put16(out, p - out); return p - out; }

size_t ogHello(uint8_t *out, uint16_t seq, uint64_t id, bool playStation) {
	uint8_t *p = begin(out, seq, 0);
	for (int i = 56; i >= 0; i -= 8) *p++ = id >> i;
	memcpy(p, "OGP\1", 4);
	p[4] = playStation;
	return end(out, p + 5);
}

size_t ogState(uint8_t *out, uint16_t seq, const OgState *s) {
	uint8_t *p = put16(begin(out, seq, 1), s->buttons);
	p = put16(put16(put16(put16(p, s->lx), s->ly), s->rx), s->ry);
	*p++ = s->lt;
	*p++ = s->rt;
	return end(out, p);
}

size_t ogMotion(uint8_t *out, uint16_t seq, uint32_t us, OgVec a, OgVec g) {
	uint8_t *p = put16(put16(begin(out, seq, 17), us), us >> 16);
	p = put16(put16(put16(p, whole(a.x * 1000)), whole(a.y * 1000)), whole(a.z * 1000));
	p = put16(put16(put16(p, whole(g.x * 10)), whole(g.y * 10)), whole(g.z * 10));
	return end(out, p);
}

size_t ogTouch(uint8_t *out, uint16_t seq, const OgPad *t) {
	uint8_t *p = begin(out, seq, 24);
	*p++ = t->down | t->click << 1;
	return end(out, put16(put16(p, t->x), t->y));
}

int ogRead(const uint8_t *buf, size_t n, OgMessage *m) {
	if (n < 2) return 0;
	size_t size = buf[0] | buf[1] << 8;
	if (size < 5 || size > 1024) return -1;
	if (n < size) return 0;
	*m = (OgMessage){buf[4], buf + 5, size - 5};
	return size;
}

bool ogHere(const char *buf, size_t n, int *port, char *name, size_t nameSize) {
	char line[96];
	int at = 0;
	if (n >= sizeof line) n = sizeof line - 1;
	memcpy(line, buf, n);
	line[n] = 0;
	if (sscanf(line, "OGP-HERE %6d %n", port, &at) != 1 || !at || !line[at] || *port < 1 || *port > 65535) return false;
	snprintf(name, nameSize, "%.*s", (int)nameSize - 1, line + at);
	return true;
}

// --- The lower screen

static const OgBox OLD[] = {
	{Z_L2, 10, 10, 92, 46}, {Z_R2, 218, 10, 92, 46}, {Z_L3, 14, 84, 52, 52}, {Z_R3, 14, 154, 52, 52},
	{Z_GUIDE, 78, 88, 44, 44}, {Z_MENU, 74, 164, 56, 36}, {Z_STICK, 138, 74, 144, 144},
};
static const OgBox NEW[] = {
	{Z_PAD, 12, 12, 292, 150}, {Z_L3, 12, 180, 62, 44}, {Z_GUIDE, 88, 180, 62, 44}, {Z_R3, 164, 180, 62, 44}, {Z_MENU, 240, 180, 64, 44},
};

static const OgBox OLD_MACROS[] = {
	{Z_L2, 10, 10, 76, 46}, {Z_R2, 234, 10, 76, 46}, {Z_M1, 94, 10, 42, 46}, {Z_M2, 139, 10, 42, 46}, {Z_M3, 184, 10, 42, 46},
	{Z_L3, 14, 84, 52, 52}, {Z_R3, 14, 154, 52, 52}, {Z_GUIDE, 78, 88, 44, 44}, {Z_MENU, 74, 164, 56, 36}, {Z_STICK, 138, 74, 144, 144},
};
static const OgBox NEW_MACROS[] = {
	{Z_PAD, 12, 12, 292, 100}, {Z_M1, 12, 124, 90, 44}, {Z_M2, 113, 124, 90, 44}, {Z_M3, 214, 124, 90, 44},
	{Z_L3, 12, 180, 62, 44}, {Z_GUIDE, 88, 180, 62, 44}, {Z_R3, 164, 180, 62, 44}, {Z_MENU, 240, 180, 64, 44},
};

const OgBox *ogBoxes(const OgConfig *c, int *count) {
#define TABLE(t) (*count = sizeof t / sizeof *t, t)
	if (c->macros) return c->isNew ? TABLE(NEW_MACROS) : TABLE(OLD_MACROS);
	return c->isNew ? TABLE(NEW) : TABLE(OLD);
}

bool ogShown(const OgConfig *c, OgZone zone) { return zone < Z_M1 || c->macros >> (zone - Z_M1) & 1; }

static const OgBox *boxOf(const OgConfig *c, OgZone zone) {
	int n;
	const OgBox *b = ogBoxes(c, &n);
	for (int i = 0; i < n; i++) if (b[i].zone == zone) return b + i;
	return NULL;
}

static void push(OgFinger *f, float x, float y) {
	float size = hypotf(x, y);
	if (size > 1) x /= size, y /= size;
	f->rx = x;
	f->ry = -y;
}

enum { TAP_MS = 220, TAP_PX = 8, CLICK_MS = 90 };

int ogQr(const char *text, char ips[][16], int max, int *port) {
	static const char HEAD[] = "opengamepad://connect?c=";
	if (strncmp(text, HEAD, sizeof HEAD - 1)) return 0;
	int found = 0;
	for (text += sizeof HEAD - 1;;) {
		unsigned a, b, c, d;
		int size = 0;
		if (sscanf(text, "%3u.%3u.%3u.%3u%n", &a, &b, &c, &d, &size) != 4 || text[size] != '_' || a > 255 || b > 255 || c > 255 || d > 255) break;
		if (found < max) snprintf(ips[found++], 16, "%u.%u.%u.%u", a, b, c, d);
		text += size + 1;
	}
	int size = 0;
	if (sscanf(text, "%5d%n", port, &size) != 1 || text[size] || *port < 1 || *port > 65535) return 0;
	return found;
}

void ogFinger(OgFinger *f, const OgConfig *c, const OgInput *in, uint32_t ms) {
	if (!in->touch) {
		bool tap = f->zone == Z_PAD && c->playStation && ms - f->since < TAP_MS && hypotf(f->x - f->x0, f->y - f->y0) < TAP_PX;
		if (tap) f->clickUntil = ms + CLICK_MS;
		f->zone = Z_NONE;
		f->rx = f->ry = 0;
		return;
	}
	f->x = in->tx;
	f->y = in->ty;
	if (f->zone == Z_NONE) {
		int n;
		const OgBox *b = ogBoxes(c, &n);
		for (int i = 0; i < n; i++)
			if (ogShown(c, b[i].zone) && f->x >= b[i].x && f->x < b[i].x + b[i].w && f->y >= b[i].y && f->y < b[i].y + b[i].h) f->zone = b[i].zone;
		f->x0 = f->x;
		f->y0 = f->y;
		f->since = ms;
		f->clickUntil = 0;
	}
	if (f->zone == Z_STICK) {
		const OgBox *b = boxOf(c, Z_STICK);
		push(f, (f->x - b->x - b->w / 2) / 60.f, (f->y - b->y - b->h / 2) / 60.f);
	} else if (f->zone == Z_PAD && !c->playStation) {
		push(f, (f->x - f->x0) / 45.f, (f->y - f->y0) / 45.f);
	}
}

void ogTouchpad(const OgConfig *c, const OgFinger *f, bool pressed, uint32_t ms, OgPad *out) {
	const OgBox *b = boxOf(c, Z_PAD);
	bool click = f->zone == Z_NONE && f->clickUntil && (int32_t)(f->clickUntil - ms) > 0;
	float x = (f->x - b->x) / (float)(b->w - 1), y = (f->y - b->y) / (float)(b->h - 1);
	if (pressed && f->zone != Z_PAD && !click) x = y = .5f;
	click |= pressed;
	*out = (OgPad){f->zone == Z_PAD || click, click, fminf(fmaxf(x, 0), 1) * 1919, fminf(fmaxf(y, 0), 1) * 941};
}

// --- Buttons and sticks

static void stick(int x, int y, int16_t *ox, int16_t *oy) {
	const float dead = 14, full = 145;
	float size = hypotf(x, y);
	if (size <= dead) { *ox = *oy = 0; return; }
	float k = fminf((size - dead) / (full - dead), 1) / size * 32767;
	*ox = x * k;
	*oy = y * k;
}

void ogMap(const OgConfig *c, const OgInput *in, const OgFinger *f, OgState *out) {
	static const struct { uint32_t key; uint16_t position, letter; } MAP[] = {
		{K_A, X_B, X_A}, {K_B, X_A, X_B}, {K_X, X_Y, X_X}, {K_Y, X_X, X_Y},
		{K_UP, X_UP, X_UP}, {K_DOWN, X_DOWN, X_DOWN}, {K_LEFT, X_LEFT, X_LEFT}, {K_RIGHT, X_RIGHT, X_RIGHT},
		{K_START, X_START, X_START}, {K_SELECT, X_BACK, X_BACK},
	};
	OgState s = {0};
	for (size_t i = 0; i < sizeof MAP / sizeof *MAP; i++)
		if (in->keys & MAP[i].key) s.buttons |= c->byLetter ? MAP[i].letter : MAP[i].position;

	bool l = in->keys & K_L, r = in->keys & K_R, l2 = in->keys & K_ZL, r2 = in->keys & K_ZR;
	if (c->shouldersAreTriggers && !c->isNew) l2 |= l, r2 |= r, l = r = false;
	l2 |= f->zone == Z_L2;
	r2 |= f->zone == Z_R2;
	s.buttons |= (l ? X_LB : 0) | (r ? X_RB : 0) | (f->zone == Z_L3 || in->keys & K_L3 ? X_L3 : 0) | (f->zone == Z_R3 || in->keys & K_R3 ? X_R3 : 0)
		| (f->zone == Z_GUIDE || in->keys & K_GUIDE ? X_GUIDE : 0);
	s.lt = l2 ? 255 : 0;
	s.rt = r2 ? 255 : 0;

	stick(in->cx, in->cy, &s.lx, &s.ly);
	stick(in->sx, in->sy, &s.rx, &s.ry);
	if (f->rx || f->ry) s.rx = f->rx * 32767, s.ry = f->ry * 32767;
	*out = s;
}

// --- START + SELECT

enum { TOGETHER_MS = 60, AGAIN_MS = 50 };

bool ogCombo(OgCombo *k, OgInput *in, uint32_t ms) {
	const uint32_t two = K_START | K_SELECT;
	uint32_t held = in->keys & two;
	bool now = false;
	in->keys &= ~two;
	if (held == two) {
		now = !k->both;
		k->both = true;
		k->alone = 0;
	} else if (!held) {
		if (k->alone && !k->sent) k->tapped = k->alone, k->until = ms + AGAIN_MS; // too short to have been sent: it goes now
		*k = (OgCombo){.tapped = k->tapped, .until = k->until};
	} else if (!k->both) {
		if (!k->alone) k->alone = held, k->since = ms;
		k->sent |= ms - k->since >= TOGETHER_MS;
		if (k->sent) in->keys |= held;
	}
	if (k->tapped && (int32_t)(k->until - ms) > 0) in->keys |= k->tapped;
	else k->tapped = 0;
	return now;
}

// --- Backlights

enum { AWAKE_MS = 5000 };

int ogLight(OgLight *l, const OgConfig *c, bool playing, bool touch, bool combo, bool say, uint32_t ms) {
	if (touch || !playing) l->dark = false, l->since = ms;
	else if (combo) l->dark = !l->dark, l->since = ms;
	else if (c->screens == SCREENS_OFF && ms - l->since >= AWAKE_MS) l->dark = true;
	return (l->dark ? 0 : playing && c->screens == SCREENS_BOTTOM ? 2 : 3) | say;
}

// --- Macros

enum { MACRO_KEYS = 0xFCFFF, STICK_REST = 25, STICK_MOVE = 14, GAP_MS = 40, HOLD_MS = 500, LONGEST_MS = 60000 };

static int eighths(int v) { int e = (abs(v) * 8 + 77) / 155; return v < 0 ? -(e > 8 ? 8 : e) : e > 8 ? 8 : e; }

const OgBox *ogExtras(const OgConfig *c, int *count) {
	static const OgBox ON_OLD[] = {{Z_L2, 14, 92, 50, 48}, {Z_L3, 73, 92, 50, 48}, {Z_GUIDE, 132, 92, 50, 48}, {Z_R3, 191, 92, 50, 48}, {Z_R2, 250, 92, 50, 48}};
	static const OgBox ON_NEW[] = {{Z_L3, 14, 92, 88, 48}, {Z_GUIDE, 113, 92, 88, 48}, {Z_R3, 212, 92, 88, 48}};
	static const OgBox ON_NEW_PS[] = {{Z_L3, 14, 92, 56, 48}, {Z_GUIDE, 80, 92, 56, 48}, {Z_R3, 146, 92, 56, 48}, {Z_PAD, 212, 92, 88, 48}};
	return !c->isNew ? TABLE(ON_OLD) : c->playStation ? TABLE(ON_NEW_PS) : TABLE(ON_NEW);
}

uint32_t ogZoneKey(OgZone zone) {
	switch (zone) {
		case Z_L2: return K_ZL;
		case Z_R2: return K_ZR;
		case Z_L3: return K_L3;
		case Z_R3: return K_R3;
		case Z_GUIDE: return K_GUIDE;
		case Z_PAD: return K_PAD;
		default: return 0;
	}
}

uint32_t ogExtra(const OgConfig *c, const OgInput *in) {
	int n;
	const OgBox *b = ogExtras(c, &n);
	for (int i = 0; i < n && in->touch; i++, b++)
		if (in->tx >= b->x && in->tx < b->x + b->w && in->ty >= b->y && in->ty < b->y + b->h) return ogZoneKey(b->zone);
	return 0;
}

void ogRecord(OgRecorder *r, const OgInput *in, uint32_t ms) {
	OgMacro *m = &r->made;
	OgStep s = {.keys = in->keys & MACRO_KEYS};
	bool rest = hypotf(in->cx, in->cy) <= STICK_REST;
	// A stick held still trembles: only a real move is a new step.
	if (rest) r->cx = r->cy = 0;
	else if (abs(in->cx - r->cx) > STICK_MOVE || abs(in->cy - r->cy) > STICK_MOVE) r->cx = in->cx, r->cy = in->cy;
	s.x = eighths(r->cx);
	s.y = eighths(r->cy);
	if (!m->count) {
		bool nothing = !s.keys && !s.x && !s.y;
		r->ready |= nothing;
		if (nothing || !r->ready) return;
	} else {
		OgStep *last = &m->steps[m->count - 1];
		if (last->ms) return; // full
		if (last->keys == s.keys && last->x == s.x && last->y == s.y) return;
		uint32_t lasted = ms - r->at;
		last->ms = lasted < 1 ? 1 : lasted > LONGEST_MS ? LONGEST_MS : lasted;
		if (m->count == OG_STEPS) return;
	}
	m->steps[m->count++] = s;
	r->at = ms;
}

const OgMacro *ogRecorded(OgRecorder *r, uint32_t ms) {
	OgMacro *m = &r->made;
	if (!m->count) return m;
	OgStep *last = &m->steps[m->count - 1];
	if (!last->keys && !last->x && !last->y) m->count--;
	else if (!last->ms) last->ms = ms - r->at < 1 ? 1 : ms - r->at > LONGEST_MS ? LONGEST_MS : ms - r->at;
	return m;
}

void ogPlay(OgPlayer *p, const OgMacro macros[OG_MACROS], const OgFinger *f, OgInput *in, uint32_t ms) {
	bool asked = f->zone >= Z_M1 && f->zone <= Z_M3 && macros[f->zone - Z_M1].count;
	if (asked && (p->touch != f->since || (!p->macro && ms - f->since >= HOLD_MS))) *p = (OgPlayer){&macros[f->zone - Z_M1], f->zone, 0, ms, f->since};
	if (!p->macro) return;
	while (p->step < p->macro->count && ms - p->at >= p->macro->steps[p->step].ms) p->at += p->macro->steps[p->step++].ms;
	if (p->step == p->macro->count) {
		// At the end everything is let go for a moment, or a repeated button would look like a held one.
		if (ms - p->at >= GAP_MS) *p = (OgPlayer){.touch = p->touch};
		return;
	}
	const OgStep *s = &p->macro->steps[p->step];
	in->keys |= s->keys;
	if ((s->x || s->y) && hypotf(in->cx, in->cy) <= STICK_REST) in->cx = s->x * 155 / 8, in->cy = s->y * 155 / 8;
}

void ogMacrosSave(FILE *f, const OgMacro macros[OG_MACROS]) {
	for (int i = 0; i < OG_MACROS; i++) for (int j = 0; j < macros[i].count; j++) {
		const OgStep *s = &macros[i].steps[j];
		fprintf(f, "%d %x %d %d %u\n", i + 1, (unsigned)s->keys, s->x, s->y, s->ms);
	}
}

uint8_t ogMacrosLoad(FILE *f, OgMacro macros[OG_MACROS]) {
	int which, x, y;
	unsigned keys, ms;
	uint8_t bits = 0;
	memset(macros, 0, sizeof *macros * OG_MACROS);
	while (fscanf(f, "%1d %5x %2d %2d %5u", &which, &keys, &x, &y, &ms) == 5) {
		if (which < 1 || which > OG_MACROS || abs(x) > 8 || abs(y) > 8 || !ms || ms > LONGEST_MS) continue;
		OgMacro *m = &macros[which - 1];
		if (m->count == OG_STEPS) continue;
		m->steps[m->count++] = (OgStep){keys & MACRO_KEYS, x, y, ms};
		bits |= 1 << (which - 1);
	}
	return bits;
}

// --- Motion. The console's axes are x left, y out of the lower screen, z up, and its accelerometer reads where
// gravity pulls; the protocol wants the push against it, as Android does.

OgVec ogAccel(int x, int y, int z) { return (OgVec){x / 512.f, -z / 512.f, -y / 512.f}; }

OgVec ogTurn(OgGyro *g, int x, int y, int z, float rawPerDps, float seconds) {
	OgVec v = {-x / rawPerDps, z / rawPerDps, y / rawPerDps};
	// Resting on something: the turns are few and all alike. What is left is the sensor's own error.
	float k = fminf(seconds * 5, 1);
	g->mean.x += (v.x - g->mean.x) * k;
	g->mean.y += (v.y - g->mean.y) * k;
	g->mean.z += (v.z - g->mean.z) * k;
	float apart = fabsf(v.x - g->mean.x) + fabsf(v.y - g->mean.y) + fabsf(v.z - g->mean.z);
	float size = fabsf(g->mean.x) + fabsf(g->mean.y) + fabsf(g->mean.z);
	g->still = apart < 1.5f && size < 12 ? g->still + seconds : 0;
	if (g->still > 1) {
		g->bias.x += (g->mean.x - g->bias.x) * k;
		g->bias.y += (g->mean.y - g->bias.y) * k;
		g->bias.z += (g->mean.z - g->bias.z) * k;
	}
	return (OgVec){v.x - g->bias.x, v.y - g->bias.y, v.z - g->bias.z};
}

// The same aim as the Android app (motion/Aim.kt), with its default speed and dead zone, while L2 is held.
void ogAim(OgState *s, OgVec gyro, OgVec a) {
	const float fullTurn = 160, still = .7f, dead = .2f;
	if (s->lt < 30) return;
	float g = sqrtf(a.x * a.x + a.y * a.y + a.z * a.z);
	float around = g > 0 ? (gyro.y * a.y + gyro.z * a.z) / g : 0;
	float turn = -copysignf(fminf(fabsf(around) * 1.41f, hypotf(gyro.y, gyro.z)), around);
	float size = hypotf(turn, gyro.x);
	if (size < still) return;
	float push = fminf(size / fullTurn, 1), x = turn / size, y = gyro.x / size;
	float sx = s->rx / 32767.f, sy = s->ry / 32767.f;
	if (hypotf(sx, sy) > dead) push *= 1 - dead;
	else push = dead + (1 - dead) * push, sx = sy = 0;
	s->rx = fmaxf(fminf(sx + x * push, 1), -1) * 32767;
	s->ry = fmaxf(fminf(sy + y * push, 1), -1) * 32767;
}
