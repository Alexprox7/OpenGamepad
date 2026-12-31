#include "camera.h"
#include "gfx.h"
#include <citro2d.h>
#include <quirc.h>
#include <stdlib.h>
#include <string.h>

enum { W = 400, H = 240, TEX_W = 512, TEX_H = 256, SIZE = W * H * 2, WAIT_MS = 2000 };

static Thread thread;
static LightLock lock;
static volatile bool quit;
static volatile Result error;
static bool fresh, seen;                // seen: the texture holds a picture
static u16 *raw, *picture;              // from the camera; for the texture, with its longer rows
static C3D_Tex texture;
static struct quirc *reader;
static OgHost found[OG_HOSTS];
static int foundCount;

static void read(void) {
	static struct quirc_code code;      // too big for the stack
	static struct quirc_data data;
	uint8_t *grey = quirc_begin(reader, NULL, NULL);
	for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) *grey++ = picture[y * TEX_W + x] >> 3 & 0xFC;  // the green of RGB565
	quirc_end(reader);
	for (int i = 0; i < quirc_count(reader); i++) {
		char ips[OG_HOSTS][16];
		int port;
		quirc_extract(reader, i, &code);
		if (quirc_decode(&code, &data)) continue;
		int count = ogQr((const char *)data.payload, ips, OG_HOSTS, &port);
		if (!count) continue;
		LightLock_Lock(&lock);
		memset(found, 0, sizeof found);
		for (int j = 0; j < count; j++) memcpy(found[j].ip, ips[j], sizeof ips[j]), found[j].port = port;
		foundCount = count;
		LightLock_Unlock(&lock);
	}
}

#define TRY(call) if (R_FAILED(res = (call))) return res

/** [zoom]: the middle of a 640 x 480 picture, where the code can be read from farther away. */
static Result setUp(bool zoom, u32 *unit) {
	Result res;
	TRY(CAMU_SetSize(SELECT_OUT1, zoom ? SIZE_VGA : SIZE_CTR_TOP_LCD, CONTEXT_A));
	TRY(CAMU_SetOutputFormat(SELECT_OUT1, OUTPUT_RGB_565, CONTEXT_A));
	CAMU_SetFrameRate(SELECT_OUT1, FRAME_RATE_30);
	CAMU_SetNoiseFilter(SELECT_OUT1, true);
	CAMU_SetAutoExposure(SELECT_OUT1, true);
	CAMU_SetAutoWhiteBalance(SELECT_OUT1, true);
	TRY(CAMU_Activate(SELECT_OUT1));
	TRY(CAMU_SetTrimming(PORT_CAM1, true));
	TRY(CAMU_SetTrimmingParamsCenter(PORT_CAM1, W, H, zoom ? 640 : 400, zoom ? 480 : 240));
	TRY(CAMU_GetMaxBytes(unit, W, H));
	return CAMU_SetTransferBytes(PORT_CAM1, *unit, W, H);
}

static Result begin(Handle *done, u32 unit) {
	Result res;
	TRY(CAMU_ClearBuffer(PORT_CAM1));
	TRY(CAMU_SetReceiving(done, raw, PORT_CAM1, SIZE, unit));
	return CAMU_StartCapture(PORT_CAM1);
}

/** Pictures until [quit], or until the camera sends none. */
static Result watch(bool zoom) {
	enum { DONE, OVERRUN };             // overrun: the last picture was not taken in time, and the camera stopped
	Handle events[2] = {0};
	u32 unit = 0;
	Result res = setUp(zoom, &unit);
	if (R_SUCCEEDED(res)) res = CAMU_GetBufferErrorInterruptEvent(&events[OVERRUN], PORT_CAM1);
	if (R_SUCCEEDED(res)) res = begin(&events[DONE], unit);
	while (!quit && R_SUCCEEDED(res)) {
		s32 which = -1;
		res = svcWaitSynchronizationN(&which, events, 2, false, WAIT_MS * 1000000ll);
		if (R_FAILED(res) || which < 0 || which > OVERRUN) { if (R_SUCCEEDED(res)) res = MAKERESULT(RL_STATUS, RS_CANCELED, RM_APPLICATION, RD_TIMEOUT); break; }
		svcCloseHandle(events[DONE]);
		events[DONE] = 0;
		if (which == OVERRUN) { res = begin(&events[DONE], unit); continue; }
		LightLock_Lock(&lock);
		for (int y = 0; y < H; y++) memcpy(picture + y * TEX_W, raw + y * W, W * 2);
		fresh = true;
		LightLock_Unlock(&lock);
		res = CAMU_SetReceiving(&events[DONE], raw, PORT_CAM1, SIZE, unit);
		read();
	}
	// The camera must have finished with [raw] before anybody frees it.
	CAMU_StopCapture(PORT_CAM1);
	bool busy = false;
	for (int i = 0; i < 200 && R_SUCCEEDED(CAMU_IsBusy(&busy, PORT_CAM1)) && busy; i++) svcSleepThread(1000000);
	CAMU_ClearBuffer(PORT_CAM1);
	for (int i = 0; i < 2; i++) if (events[i]) svcCloseHandle(events[i]);
	CAMU_Activate(SELECT_NONE);
	return res;
}

