// Finds the companion, keeps the connection and sends the controller: one ogNetStep() every few milliseconds, never waits.
#pragma once
#include "core.h"

#define OG_HOSTS 4
typedef enum { NET_NO_WIFI, NET_SEARCH, NET_CONNECTING, NET_ON, NET_LOST } OgNetState;
typedef struct { char ip[16]; int port; char name[32]; } OgHost;

typedef struct {
	// read by the screens
	OgNetState state;
	OgHost hosts[OG_HOSTS];
	int hostCount;
	OgHost host;             // connected, or being called
	int player;              // 0-3, -1 unknown
	bool playStation;        // the controller the companion made
	// private
	uint32_t ip, mask;
	int find, tcp, udp, udpPort;
	bool greeted, marker, wantPlayStation, met;   // met: the PC answered, it is called again only there
	OgHost calls[OG_HOSTS];
	int callCount, next;
	uint32_t since, asked, retryAt;
	uint32_t sweep;
	uint16_t seq;
	uint64_t id;
	uint8_t in[1100];
	size_t inSize;
	OgState last;
	OgPad lastPad;
	uint32_t sentState, sentPad;
} OgNet;

void ogNetInit(OgNet *n, uint64_t id);
/** The console's address, 0 without Wi-Fi: everything starts again when it changes. Network byte order. */
void ogNetAddress(OgNet *n, uint32_t ip, uint32_t mask, uint32_t ms);
/** Calls the addresses in turn, all of the same PC, until one answers. */
void ogNetConnect(OgNet *n, const OgHost *hosts, int count, bool playStation, uint32_t ms);
/** Back to the search. */
void ogNetStop(OgNet *n);
/** The console slept or its sockets are gone: call the same PC again. */
void ogNetAgain(OgNet *n, uint32_t ms);
void ogNetStep(OgNet *n, uint32_t ms);

/** Sends what changed, and everything again every 200 ms. */
void ogNetSend(OgNet *n, const OgState *s, const OgPad *pad, uint32_t ms);
void ogNetMotion(OgNet *n, uint32_t us, OgVec accel, OgVec gyro);
