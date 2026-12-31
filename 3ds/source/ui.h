// The two screens: what they show and what a touch does. Draws only through gfx.h.
#pragma once
#include "lang.h"
#include "net.h"

typedef enum { S_HOME, S_PLAY, S_OPTIONS, S_TEST, S_QR, S_MACROS, S_RECORD } Screen;
typedef enum { ACT_NONE, ACT_CONNECT, ACT_ADDRESS, ACT_STOP, ACT_CHANGED, ACT_CONTROLLER, ACT_RECORD, ACT_SAVE, ACT_EXIT } Action;

typedef struct {
	Lang lang;
	Screen screen;
	int row;                 // chosen with the D-pad, on the home and in the options
	int battery;             // 0-100
	bool charging;
	OgConfig config;
	// a copy of what the network says
	OgNetState net;
	OgHost hosts[OG_HOSTS];
	int hostCount;
	OgHost host;
	int player;
	bool playStation;
	// the finger and the controls, as they are now
	OgFinger finger;
	OgInput input;
	// button test
	uint32_t testKey, testAt, ms;
	uint32_t cameraError;
	OgMacro macros[OG_MACROS], recording;
	int picked;              // for ACT_CONNECT, ACT_RECORD and ACT_SAVE
} Ui;

void uiTop(const Ui *u);
void uiBottom(const Ui *u);
/** Something moves by itself: draw every frame. */
bool uiMoves(const Ui *u);
/** The network changed: goes to the right screen. */
void uiNet(Ui *u);
Action uiTap(Ui *u, int x, int y);
Action uiKeys(Ui *u, uint32_t down);
bool uiLowBattery(const Ui *u);
