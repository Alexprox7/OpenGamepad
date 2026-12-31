// Short sounds made on the spot. The console's volume slider is their only setting.
#pragma once
#include <stdint.h>

typedef enum { SND_MOVE, SND_TAP, SND_CONNECTED, SND_LOST } Sound;
void soundOpen(void);
void soundClose(void);
void soundPlay(Sound s);
/** Every button has its note in the button test, and Nub's moves their own. */
void soundKey(uint32_t key);
