// The screens as a web page, to look at them without a console: preview <folder of the images> > screens.html
#include "../source/gfx.h"
#include "../source/ui.h"
#include <stdio.h>
#include <string.h>

static const char *SIZE[] = {"28", "17", "14"}, *ANCHOR[] = {"start", "middle", "end"}, *NAME[] = {"ok", "happy", "sleeps", "sorry", "base"};
static const char *folder;
static void colour(uint32_t c) { printf(" fill=\"#%02x%02x%02x\"", c & 255, c >> 8 & 255, c >> 16 & 255); }

void gfxRect(float x, float y, float w, float h, uint32_t c) { printf("<rect x=\"%g\" y=\"%g\" width=\"%g\" height=\"%g\"", x, y, w, h); colour(c); puts("/>"); }
void gfxDisc(float x, float y, float r, uint32_t c) { printf("<circle cx=\"%g\" cy=\"%g\" r=\"%g\"", x, y, r); colour(c); puts("/>"); }
void gfxText(float x, float y, GfxSize s, GfxAlign a, uint32_t c, float room, const char *t) {
	if (*t) printf("<text x=\"%g\" y=\"%g\" font-size=\"%s\" text-anchor=\"%s\" data-room=\"%g\"", x, y, SIZE[s], ANCHOR[a], room), colour(c), printf(">%s</text>\n", t);
}
void gfxNub(GfxSprite s, float x, float y, float sx, float sy, float deg) {
	printf("<image href=\"%s/nub_%s.png\" x=\"-81\" y=\"-135\" width=\"162\" height=\"168\" transform=\"translate(%g %g) rotate(%g) scale(%g %g)\"/>\n", folder, NAME[s], x, y, deg, sx, sy);
}

void gfxCamera(void) { gfxRect(0, 0, 400, 240, RGB(0x777777)); }

static const char *CODE[] = {"en", "it", "es", "pt", "fr", "zh-Hans", "zh-Hant", "ja"};
static void show(const char *what, Ui u, Lang l) {
	u.lang = l;
	printf("<figure lang=\"%s\"><figcaption>%s, %s</figcaption><svg width=\"400\" height=\"240\">", CODE[l], what, CODE[l]);
	uiTop(&u);
	printf("</svg><svg width=\"320\" height=\"240\" style=\"margin-left:40px\">");
	uiBottom(&u);
	puts("</svg></figure>");
}

int main(int argc, char **argv) {
	folder = argc > 1 ? argv[1] : "../gfx";
	puts("<!DOCTYPE html><meta charset=\"utf-8\"><style>@font-face{font-family:Archivo;src:url(../android/app/src/main/res/font/archivo.ttf);font-weight:100 900}"
		"body{font:800 14px Archivo,'Yu Gothic UI','Microsoft YaHei UI';margin:12px;display:grid;grid-template-columns:repeat(4,410px);gap:14px}svg{display:block;margin-bottom:6px;overflow:hidden}figure{margin:0}</style>");
	Ui home = {.battery = 70, .net = NET_SEARCH, .player = -1, .config = {.isNew = true}};
	Ui found = home;
	found.hostCount = 2;
	found.hosts[0] = (OgHost){"192.168.1.20", 47800, "DESKTOP-HICMT1A"};
	found.hosts[1] = (OgHost){"192.168.1.133", 47800, "PC-SALA"};
	Ui play = found;
	play.host = found.hosts[0];
	play.net = NET_ON;
	play.player = 0;
	play.screen = S_PLAY;
	Ui sony = play, old = play, lost = play, low = play, opt = play, test = play, oldOpt, off = home, qr = home, blind, macro = play, list, rec, oldMacro = old;
	sony.playStation = true;
	old.host = found.hosts[1];
	old.config.isNew = false;
	old.finger = (OgFinger){.zone = Z_STICK, .rx = .6f, .ry = .5f};
	lost.net = NET_LOST;
	low.battery = 8;
	opt.screen = S_OPTIONS;
	opt.config.motion = MOTION_SENSOR;
	opt.config.screens = SCREENS_OFF;
	oldOpt = opt;
	oldOpt.config = (OgConfig){.motion = MOTION_AIM, .byLetter = true, .screens = SCREENS_BOTTOM, .shouldersAreTriggers = true};
	test.screen = S_TEST;
	test.ms = 225;
	test.testKey = K_A;
	qr.screen = S_QR;
	blind = qr;
	blind.cameraError = 0xD8E0806A;
	macro.config.macros = 7;
	oldMacro.config = (OgConfig){.macros = 5};
	list = macro;
	list.screen = S_MACROS;
	list.macros[0] = (OgMacro){4, {{0, 0, -8, 50}, {0, 6, -6, 50}, {0, 8, 0, 50}, {K_Y, 8, 0, 80}}};
	for (int i = 0; i < 40; i++) list.macros[1].steps[list.macros[1].count++] = (OgStep){i & 1 ? 0 : i & 2 ? K_A : K_ZR, 0, 0, 50};
	rec = list;
	rec.screen = S_RECORD;
	rec.recording = list.macros[0];
	OgConfig sonyConfig = rec.config;
	sonyConfig.playStation = true;
	Ui recSony = rec, recOld = rec, hints[8];
	recSony.config = sonyConfig;
	recSony.recording = (OgMacro){2, {{K_PAD | K_GUIDE, 0, 0, 50}, {K_L3, 0, 0, 0}}};
	recOld.config.isNew = false;
	for (int i = 0; i < 8; i++) {
		static const int ROW[] = {0, 1, 1, 2, 2, 2, 3, 4};
		hints[i] = opt;
		hints[i].row = ROW[i];
		hints[i].config.playStation = !i;
		hints[i].config.byLetter = i == 2;
		hints[i].config.motion = i == 4 ? MOTION_AIM : i == 5 ? MOTION_SENSOR : MOTION_OFF;
		hints[i].config.screens = SCREENS_OFF;
	}
	off.net = NET_NO_WIFI;
	for (Lang l = 0; l < LANGS; l++) {
		show("home", home, l);
		show("found", found, l);
		show("play", play, l);
		show("play, PlayStation", sony, l);
		show("play, old console", old, l);
		show("lost", lost, l);
		show("low battery", low, l);
		show("options", opt, l);
		show("options, old console", oldOpt, l);
		show("test", test, l);
		show("no Wi-Fi", off, l);
		show("QR code", qr, l);
		show("no camera", blind, l);
		show("play, macros", macro, l);
		show("play, old console, macros", oldMacro, l);
		show("macros", list, l);
		show("recording", rec, l);
		show("recording, PlayStation", recSony, l);
		show("recording, old console", recOld, l);
		for (int i = 0; i < 8; i++) show("hint", hints[i], l);
		static const uint32_t KEYS[] = {K_A, K_B, K_X, K_Y, K_L, K_START, K_UP, 0};
		test.testKey = KEYS[l];
		show("test", test, l);
		test.testKey = K_A;
	}
	// As the console does: a text without room gets smaller. The top of the page lists the ones that lose more than a sixth.
	puts("<script>document.fonts.ready.then(()=>{let bad=[];document.querySelectorAll('text').forEach(t=>{const w=t.getComputedTextLength(),r=+t.dataset.room;"
		"if(w>r){t.setAttribute('font-size',t.getAttribute('font-size')*r/w);if(w>r*1.17)bad.push(t.closest('figure').lang+' '+t.textContent+' '+Math.round(w)+'/'+r)}});"
		"const p=document.createElement('pre');p.id='bad';p.textContent=bad.length?bad.join('\\n'):'all texts fit';document.body.prepend(p)})</script>");
	return 0;
}
