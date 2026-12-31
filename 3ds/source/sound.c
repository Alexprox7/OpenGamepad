#include "sound.h"
#include "core.h"
#include <3ds.h>
#include <string.h>

// csnd and not ndsp: that one needs a file many consoles do not have.
enum { RATE = 22050, LONGEST = RATE * 45 / 100, VOICES = 4, FIRST_CHANNEL = 8 };
typedef struct { float from, to; int ms; } Note;

static s16 *voice[VOICES];
static int next;
static bool ready;

void soundOpen(void) {
	ready = R_SUCCEEDED(csndInit());
	for (int i = 0; i < VOICES; i++) if (!(voice[i] = linearAlloc(LONGEST * 2))) ready = false;
}

void soundClose(void) {
	if (ready) csndExit();
	for (int i = 0; i < VOICES; i++) if (voice[i]) linearFree(voice[i]);
	ready = false;
}

static void play(const Note *n, int count) {
	if (!ready) return;
	int v = next, size = 0;
	next = (next + 1) % VOICES;
	CSND_SetPlayState(FIRST_CHANNEL + v, 0);
	csndExecCmds(true);
	for (; count--; n++) {
		int length = n->ms * RATE / 1000;
		float phase = 0;
		for (int i = 0; i < length && size < LONGEST; i++) {
			float t = i / (float)length, wave = phase < .5f ? 4 * phase - 1 : 3 - 4 * phase; // a triangle: soft, but with some edge
			float loud = (1 - t) * (1 - t) * (i < 60 ? i / 60.f : 1);
			voice[v][size++] = wave * loud * 13000;
			phase += (n->from + (n->to - n->from) * t) / RATE;
			if (phase >= 1) phase -= 1;
		}
	}
	GSPGPU_FlushDataCache(voice[v], size * 2);
	csndPlaySound(FIRST_CHANNEL + v, SOUND_ONE_SHOT | SOUND_FORMAT_16BIT, RATE, 1, 0, voice[v], NULL, size * 2);
}
#define PLAY(...) do { static const Note N[] = {__VA_ARGS__}; play(N, sizeof N / sizeof *N); } while (0)

void soundPlay(Sound s) {
	switch (s) {
		case SND_MOVE: PLAY({523, 523, 40}); break;
		case SND_TAP: PLAY({659, 784, 70}); break;
		case SND_CONNECTED: PLAY({523, 523, 90}, {784, 784, 90}, {1047, 1047, 200}); break;
		case SND_LOST: PLAY({523, 494, 140}, {330, 262, 260}); break;
	}
}

void soundKey(uint32_t key) {
	static const uint32_t KEYS[] = {K_L, K_R, K_ZL, K_ZR, K_LEFT, K_DOWN, K_UP, K_RIGHT, K_SELECT, K_START};
	static const float SCALE[] = {262, 294, 330, 392, 440, 523, 587, 659, 784, 880};  // no two of them clash
	switch (key) {
		case K_A: PLAY({330, 880, 220}); return;
		case K_B: PLAY({660, 294, 200}); return;
		case K_X: PLAY({196, 98, 90}, {131, 82, 200}); return;
		case K_Y: PLAY({523, 659, 100}, {659, 784, 100}, {784, 1047, 160}); return;
	}
	for (size_t i = 0; i < sizeof KEYS / sizeof *KEYS; i++) if (KEYS[i] == key) play(&(Note){SCALE[i], SCALE[i], 260}, 1);
}
