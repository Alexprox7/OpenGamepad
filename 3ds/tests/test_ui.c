// make -C 3ds test: the menus, without drawing them.
#include "../source/gfx.h"
#include "../source/ui.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static char drawn[4096];
void gfxRect(float x, float y, float w, float h, uint32_t c) { (void)x, (void)y, (void)w, (void)h, (void)c; }
void gfxDisc(float x, float y, float r, uint32_t c) { (void)x, (void)y, (void)r, (void)c; }
void gfxNub(GfxSprite s, float x, float y, float sx, float sy, float d) { (void)s, (void)x, (void)y, (void)sx, (void)sy, (void)d; }
void gfxCamera(void) { }
void gfxText(float x, float y, GfxSize s, GfxAlign a, uint32_t c, float room, const char *t) {
	(void)x, (void)y, (void)s, (void)a, (void)c, (void)room;
	strncat(strncat(drawn, t, sizeof drawn - strlen(drawn) - 2), "|", 2);
}
static bool shows(const Ui *u, const char *what) { drawn[0] = 0; uiTop(u); uiBottom(u); return strstr(drawn, what); }
static void check(bool ok, const char *what) { if (!ok) { printf("FAILED: %s\n", what); exit(1); } }

int main(void) {
	for (int w = 0; w < WORDS; w++) for (int l = 0; l < LANGS; l++) check(WORD[w][l] && *WORD[w][l], "every word in every language");

	Ui u = {.net = NET_SEARCH, .battery = 60, .player = -1, .config = {.isNew = true}};
	check(uiKeys(&u, K_A) == ACT_NONE && uiKeys(&u, K_START) == ACT_EXIT, "nothing to choose yet, START leaves");
	u.hostCount = 2;
	strcpy(u.hosts[1].name, "PC-SALA");
	check(shows(&u, "PC-SALA"), "the PCs are listed");
	uiKeys(&u, K_DOWN);
	check(uiKeys(&u, K_A) == ACT_CONNECT && u.picked == 1, "chosen with the D-pad");
	check(uiTap(&u, 100, 30) == ACT_CONNECT && u.picked == 0, "or with a finger");
	check(uiTap(&u, 160, 200) == ACT_ADDRESS, "or written");
	uiTap(&u, 50, 200);
	check(u.screen == S_QR && uiMoves(&u) && shows(&u, "QR code on the PC"), "or read from the PC's screen");
	check(uiKeys(&u, K_START) == ACT_NONE && uiKeys(&u, K_B) == ACT_NONE && u.screen == S_HOME, "B goes back");
	uiTap(&u, 50, 200);
	u.net = NET_CONNECTING;
	uiNet(&u);
	check(u.screen == S_HOME, "and it closes once the call starts");
	u.net = NET_SEARCH;

	u.net = NET_ON;
	u.player = 1;
	u.host = u.hosts[1];
	uiNet(&u);
	check(u.screen == S_PLAY && shows(&u, "Player 2") && shows(&u, "PC-SALA"), "connected: the cover");
	check(uiKeys(&u, K_START | K_A | K_B) == ACT_NONE && u.screen == S_PLAY, "the buttons belong to the game");
	u.finger.zone = Z_L3;
	check(uiTap(&u, 40, 200) == ACT_NONE && u.screen == S_PLAY, "L3 too");
	u.finger.zone = Z_MENU;
	uiTap(&u, 270, 200);
	check(u.screen == S_OPTIONS, "the menu opens");
	check(uiKeys(&u, K_A) == ACT_CONTROLLER && u.config.playStation, "the first option");
	uiKeys(&u, K_UP);
	check((uiKeys(&u, K_A), u.screen == S_MACROS), "five options on a New 3DS, the last is the macros");
	uiKeys(&u, K_B);
	uiTap(&u, 150, 130);
	check(u.config.screens == SCREENS_BOTTOM, "the screens");
	uiKeys(&u, K_DOWN);
	u.config.isNew = false;
	uiKeys(&u, K_DOWN);
	uiKeys(&u, K_A);
	check(u.config.shouldersAreTriggers, "six on the others, with L and R");

	u.config = (OgConfig){.isNew = true};
	uiTap(&u, 150, 94), check(uiTap(&u, 150, 94) == ACT_CONTROLLER && u.config.motion == MOTION_SENSOR && u.config.playStation, "the sensor brings the controller that has it");
	check(uiTap(&u, 150, 22) == ACT_CONTROLLER && !u.config.playStation && u.config.motion == MOTION_OFF, "and leaves with it");

	uiTap(&u, 150, 94);
	check(u.config.motion == MOTION_AIM && shows(&u, "it moves the right stick."), "the upper screen explains the aim");
	uiTap(&u, 150, 94);
	check(shows(&u, "The game reads the gyroscope"), "and the sensor");
	uiTap(&u, 150, 22);

	uiTap(&u, 150, 165);
	check(u.screen == S_MACROS && shows(&u, "empty"), "the macros");
	check(uiTap(&u, 150, 70) == ACT_RECORD && u.screen == S_RECORD && u.picked == 1 && shows(&u, "M2|"), "one is recorded");
	check(uiKeys(&u, K_B | K_A) == ACT_NONE && u.screen == S_RECORD, "every button belongs to the recording");
	u.recording = (OgMacro){4, {{0, 0, -8, 50}, {0, 6, -6, 50}, {0, 8, 0, 50}, {K_Y, 8, 0, 80}}};
	check(shows(&u, "↓ ↘ → Y "), "it shows what was pressed");
	for (int i = 0; i < OG_STEPS; i++) u.recording.steps[i] = (OgStep){i & 1 ? 0xCFFF : 0, 0, 0, 9};
	u.recording.count = OG_STEPS;
	check(shows(&u, "…"), "as much as there is room for");
	u.recording = (OgMacro){1, {{K_L3 | K_ZL, 0, 0, 0}}};
	check(shows(&u, "L3") && shows(&u, "R3") && shows(&u, "ZL L3 "), "the buttons the console does not have are there to touch");
	check(uiTap(&u, 60, 110) == ACT_NONE && u.screen == S_RECORD, "touching them is part of the recording");
	check(uiTap(&u, 60, 200) == ACT_NONE && u.screen == S_MACROS, "cancelled");
	uiTap(&u, 150, 70);
	check(uiTap(&u, 230, 200) == ACT_SAVE && u.picked == 1 && u.screen == S_MACROS, "or saved");
	uiTap(&u, 150, 200);

	uiTap(&u, 150, 210);
	check(u.screen == S_TEST && uiMoves(&u), "the button test");
	uiKeys(&u, K_X);
	check(u.testKey == K_X && shows(&u, "X: headbutt"), "says what Nub does");
	uiTap(&u, 150, 200);
	check(u.screen == S_OPTIONS, "back only by touch");
	uiKeys(&u, K_B);
	check(u.screen == S_PLAY, "and back to the game");

	u.net = NET_LOST;
	uiNet(&u);
	check(u.screen == S_PLAY && shows(&u, "Trying again") && uiTap(&u, 100, 200) == ACT_STOP, "lost: it says so and can stop");
	u.net = NET_SEARCH;
	uiNet(&u);
	check(u.screen == S_HOME, "then the search");
	u.battery = 9;
	check(uiLowBattery(&u), "low");
	u.charging = true;
	check(!uiLowBattery(&u), "not while it charges");
	puts("ok, menus");
	return 0;
}
