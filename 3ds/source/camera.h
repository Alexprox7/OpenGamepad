// The outer camera, looking for the companion's QR code on a thread of its own.
#pragma once
#include "net.h"

void cameraOpen(int priority);
/** Why there is no picture, 0 while all goes well. */
uint32_t cameraError(void);
void cameraClose(void);
/** The addresses of the code, once it has been read: how many. */
int cameraRead(OgHost hosts[OG_HOSTS]);
/** The last picture goes to gfxCamera(). Before the frame begins. */
void cameraUpload(void);
