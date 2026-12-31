#include "net.h"
#include <arpa/inet.h>
#include <errno.h>
#include <fcntl.h>
#include <netinet/in.h>
#include <poll.h>
#include <stdio.h>
#include <string.h>
#include <sys/socket.h>
#include <unistd.h>

enum { CALL_MS = 4000, CALL_AGAIN_MS = 2500, ONE_OF_MANY_MS = 1500, RETRY_MS = 1500, ASK_MS = 1000, SOONEST_MS = 1000, SWEEP_AFTER_MS = 2500, REPEAT_MS = 200 };

static int openSocket(int type) {
	int s = socket(AF_INET, type, 0);
	if (s >= 0) fcntl(s, F_SETFL, fcntl(s, F_GETFL, 0) | O_NONBLOCK);
	return s;
}
static void shut(int *s) { if (*s >= 0) close(*s); *s = -1; }
static struct sockaddr_in to(uint32_t ip, int port) {
	return (struct sockaddr_in){.sin_family = AF_INET, .sin_port = htons(port), .sin_addr.s_addr = ip};
}
static bool wouldWait(void) { return errno == EAGAIN || errno == EWOULDBLOCK || errno == EINPROGRESS; }

static void hangUp(OgNet *n) {
	shut(&n->tcp);
	shut(&n->udp);
	n->greeted = n->marker = false;
	n->udpPort = 0;
	n->inSize = 0;
	n->player = -1;
}

static void search(OgNet *n) {
	hangUp(n);
	shut(&n->find);
	n->state = n->ip ? NET_SEARCH : NET_NO_WIFI;
	n->hostCount = 0;
	n->asked = n->since = 0;
	n->sweep = 0;
	n->met = false;
}

void ogNetInit(OgNet *n, uint64_t id) {
	memset(n, 0, sizeof *n);
	n->find = n->tcp = n->udp = -1;
	n->id = id;
	search(n);
}

static void call(OgNet *n, uint32_t ms);
static void lost(OgNet *n, uint32_t ms);
void ogNetAddress(OgNet *n, uint32_t ip, uint32_t mask, uint32_t ms) {
	if (n->ip == ip && n->mask == mask) return;
	n->ip = ip;
	n->mask = mask;
	// A PC that was being used is called again as soon as the network is back.
	if (n->state == NET_ON || n->state == NET_CONNECTING || n->state == NET_LOST) {
		lost(n, ms);
		n->next = 0;
		n->retryAt = ms;
	} else search(n);
}

static void lost(OgNet *n, uint32_t ms) {
	hangUp(n);
	shut(&n->find);
	n->hostCount = 0;
	n->sweep = 0;
	if (!n->met && n->ip && n->next < n->callCount) { call(n, ms); return; }
	n->state = NET_LOST;
	n->next = 0;
	n->retryAt = ms + RETRY_MS;
}

static void call(OgNet *n, uint32_t ms) {
	hangUp(n);
	shut(&n->find);
	if (!n->ip) { lost(n, ms); return; }
	if (!n->met) n->host = n->calls[n->next++];
	n->tcp = openSocket(SOCK_STREAM);
	struct sockaddr_in a = to(inet_addr(n->host.ip), n->host.port);
	n->since = ms;
	if (n->tcp < 0 || (connect(n->tcp, (struct sockaddr *)&a, sizeof a) < 0 && !wouldWait())) lost(n, ms);
	else n->state = NET_CONNECTING;
}

void ogNetConnect(OgNet *n, const OgHost *hosts, int count, bool playStation, uint32_t ms) {
	memcpy(n->calls, hosts, count * sizeof *hosts);
	n->callCount = count;
	n->next = 0;
	n->met = false;
	n->wantPlayStation = playStation;
	call(n, ms);
}

void ogNetStop(OgNet *n) { search(n); }
void ogNetAgain(OgNet *n, uint32_t ms) {
	if (n->state == NET_ON || n->state == NET_CONNECTING || n->state == NET_LOST) { n->next = 0; call(n, ms); }
	else search(n);
}

// --- Search: a broadcast every second, then the addresses one by one, for networks that drop broadcasts.
static void look(OgNet *n, uint32_t ms) {
	static const char ASK[] = "OGP-DISCOVER";
	if (n->find < 0) {
		n->find = openSocket(SOCK_DGRAM);
		if (n->find < 0) return;
		int yes = 1;
		setsockopt(n->find, SOL_SOCKET, SO_BROADCAST, &yes, sizeof yes);
		struct sockaddr_in any = to(0, 0);
		bind(n->find, (struct sockaddr *)&any, sizeof any);
		n->since = ms;
		n->asked = ms - ASK_MS;
	}
	if (ms - n->asked >= ASK_MS) {
		n->asked = ms;
		struct sockaddr_in all = to(n->ip | ~n->mask, OG_DISCOVERY_PORT);
		sendto(n->find, ASK, sizeof ASK - 1, 0, (struct sockaddr *)&all, sizeof all);
	} else if (!n->hostCount && ms - n->since > SWEEP_AFTER_MS && n->sweep < 254) {
		uint32_t next = htonl((ntohl(n->ip) & 0xFFFFFF00u) | ++n->sweep);
		struct sockaddr_in one = to(next, OG_DISCOVERY_PORT);
		if (next != n->ip) sendto(n->find, ASK, sizeof ASK - 1, 0, (struct sockaddr *)&one, sizeof one);
	}
	char buf[96];
	struct sockaddr_in from;
	socklen_t size = sizeof from;
	ssize_t got = recvfrom(n->find, buf, sizeof buf, 0, (struct sockaddr *)&from, &size);
	OgHost h;
	if (got <= 0 || n->hostCount == OG_HOSTS || !ogHere(buf, got, &h.port, h.name, sizeof h.name)) return;
	snprintf(h.ip, sizeof h.ip, "%s", inet_ntoa(from.sin_addr));
	for (int i = 0; i < n->hostCount; i++) if (!strcmp(n->hosts[i].ip, h.ip)) return;
	n->hosts[n->hostCount++] = h;
}

