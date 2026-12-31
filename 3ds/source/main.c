// OpenGamepad for Nintendo 3DS: the console as a controller of the OpenGamepad companion.
// One thread reads the controls and talks to the PC every 4 ms; this one draws, and only when something changes.
#include "camera.h"
#include "gfx.h"
#include "gfx_3ds.h"
#include "ui.h"
#include <3ds.h>
#include <arpa/inet.h>
#include <malloc.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>

#define FOLDER "sdmc:/3ds/OpenGamepad"
enum { STEP_MS = 4, AWAKE_MS = 8000, SOC_SIZE = 0x100000 };

typedef enum { DO_NOTHING, DO_CONNECT, DO_STOP, DO_AGAIN } Order;

// Everything the two threads share, under the lock.
static struct {
	LightLock lock;
	bool quit, playing, suspended, dark;    // playing: the controls go to the PC
	Order order;
	OgHost calls[OG_HOSTS];
	int callCount;
	OgConfig config;
	OgNet net;                               // written by the pad thread
	OgFinger finger;
	OgInput input;
	uint32_t down;
	bool tapped, woken;
	int tapX, tapY;
} shared;

static uint32_t now(void) { return osGetTime(); }

// --- Pad thread

static void readInput(OgInput *in) {
	hidScanInput();
	circlePosition c, s = {0, 0};
	touchPosition t;
	hidCircleRead(&c);
	if (shared.config.isNew) hidCstickRead(&s);
	hidTouchRead(&t);
	u32 keys = hidKeysHeld();
	*in = (OgInput){.keys = keys, .cx = c.dx, .cy = c.dy, .sx = s.dx, .sy = s.dy, .touch = keys & KEY_TOUCH, .tx = t.px, .ty = t.py};
}

static void obey(uint32_t ms) {
	switch (shared.order) {
		case DO_CONNECT: ogNetConnect(&shared.net, shared.calls, shared.callCount, shared.config.playStation, ms); break;
		case DO_STOP: ogNetStop(&shared.net); break;
		case DO_AGAIN: ogNetAgain(&shared.net, ms); break;
		case DO_NOTHING: break;
	}
	shared.order = DO_NOTHING;
}

static void padThread(void *unused) {
	(void)unused;
	OgGyro gyro = {0};
	OgVec turn = {0}, pull = {0};
	float rawPerDps = 14.375f;
	OgMotionMode sensors = MOTION_OFF;
	bool touched = false, ignored = false;
	uint32_t addressAt = 0, step = 0, keys = 0;
	HIDUSER_GetGyroscopeRawToDpsCoefficient(&rawPerDps);

	while (true) {
		uint32_t ms = now();
		LightLock_Lock(&shared.lock);
		if (shared.quit) { LightLock_Unlock(&shared.lock); break; }
		if (ms - addressAt >= 1000 || shared.order == DO_AGAIN) {
			struct in_addr ip = {0}, mask = {0}, all;
			u32 wifi = 0;
			addressAt = ms;
			if (R_FAILED(ACU_GetWifiStatus(&wifi)) || !wifi || SOCU_GetIPInfo(&ip, &mask, &all)) ip.s_addr = 0;
			ogNetAddress(&shared.net, ip.s_addr, mask.s_addr);
		}
		obey(ms);
		ogNetStep(&shared.net, ms);

		if (sensors != shared.config.motion) {
			if (!sensors) HIDUSER_EnableAccelerometer(), HIDUSER_EnableGyroscope();
			if (!shared.config.motion) HIDUSER_DisableAccelerometer(), HIDUSER_DisableGyroscope();
			sensors = shared.config.motion;
		}

		OgInput in;
		readInput(&in);
		// With the screens off the first touch only turns them on.
		if (in.touch && !touched && shared.dark) shared.woken = ignored = true;
		touched = in.touch;
		if (!touched) ignored = false;
		if (ignored) in.touch = false;
		if (shared.suspended) in = (OgInput){0};

		bool landed = in.touch && shared.finger.zone == Z_NONE && !shared.input.touch;
		ogFinger(&shared.finger, &shared.config, &in, ms);
		if (landed) shared.tapped = true, shared.tapX = in.tx, shared.tapY = in.ty;
		shared.down |= in.keys & ~keys;
		keys = in.keys;
		shared.input = in;

		OgState state = {0};
		OgPad pad = {0};
		if (shared.playing && !shared.suspended) {
			ogMap(&shared.config, &in, &shared.finger, &state);
			if (shared.config.playStation && shared.config.isNew) ogTouchpad(&shared.finger, ms, &pad);
		}
		if (sensors && ++step % 2) {
			accelVector a;
			angularRate g;
			hidAccelRead(&a);
			hidGyroRead(&g);
			pull = ogAccel(a.x, a.y, a.z);
			turn = ogTurn(&gyro, g.x, g.y, g.z, rawPerDps, STEP_MS * 2 / 1000.f);
			if (sensors == MOTION_SENSOR && shared.playing && !shared.suspended)
				ogNetMotion(&shared.net, svcGetSystemTick() / CPU_TICKS_PER_USEC, pull, turn);
		}
		if (sensors == MOTION_AIM && shared.playing && !shared.suspended) ogAim(&state, turn, pull);
		ogNetSend(&shared.net, &state, &pad, ms);
		LightLock_Unlock(&shared.lock);
		svcSleepThread(STEP_MS * 1000000ll);
	}
	if (sensors) HIDUSER_DisableAccelerometer(), HIDUSER_DisableGyroscope();
	ogNetStop(&shared.net);
}

