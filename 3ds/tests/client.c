// The app's network code on a PC, against a real companion: client <this PC's address> <mask> [name or address of the companion]
#include "../source/net.h"
#include <arpa/inet.h>
#include <stdio.h>
#include <string.h>
#include <time.h>

static uint32_t now(void) {
	struct timespec t;
	clock_gettime(CLOCK_MONOTONIC, &t);
	return t.tv_sec * 1000 + t.tv_nsec / 1000000;
}

int main(int argc, char **argv) {
	static OgNet n;
	OgNetState shown = -1;
	uint32_t start = now(), on = 0;
	if (argc < 3) return 2;
	ogNetInit(&n, 0x3D53);
	ogNetAddress(&n, inet_addr(argv[1]), inet_addr(argv[2]), start);
	while (now() - start < 9000) {
		uint32_t ms = now();
		ogNetStep(&n, ms);
		if (n.state != shown) printf("%u ms: state %d\n", ms - start, shown = n.state);
		if (n.state == NET_SEARCH && n.hostCount) {
			printf("found %s at %s:%d\n", n.hosts[0].name, n.hosts[0].ip, n.hosts[0].port);
			ogNetConnect(&n, &n.hosts[0], 1, true, ms);
		} else if (n.state == NET_SEARCH && argc > 3 && ms - start > 4500) {
			OgHost h = {.port = OG_PORT};
			snprintf(h.ip, sizeof h.ip, "%s", argv[3]);
			ogNetConnect(&n, &h, 1, true, ms);
		}
		if (n.state == NET_ON) {
			if (!on) on = ms;
			OgState s = {.buttons = (ms - on) / 300 % 2 ? X_A : 0, .rx = 12345};
			OgPad p = {.down = true, .x = (ms - on) % 1920, .y = 400};
			ogNetSend(&n, &s, &p, ms);
			ogNetMotion(&n, ms * 1000, (OgVec){0, 0, 1}, (OgVec){0, 0, 50});
			if (ms - on > 2000) {
				printf("ok: player %d, PlayStation %d, %d packets\n", n.player, n.playStation, n.seq);
				return 0;
			}
		}
		nanosleep(&(struct timespec){0, 4000000}, NULL);
	}
	printf("FAILED\n");
	return 1;
}