static bool said(OgNet *n, const OgMessage *m) {
	if (m->type == 2 && m->size >= 3) n->player = m->data[2] < 4 ? m->data[2] : -1;
	if (m->type || n->state == NET_ON) return true;
	if (m->size < 3) return false;
	n->udpPort = m->data[0] | m->data[1] << 8;
	n->marker = m->size >= 7 && !memcmp(m->data + 3, "OGP", 3);
	n->playStation = n->marker && m->size >= 8 && m->data[7] == 1;
	if (n->udpPort && (n->udp = openSocket(SOCK_DGRAM)) < 0) return false;
	memset(&n->last, 0, sizeof n->last);
	n->sentState = n->sentPad = 0;
	n->state = NET_ON;
	n->met = true;
	return true;
}

static void talk(OgNet *n, uint32_t ms) {
	if (!n->greeted) {
		struct pollfd p = {.fd = n->tcp, .events = POLLOUT};
		if (poll(&p, 1, 0) > 0) {
			if (p.revents & (POLLERR | POLLHUP | POLLNVAL)) return lost(n, ms);
			uint8_t hello[32];
			size_t size = ogHello(hello, n->seq++, n->id, n->wantPlayStation);
			if (send(n->tcp, hello, size, 0) != (ssize_t)size) return lost(n, ms);
			n->greeted = true;
		}
	} else {
		ssize_t got = recv(n->tcp, n->in + n->inSize, sizeof n->in - n->inSize, 0);
		if (got == 0 || (got < 0 && !wouldWait())) return lost(n, ms);
		if (got > 0) n->inSize += got;
		OgMessage m;
		int size;
		while ((size = ogRead(n->in, n->inSize, &m)) > 0) {
			if (!said(n, &m)) return lost(n, ms);
			memmove(n->in, n->in + size, n->inSize -= size);
		}
		if (size < 0) return lost(n, ms);
	}
	if (n->state == NET_CONNECTING && ms - n->since > (n->met ? CALL_AGAIN_MS : n->callCount == 1 ? CALL_MS : ONE_OF_MANY_MS)) lost(n, ms);
}

/** Lost: calls again now and then, and at once when the PC answers the search, even from another address. */
static void again(OgNet *n, uint32_t ms) {
	if ((int32_t)(ms - n->retryAt) >= 0) { call(n, ms); return; }
	if (!n->ip || !n->met) return;
	look(n, ms);
	if ((int32_t)(n->retryAt - ms) > SOONEST_MS) return; // it has just failed there
	for (int i = 0; i < n->hostCount; i++) if (!strcmp(n->hosts[i].ip, n->host.ip) || (n->host.name[0] && !strcmp(n->hosts[i].name, n->host.name))) {
		n->host = n->hosts[i];
		call(n, ms);
		return;
	}
}

void ogNetStep(OgNet *n, uint32_t ms) {
	switch (n->state) {
		case NET_NO_WIFI: break;
		case NET_SEARCH: look(n, ms); break;
		case NET_CONNECTING: case NET_ON: talk(n, ms); break;
		case NET_LOST: again(n, ms); break;
	}
}

static void post(OgNet *n, const uint8_t *packet, size_t size) {
	if (!n->udpPort) { send(n->tcp, packet, size, 0); return; }
	struct sockaddr_in a = to(inet_addr(n->host.ip), n->udpPort);
	sendto(n->udp, packet, size, 0, (struct sockaddr *)&a, sizeof a);
}

void ogNetSend(OgNet *n, const OgState *s, const OgPad *pad, uint32_t ms) {
	uint8_t packet[32];
	if (n->state != NET_ON) return;
	if (memcmp(s, &n->last, sizeof *s) || ms - n->sentState >= REPEAT_MS) {
		n->last = *s;
		n->sentState = ms;
		post(n, packet, ogState(packet, n->seq++, s));
	}
	bool moved = pad->down != n->lastPad.down || pad->click != n->lastPad.click || pad->x != n->lastPad.x || pad->y != n->lastPad.y;
	if (n->playStation && (moved || ms - n->sentPad >= REPEAT_MS)) {
		n->lastPad = *pad;
		n->sentPad = ms;
		post(n, packet, ogTouch(packet, n->seq++, pad));
	}
}

void ogNetMotion(OgNet *n, uint32_t us, OgVec accel, OgVec gyro) {
	uint8_t packet[32];
	if (n->state == NET_ON && n->marker) post(n, packet, ogMotion(packet, n->seq++, us, accel, gyro));
}