// --- Settings, one "name value" for each line

static int language = -1;                // written by hand in the file, for consoles that do not have it
static const char *const LANGUAGE[LANGS] = {"en", "it", "es", "pt", "fr", "zh-Hans", "zh-Hant", "ja"};

static OgConfig loadConfig(char *hostName, size_t size) {
	OgConfig c = {.port = OG_PORT};
	char name[24], value[40];
	FILE *f = fopen(FOLDER "/settings.txt", "r");
	while (f && fscanf(f, "%23s %39[^\n]", name, value) == 2) {
		int n = atoi(value);
		if (!strcmp(name, "playstation")) c.playStation = n == 1;
		else if (!strcmp(name, "letters")) c.byLetter = n == 1;
		else if (!strcmp(name, "shoulders")) c.shouldersAreTriggers = n == 1;
		else if (!strcmp(name, "motion")) c.motion = n > 0 && n < 3 ? n : 0;
		else if (!strcmp(name, "screens")) c.screens = n > 0 && n < 3 ? n : 0;
		else if (!strcmp(name, "language")) { for (int i = 0; i < LANGS; i++) if (!strcmp(value, LANGUAGE[i])) language = i; }
		else if (!strcmp(name, "host")) snprintf(c.host, sizeof c.host, "%.15s", value);
		else if (!strcmp(name, "name")) snprintf(hostName, size, "%.31s", value);
		else if (!strcmp(name, "id")) c.id = strtoull(value, NULL, 16);
	}
	if (f) fclose(f);
	if (!c.id) c.id = svcGetSystemTick() * 0x9E3779B97F4A7C15ull ^ osGetTime();
	APT_CheckNew3DS(&c.isNew);
	return c;
}

static void saveConfig(const OgConfig *c, const char *hostName) {
	mkdir("sdmc:/3ds", 0777);
	mkdir(FOLDER, 0777);
	FILE *f = fopen(FOLDER "/settings.txt", "w");
	if (!f) return;
	fprintf(f, "id %016llX\nplaystation %d\nletters %d\nshoulders %d\nmotion %d\nscreens %d\n", (unsigned long long)c->id, c->playStation, c->byLetter,
		c->shouldersAreTriggers, c->motion, c->screens);
	if (language >= 0) fprintf(f, "language %s\n", LANGUAGE[language]);
	if (c->host[0]) fprintf(f, "host %s\n", c->host);
	if (hostName[0]) fprintf(f, "name %s\n", hostName);
	fclose(f);
}

// --- Backlights

static int lit = 3;    // bit 0 upper, bit 1 lower
static void light(int want) {
	if (want == lit || R_FAILED(gspLcdInit())) return;
	for (int i = 0; i < 2; i++) {
		u32 screen = i ? GSPLCD_SCREEN_BOTTOM : GSPLCD_SCREEN_TOP;
		if ((want ^ lit) >> i & 1) (want >> i & 1 ? GSPLCD_PowerOnBacklight : GSPLCD_PowerOffBacklight)(screen);
	}
	gspLcdExit();
	lit = want;
}

static bool justBack;
static enum { CAMERA_OFF, CAMERA_ON, CAMERA_FAILED } camera;
static void onApt(APT_HookType what, void *unused) {
	(void)unused;
	bool away = what == APTHOOK_ONSUSPEND || what == APTHOOK_ONSLEEP;
	if (away || what == APTHOOK_ONEXIT) { // the HOME Menu needs its screens, and the camera
		light(3);
		cameraClose();
		camera = CAMERA_OFF;
	}
	LightLock_Lock(&shared.lock);
	if (what != APTHOOK_ONEXIT) shared.suspended = away;
	if (what == APTHOOK_ONWAKEUP) shared.order = DO_AGAIN;
	LightLock_Unlock(&shared.lock);
	if (!away) justBack = true;
}

// --- The rest

