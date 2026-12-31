// What the app says to the companion and what each input means: no console calls, tested on the PC (tests/).
#pragma once
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>

#define OG_PORT 47800
#define OG_DISCOVERY_PORT 47801

// The bits of libctru's KEY_*, so that the tests need no libctru.
enum {
	K_A = 1 << 0, K_B = 1 << 1, K_SELECT = 1 << 2, K_START = 1 << 3, K_RIGHT = 1 << 4, K_LEFT = 1 << 5, K_UP = 1 << 6,
	K_DOWN = 1 << 7, K_R = 1 << 8, K_L = 1 << 9, K_X = 1 << 10, K_Y = 1 << 11, K_ZL = 1 << 14, K_ZR = 1 << 15,
	K_L3 = 1 << 16, K_R3 = 1 << 17, K_GUIDE = 1 << 18, K_PAD = 1 << 19,   // not on the console: only macros have them
};
enum {
	X_UP = 1, X_DOWN = 2, X_LEFT = 4, X_RIGHT = 8, X_START = 0x10, X_BACK = 0x20, X_L3 = 0x40, X_R3 = 0x80,
	X_LB = 0x100, X_RB = 0x200, X_GUIDE = 0x400, X_A = 0x1000, X_B = 0x2000, X_X = 0x4000, X_Y = 0x8000,
};

typedef struct { uint16_t buttons; int16_t lx, ly, rx, ry; uint8_t lt, rt; } OgState;
typedef struct { bool down, click; uint16_t x, y; } OgPad;           // finger on the PlayStation touchpad
typedef struct { float x, y, z; } OgVec;
typedef enum { MOTION_OFF, MOTION_AIM, MOTION_SENSOR } OgMotionMode;
typedef enum { SCREENS_ON, SCREENS_BOTTOM, SCREENS_OFF } OgScreens;

typedef struct {
	bool isNew;          // New 3DS: C-Stick, ZL and ZR
	bool playStation;    // the controller asked for
	bool byLetter;       // A is A; otherwise the lower button is A, as on an Xbox controller
	bool shouldersAreTriggers; // L and R are L2 and R2 (consoles without ZL and ZR)
	OgMotionMode motion;
	OgScreens screens;
	uint8_t macros;      // bit 0 is M1: the ones that exist
	char host[16];       // the last one that worked
	int port;
	uint64_t id;
} OgConfig;

typedef struct {
	uint32_t keys;
	int cx, cy, sx, sy;  // Circle Pad and C-Stick, about -155..155
	bool touch;
	int tx, ty;
} OgInput;

// --- Messages. Each function writes a whole packet and returns its length.
size_t ogHello(uint8_t *out, uint16_t seq, uint64_t id, bool playStation);
size_t ogState(uint8_t *out, uint16_t seq, const OgState *s);
size_t ogMotion(uint8_t *out, uint16_t seq, uint32_t us, OgVec accelG, OgVec gyroDps);
size_t ogTouch(uint8_t *out, uint16_t seq, const OgPad *p);

typedef struct { uint8_t type; const uint8_t *data; size_t size; } OgMessage;
/** One message from the companion at the start of [buf]: its length, 0 when it is not all here yet, -1 when it is not one. */
int ogRead(const uint8_t *buf, size_t n, OgMessage *m);
/** The answer to OGP-DISCOVER. */
bool ogHere(const char *buf, size_t n, int *port, char *name, size_t nameSize);

/** The text of the companion's QR code, opengamepad://connect?c=<address>_<address>_<port>: how many addresses, 0 when it is another code. */
int ogQr(const char *text, char ips[][16], int max, int *port);

// --- The lower screen while playing.
typedef enum { Z_NONE, Z_L2, Z_R2, Z_L3, Z_R3, Z_GUIDE, Z_MENU, Z_STICK, Z_PAD, Z_M1, Z_M2, Z_M3 } OgZone;
typedef struct { OgZone zone; int x, y, w, h; } OgBox;
const OgBox *ogBoxes(const OgConfig *c, int *count);
/** Every box but those of the macros that do not exist. */
bool ogShown(const OgConfig *c, OgZone zone);

typedef struct {
	OgZone zone;         // taken when the finger lands, kept until it leaves
	int x0, y0, x, y;
	uint32_t since, clickUntil;
	float rx, ry;        // right stick asked by the finger, -1..1
} OgFinger;
void ogFinger(OgFinger *f, const OgConfig *c, const OgInput *in, uint32_t ms);

void ogMap(const OgConfig *c, const OgInput *in, const OgFinger *f, OgState *out);
/** [click]: pressed by a macro. */
void ogTouchpad(const OgConfig *c, const OgFinger *f, bool click, uint32_t ms, OgPad *out);

// --- START + SELECT, which belongs to the app while playing: each of the two reaches the game only when the other does not follow.
typedef struct { uint32_t alone, since, tapped, until; bool both, sent; } OgCombo;
bool ogCombo(OgCombo *k, OgInput *in, uint32_t ms);

// --- Backlights
typedef struct { bool dark; uint32_t since; } OgLight;
/** What to light: bit 0 the upper screen, bit 1 the lower one. [say]: something the player must see. */
int ogLight(OgLight *l, const OgConfig *c, bool playing, bool touch, bool combo, bool say, uint32_t ms);

// --- Macros: buttons and Circle Pad with their times, played at a tap on M1, M2 or M3, again and again if the finger stays.
#define OG_MACROS 3
#define OG_STEPS 96
typedef struct { uint32_t keys; int8_t x, y; uint16_t ms; } OgStep;    // x and y are eighths of the way
typedef struct { int count; OgStep steps[OG_STEPS]; } OgMacro;
typedef struct { OgMacro made; int cx, cy; uint32_t at; bool ready; } OgRecorder;   // ready: everything was let go once
/** While recording, the buttons the console does not have, and what the finger presses of them. */
const OgBox *ogExtras(const OgConfig *c, int *count);
uint32_t ogExtra(const OgConfig *c, const OgInput *in);
uint32_t ogZoneKey(OgZone zone);
void ogRecord(OgRecorder *r, const OgInput *in, uint32_t ms);
/** The recording without the wait at its end; empty when nothing was pressed. */
const OgMacro *ogRecorded(OgRecorder *r, uint32_t ms);
typedef struct { const OgMacro *macro; OgZone zone; int step; uint32_t at, touch; } OgPlayer;      // touch: when the finger that started it landed
void ogPlay(OgPlayer *p, const OgMacro macros[OG_MACROS], const OgFinger *f, OgInput *in, uint32_t ms);
void ogMacrosSave(FILE *f, const OgMacro macros[OG_MACROS]);
/** Refuses what the console could not have written. Returns the bits for [OgConfig.macros]. */
uint8_t ogMacrosLoad(FILE *f, OgMacro macros[OG_MACROS]);

// --- Motion, in the axes of the protocol: x right, y to the top edge, z out of the lower screen.
typedef struct { OgVec bias, mean; float still; } OgGyro;
OgVec ogAccel(int x, int y, int z);
OgVec ogTurn(OgGyro *g, int x, int y, int z, float rawPerDps, float seconds);
/** Turns the console to a right stick, added to the one in [s]. */
void ogAim(OgState *s, OgVec gyroDps, OgVec accelG);
