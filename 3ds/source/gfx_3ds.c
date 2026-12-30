#include "gfx_3ds.h"
#include "gfx.h"

static C2D_SpriteSheet sheet;
static C2D_Font font[3];
static C2D_TextBuf letters;

bool gfxLoad(Lang lang) {
	static const char *const SCRIPT[LANGS] = {"latin", "latin", "latin", "latin", "latin", "sc", "tc", "ja"}, *const SIZE[] = {"big", "mid", "small"};
	sheet = C2D_SpriteSheetLoad("romfs:/nub.t3x");
	letters = C2D_TextBufNew(1024);
	for (int i = 0; i < 3; i++) {
		char path[40];
		snprintf(path, sizeof path, "romfs:/%s_%s.bcfnt", SCRIPT[lang], SIZE[i]);
		if (!(font[i] = C2D_FontLoad(path))) return false;
	}
	for (int i = 0; sheet && i <= NUB_BASE; i++) C3D_TexSetFilter(C2D_SpriteSheetGetImage(sheet, i).tex, GPU_LINEAR, GPU_LINEAR);
	return sheet && letters;
}

void gfxFree(void) {
	for (int i = 0; i < 3; i++) if (font[i]) C2D_FontFree(font[i]);
	if (letters) C2D_TextBufDelete(letters);
	if (sheet) C2D_SpriteSheetFree(sheet);
}

void gfxFrame(void) { C2D_TextBufClear(letters); }

void gfxRect(float x, float y, float w, float h, uint32_t c) { C2D_DrawRectSolid(x, y, 0, w, h, c); }
void gfxDisc(float x, float y, float r, uint32_t c) { C2D_DrawCircleSolid(x, y, 0, r, c); }

void gfxText(float x, float y, GfxSize size, GfxAlign align, uint32_t c, float room, const char *what) {
	C2D_Text text;
	if (!*what) return;
	C2D_TextFontParse(&text, font[size], letters, what);
	C2D_TextOptimize(&text);
	// citro2d takes 30 pixels as the height of a letter's cell: this gives the font its own size back, pixel for pixel.
	float scale = C2D_FontGetInfo(font[size])->tglp->cellHeight / 30.f, width;
	C2D_TextGetDimensions(&text, scale, scale, &width, NULL);
	if (width > room) scale *= room / width;
	else if (align == CENTRE) x = (int)(x - width / 2), align = LEFT; // between two pixels the letters blur
	else if (align == RIGHT) x = (int)(x - width), align = LEFT;
	C2D_DrawText(&text, C2D_AtBaseline | C2D_WithColor | (align == CENTRE ? C2D_AlignCenter : align == RIGHT ? C2D_AlignRight : 0), x, y, 0, scale, scale, c);
}

void gfxNub(GfxSprite s, float x, float y, float sx, float sy, float degrees) {
	C2D_DrawParams p = {{x, y, 162 * sx, 168 * sy}, {81 * sx, 135 * sy}, 0, degrees * M_PI / 180};
	C2D_DrawImage(C2D_SpriteSheetGetImage(sheet, s), &p, NULL);
}