static Lang systemLanguage(void) {
	u8 l = CFG_LANGUAGE_EN;
	CFGU_GetSystemLanguage(&l);
	switch (l) {
		case CFG_LANGUAGE_IT: return IT;
		case CFG_LANGUAGE_ES: return ES;
		case CFG_LANGUAGE_PT: return PT;
		case CFG_LANGUAGE_FR: return FR;
		case CFG_LANGUAGE_ZH: return SC;
		case CFG_LANGUAGE_TW: return TC;
		case CFG_LANGUAGE_JP: return JA;
		default: return EN;
	}
}

static void readBattery(Ui *u) {
	u8 level = 0, charging = 0;
	PTMU_GetBatteryChargeState(&charging);
	u->charging = charging;
	if (R_SUCCEEDED(MCUHWC_GetBatteryLevel(&level))) u->battery = level > 100 ? 100 : level;
	else if (R_SUCCEEDED(PTMU_GetBatteryLevel(&level))) u->battery = level * 20; // 0-5
}

static bool askAddress(char *ip) {
	SwkbdState k;
	char text[16];
	struct in_addr ok;
	swkbdInit(&k, SWKBD_TYPE_NUMPAD, 2, 15);
	swkbdSetNumpadKeys(&k, L'.', 0);
	swkbdSetInitialText(&k, ip);
	swkbdSetHintText(&k, "192.168.1.20");
	swkbdSetValidation(&k, SWKBD_NOTEMPTY_NOTBLANK, 0, 0);
	if (swkbdInputText(&k, text, sizeof text) != SWKBD_BUTTON_CONFIRM || !inet_aton(text, &ok)) return false;
	strcpy(ip, text);
	return true;
}

static void connectTo(const OgHost *h, int count) {
	LightLock_Lock(&shared.lock);
	memcpy(shared.calls, h, count * sizeof *h);
	shared.callCount = count;
	shared.order = DO_CONNECT;
	LightLock_Unlock(&shared.lock);
}

