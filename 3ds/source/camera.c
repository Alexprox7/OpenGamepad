#include "camera.h"
#include "gfx.h"
#include <citro2d.h>
#include <quirc.h>
#include <stdlib.h>
#include <string.h>

// The middle of a 640 x 480 picture: as a zoom, the code can be read from farther away.
enum { W = 400, H = 240, TEX_W = 512, TEX_H = 256, SIZE = W * H * 2, WAIT_MS = 300 };

static Thread thread;
static LightLock lock;
static volatile bool quit;
static bool fresh, seen;                // seen: the texture holds a picture
static u16 *raw, *picture;              // from the camera; for the texture, with its longer rows
static C3D_Tex texture;
static struct quirc *reader;
static OgHost found[OG_HOSTS];
static int foundCount;

static bool take(u32 unit) {
	Handle done = 0;
	CAMU_ClearBuffer(PORT_CAM1);
	bool ok = R_SUCCEEDED(CAMU_SetReceiving(&done, raw, PORT_CAM1, SIZE, unit)) && R_SUCCEEDED(CAMU_StartCapture(PORT_CAM1))
		&& svcWaitSynchronization(done, WAIT_MS * 1000000ll) == 0;
	CAMU_StopCapture(PORT_CAM1);
	if (done) svcCloseHandle(done);
	return ok;
}

static void read(void) {
	static struct quirc_code code;      // too big for the stack
	static struct quirc_data data;
	uint8_t *grey = quirc_begin(reader, NULL, NULL);
	for (int i = 0; i < W * H; i++) grey[i] = raw[i] >> 3 & 0xFC;  // the green of RGB565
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

static void look(void *unit) {
	while (!quit) {
		if (!take((u32)unit)) { svcSleepThread(20000000); continue; }
		LightLock_Lock(&lock);
		for (int y = 0; y < H; y++) memcpy(picture + y * TEX_W, raw + y * W, W * 2);
		fresh = true;
		LightLock_Unlock(&lock);
		read();
	}
}

bool cameraOpen(int priority) {
	u32 unit;
	LightLock_Init(&lock);
	quit = fresh = seen = false;
	foundCount = 0;
	raw = malloc(SIZE);
	picture = linearAlloc(TEX_W * TEX_H * 2);
	reader = quirc_new();
	bool texOk = C3D_TexInit(&texture, TEX_W, TEX_H, GPU_RGB565), camOk = R_SUCCEEDED(camInit());
	if (texOk) C3D_TexSetFilter(&texture, GPU_LINEAR, GPU_LINEAR);
	else texture.data = NULL;
	if (texOk && camOk && raw && picture && reader && !quirc_resize(reader, W, H)
		&& R_SUCCEEDED(CAMU_SetSize(SELECT_OUT1, SIZE_VGA, CONTEXT_A)) && R_SUCCEEDED(CAMU_SetOutputFormat(SELECT_OUT1, OUTPUT_RGB_565, CONTEXT_A))
		&& R_SUCCEEDED(CAMU_SetTrimming(PORT_CAM1, true)) && R_SUCCEEDED(CAMU_SetTrimmingParamsCenter(PORT_CAM1, W, H, 640, 480))
		&& R_SUCCEEDED(CAMU_GetMaxBytes(&unit, W, H)) && R_SUCCEEDED(CAMU_SetTransferBytes(PORT_CAM1, unit, W, H))) {
		CAMU_SetFrameRate(SELECT_OUT1, FRAME_RATE_30);
		CAMU_SetNoiseFilter(SELECT_OUT1, true);
		CAMU_SetAutoExposure(SELECT_OUT1, true);
		CAMU_SetAutoWhiteBalance(SELECT_OUT1, true);
		memset(picture, 0, TEX_W * TEX_H * 2);
		if (R_SUCCEEDED(CAMU_Activate(SELECT_OUT1))) thread = threadCreate(look, (void *)unit, 0x10000, priority, -2, false);
	}
	if (thread) return true;
	if (camOk) camExit();
	cameraClose();
	return false;
}

void cameraClose(void) {
	if (thread) {
		quit = true;
		threadJoin(thread, U64_MAX);
		threadFree(thread);
		thread = NULL;
		CAMU_Activate(SELECT_NONE);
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
