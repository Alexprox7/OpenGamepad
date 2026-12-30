// make -C 3ds test: the connection, with a companion made of two sockets in this same program.
#include "../source/net.h"
#include <arpa/inet.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <time.h>
#include <unistd.h>

static OgNet n;
static void check(bool ok, const char *what) { if (!ok) { printf("FAILED: %s\n", what); exit(1); } }
static uint32_t now(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1000 + t.tv_nsec / 1000000; }
static bool until(OgNetState s, uint32_t ms) {
	for (uint32_t start = now(); now() - start < ms; usleep(2000)) { ogNetStep(&n, now()); if (n.state == s) return true; }
	return false;
}
static int bound(int type, int *port) {
	int s = socket(AF_INET, type, 0);
	struct sockaddr_in a = {.sin_family = AF_INET, .sin_addr.s_addr = inet_addr("127.0.0.1")};
	socklen_t size = sizeof a;
	bind(s, (struct sockaddr *)&a, size);
	getsockname(s, (struct sockaddr *)&a, &size);
	*port = ntohs(a.sin_port);
	return s;
}

int main(void) {
	int port, states, door = bound(SOCK_STREAM, &port), udp = bound(SOCK_DGRAM, &states);
	listen(door, 2);
	ogNetInit(&n, 7);
	check(n.state == NET_NO_WIFI, "no address, no network");
	ogNetAddress(&n, inet_addr("127.0.0.1"), inet_addr("255.255.255.0"));
	check(n.state == NET_SEARCH, "then the search");

	// Nobody listens at the first two addresses.
	OgHost hosts[] = {{"127.0.0.2", port, "x"}, {"127.0.0.3", port, "x"}, {"127.0.0.1", port, "PC"}};
	ogNetConnect(&n, hosts, 3, true, now());
	for (uint32_t start = now(); now() - start < 1000 && !n.greeted; usleep(2000)) { ogNetStep(&n, now()); check(n.state == NET_CONNECTING, "it does not say it is lost while there are addresses to try"); }
	check(n.greeted && !strcmp(n.host.ip, "127.0.0.1"), "the third one answers");
	int phone = accept(door, NULL, NULL);
	uint8_t hello[64];
	check(recv(phone, hello, sizeof hello, 0) == 20 && hello[19] == 1, "hello, with the PlayStation controller");
	uint8_t reply[] = {13, 0, 1, 22, 0, states, states >> 8, 1, 'O', 'G', 'P', 1, 1, 8, 0, 1, 22, 2, 9, 9, 2};
	send(phone, reply, 7, 0);
	usleep(20000);
	ogNetStep(&n, now());
	check(n.state == NET_CONNECTING, "half an answer");
	send(phone, reply + 7, sizeof reply - 7, 0);
	check(until(NET_ON, 500) && n.playStation && n.player == 2, "connected, third player");
	ogNetSend(&n, &(OgState){.buttons = X_A}, &(OgPad){0}, now());
	uint8_t got[64];
	check(recv(udp, got, sizeof got, 0) == 19 && got[8] == 0x10, "A arrives");

	close(phone);
	check(until(NET_LOST, 500), "the PC closes: lost");
	check(until(NET_CONNECTING, 2500) && !strcmp(n.host.ip, "127.0.0.1"), "and called again, at the address that worked");
	ogNetStop(&n);
	check(n.state == NET_SEARCH && !n.met, "stopped");

	ogNetConnect(&n, hosts, 2, false, now());
	check(until(NET_LOST, 1000) && !n.met, "nobody anywhere: only then it gives up for a while");
	ogNetStop(&n);
	puts("ok, network");
	return 0;
}
