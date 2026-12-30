// make -C 3ds test: test_qr <640 x 480 picture, .pgm>: reads a crooked, blurred code from the part of the picture the console looks at.
#include "../source/core.h"
#include <quirc.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static void check(bool ok, const char *what) { if (!ok) { printf("FAILED: %s\n", what); exit(1); } }

int main(int argc, char **argv) {
	static uint8_t whole[480][640];
	static struct quirc_code code;
	static struct quirc_data data;
	int w = 0, h = 0, port = 0;
	char ips[4][16];
	FILE *f = argc > 1 ? fopen(argv[1], "rb") : NULL;
	check(f && fscanf(f, "P5 %d %d 255", &w, &h) == 2 && fgetc(f) == '\n' && w == 640 && h == 480 && fread(whole, sizeof whole, 1, f) == 1, "the picture");
	fclose(f);
	struct quirc *q = quirc_new();
	check(q && !quirc_resize(q, 400, 240), "memory");
	uint8_t *grey = quirc_begin(q, NULL, NULL);
	for (int y = 0; y < 240; y++) memcpy(grey + y * 400, whole[y + 120] + 120, 400);
	quirc_end(q);
	check(quirc_count(q) == 1, "one code");
	quirc_extract(q, 0, &code);
	check(!quirc_decode(&code, &data), "read");
	check(ogQr((const char *)data.payload, ips, 4, &port) == 2 && !strcmp(ips[1], "127.0.0.1") && port == 47800, "both addresses");
	quirc_destroy(q);
	puts("ok, QR code");
	return 0;
}