static void look(void *unused) {
	(void)unused;
	Result res = watch(true);
	if (R_FAILED(res) && !quit) res = watch(false);
	if (R_FAILED(res) && !quit) error = res;
}

void cameraOpen(int priority) {
	LightLock_Init(&lock);
	quit = fresh = seen = false;
	foundCount = 0;
	raw = malloc(SIZE);
	picture = linearAlloc(TEX_W * TEX_H * 2);
	reader = quirc_new();
	if (!C3D_TexInit(&texture, TEX_W, TEX_H, GPU_RGB565)) texture.data = NULL;
	error = MAKERESULT(RL_FATAL, RS_OUTOFRESOURCE, RM_APPLICATION, RD_OUT_OF_MEMORY);
	if (raw && picture && reader && texture.data && !quirc_resize(reader, W, H) && R_SUCCEEDED(error = camInit())) {
		C3D_TexSetFilter(&texture, GPU_LINEAR, GPU_LINEAR);
		memset(picture, 0, TEX_W * TEX_H * 2);
		thread = threadCreate(look, NULL, 0x10000, priority, -2, false);
		if (!thread) camExit(), error = MAKERESULT(RL_FATAL, RS_OUTOFRESOURCE, RM_APPLICATION, RD_OUT_OF_MEMORY);
	}
}

uint32_t cameraError(void) { return R_FAILED(error) ? error : 0; }

void cameraClose(void) {
	if (thread) {
		quit = true;
		threadJoin(thread, U64_MAX);
		threadFree(thread);
		thread = NULL;
		camExit();
	}
	if (texture.data) C3D_TexDelete(&texture);
	if (picture) linearFree(picture);
	if (reader) quirc_destroy(reader);
	free(raw);
	texture.data = NULL;
	picture = raw = NULL;
	reader = NULL;
	seen = false;
	error = 0;
}

int cameraRead(OgHost hosts[OG_HOSTS]) {
	if (!thread) return 0;
	LightLock_Lock(&lock);
	memcpy(hosts, found, sizeof found);
	int count = foundCount;
	LightLock_Unlock(&lock);
	return count;
}

void cameraUpload(void) {
	if (!thread) return;
	LightLock_Lock(&lock);
	if (fresh) {
		GSPGPU_FlushDataCache(picture, TEX_W * TEX_H * 2);
		C3D_SyncDisplayTransfer((u32 *)picture, GX_BUFFER_DIM(TEX_W, TEX_H), texture.data, GX_BUFFER_DIM(TEX_W, TEX_H),
			GX_TRANSFER_FLIP_VERT(1) | GX_TRANSFER_OUT_TILED(1) | GX_TRANSFER_RAW_COPY(0) | GX_TRANSFER_IN_FORMAT(GX_TRANSFER_FMT_RGB565)
			| GX_TRANSFER_OUT_FORMAT(GX_TRANSFER_FMT_RGB565) | GX_TRANSFER_SCALING(GX_TRANSFER_SCALE_NO));
		fresh = false;
		seen = true;
	}
	LightLock_Unlock(&lock);
}

void gfxCamera(void) {
	static const Tex3DS_SubTexture PART = {W, H, 0, 1, W / (float)TEX_W, 1 - H / (float)TEX_H};
	if (seen) C2D_DrawImageAt((C2D_Image){&texture, &PART}, 0, 0, 0, NULL, 1, 1);
}