int main(void) {
	static Ui u, shown;
	static u32 *socMemory;
	char hostName[32] = "";
	gfxInitDefault();
	romfsInit();
	cfguInit();
	acInit();
	ptmuInit();
	mcuHwcInit();
	C3D_Init(C3D_DEFAULT_CMDBUF_SIZE);
	C2D_Init(C2D_DEFAULT_MAX_OBJECTS);
	C2D_Prepare();
	C3D_RenderTarget *top = C2D_CreateScreenTarget(GFX_TOP, GFX_LEFT), *bottom = C2D_CreateScreenTarget(GFX_BOTTOM, GFX_LEFT);

	u.config = loadConfig(hostName, sizeof hostName);
	u.lang = language < 0 ? systemLanguage() : language;
	u.player = -1;
	socMemory = memalign(0x1000, SOC_SIZE);
	bool ready = gfxLoad(u.lang) && socMemory && R_SUCCEEDED(socInit(socMemory, SOC_SIZE));

	LightLock_Init(&shared.lock);
	shared.config = u.config;
	ogNetInit(&shared.net, u.config.id);
	aptHookCookie cookie;
	aptHook(&cookie, onApt, NULL);
	s32 priority = 0x30;
	svcGetThreadPriority(&priority, CUR_THREAD_HANDLE);
	Thread pad = ready ? threadCreate(padThread, NULL, 0x8000, priority - 1, -2, false) : NULL;

	if (!pad) {
		errorConf e;
		errorInit(&e, ERROR_TEXT, CFG_LANGUAGE_EN);
		errorText(&e, "OpenGamepad could not start: its files or the network service are missing.");
		errorDisp(&e);
	}

	bool alone = true, drawn = false;       // alone: the PC used last time is called as soon as it answers
	uint32_t batteryAt = 0, touchedAt = now(), alertAt = 0;
	bool alert = false;
	while (pad && aptMainLoop()) {
		u.ms = now();
		if (!batteryAt || u.ms - batteryAt > 5000) readBattery(&u), batteryAt = u.ms;

		LightLock_Lock(&shared.lock);
		const OgNet *n = &shared.net;
		u.net = n->state;
		memcpy(u.hosts, n->hosts, sizeof u.hosts);
		u.hostCount = n->hostCount;
		u.host = n->host;
		u.player = n->player;
		u.playStation = n->playStation;
		u.finger = shared.finger;
		u.input = shared.input;
		uint32_t down = shared.down;
		bool tapped = shared.tapped, woken = shared.woken, touching = shared.input.touch;
		int x = shared.tapX, y = shared.tapY;
		shared.down = 0;
		shared.tapped = shared.woken = false;
		LightLock_Unlock(&shared.lock);

		uiNet(&u);
		if (alone && u.net == NET_SEARCH) for (int i = 0; i < u.hostCount; i++)
			if (!strcmp(u.hosts[i].ip, u.config.host) || (hostName[0] && !strcmp(u.hosts[i].name, hostName))) { connectTo(&u.hosts[i], 1); alone = false; break; }
		if (u.net == NET_ON && strcmp(u.config.host, u.host.ip)) {
			snprintf(u.config.host, sizeof u.config.host, "%s", u.host.ip);
			snprintf(hostName, sizeof hostName, "%s", u.host.name);
			saveConfig(&u.config, hostName);
		}

		Action act = tapped ? uiTap(&u, x, y) : ACT_NONE;
		if (act == ACT_NONE) act = uiKeys(&u, down);
		switch (act) {
			case ACT_CONNECT: connectTo(&u.hosts[u.picked], 1); break;
			case ACT_ADDRESS: {
				OgHost h = {.port = OG_PORT};
				snprintf(h.ip, sizeof h.ip, "%s", u.config.host);
				if (askAddress(h.ip)) connectTo(&h, 1);
				drawn = false;
				break;
			}
			case ACT_STOP:
				alone = false;
				LightLock_Lock(&shared.lock);
				shared.order = DO_STOP;
				LightLock_Unlock(&shared.lock);
				break;
			case ACT_CONTROLLER: case ACT_CHANGED: saveConfig(&u.config, hostName); break;
			case ACT_NONE: case ACT_EXIT: break;
		}
		if (act == ACT_EXIT) break;

		if (u.screen == S_QR) {
			OgHost read[OG_HOSTS];
			alone = false;
			if (camera == CAMERA_OFF) camera = cameraOpen(priority + 1) ? CAMERA_ON : CAMERA_FAILED;
			int count = cameraRead(read);
			if (count) {
				for (int i = 0; i < count; i++) for (int j = 0; j < u.hostCount; j++)
					if (!strcmp(read[i].ip, u.hosts[j].ip)) read[i] = u.hosts[j];
				connectTo(read, count);
				u.screen = S_HOME;
			}
		}
		if (u.screen != S_QR && camera) cameraClose(), camera = CAMERA_OFF;
		u.noCamera = camera == CAMERA_FAILED;

		// The screens: off only while playing, and back by themselves when there is something to say.
		bool trouble = u.net == NET_LOST || uiLowBattery(&u);
		if (trouble && !alert) alertAt = u.ms;
		alert = trouble;
		if (touching || woken || u.screen != S_PLAY) touchedAt = u.ms;
		bool awake = u.ms - touchedAt < AWAKE_MS, say = alert && (u.net == NET_LOST || u.ms - alertAt < AWAKE_MS);
		OgScreens s = u.screen == S_PLAY ? u.config.screens : SCREENS_ON;
		int want = s == SCREENS_ON ? 3 : s == SCREENS_BOTTOM ? 2 | say : awake ? 3 : say;
		if (justBack) justBack = false, drawn = false;
		light(want);

		LightLock_Lock(&shared.lock);
		shared.config = u.config;
		shared.playing = u.screen == S_PLAY && u.net == NET_ON;
		shared.dark = !(lit & 2);
		if (act == ACT_CONTROLLER && u.net == NET_ON) shared.calls[0] = u.host, shared.callCount = 1, shared.order = DO_CONNECT;
		LightLock_Unlock(&shared.lock);

		// What the eye cannot see is not a change.
		Ui next = u;
		if (!uiMoves(&u)) next.ms = 0, next.input = (OgInput){0}, next.finger = (OgFinger){.zone = u.finger.zone, .rx = u.finger.rx, .ry = u.finger.ry};
		if (!lit || (drawn && !memcmp(&next, &shown, sizeof next))) { gspWaitForVBlank(); continue; }
		memcpy(&shown, &next, sizeof next);
		drawn = true;
		cameraUpload();
		C3D_FrameBegin(C3D_FRAME_SYNCDRAW);
		gfxFrame();
		C2D_TargetClear(top, SKY);
		C2D_SceneBegin(top);
		uiTop(&u);
		C2D_TargetClear(bottom, SKY);
		C2D_SceneBegin(bottom);
		uiBottom(&u);
		C3D_FrameEnd(0);
	}

	light(3);
	cameraClose();
	if (pad) {
		LightLock_Lock(&shared.lock);
		shared.quit = true;
		LightLock_Unlock(&shared.lock);
		threadJoin(pad, U64_MAX);
		threadFree(pad);
	}
	aptUnhook(&cookie);
	if (ready) socExit();
	free(socMemory);
	gfxFree();
	C2D_Fini();
	C3D_Fini();
	mcuHwcExit();
	ptmuExit();
	acExit();
	cfguExit();
	romfsExit();
	gfxExit();
	return 0;
}
