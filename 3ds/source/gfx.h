// The few things the screens are drawn with: citro2d on the console (gfx_3ds.c), SVG on the PC (tests/preview.c).
#pragma once
#include <stdint.h>

#define RGB(hex) (0xFF000000u | ((hex) & 0xFF) << 16 | ((hex) & 0xFF00) | (hex) >> 16)
enum { INK = RGB(0x111111), PAPER = RGB(0xFFFFFF), SKY = RGB(0x5FC9F3), SUN = RGB(0xFFE45C), CORAL = RGB(0xFF7A5C), SAND = RGB(0xF3E3B5), DUNE = RGB(0xD9C58C) };
typedef enum { T_BIG, T_MID, T_SMALL } GfxSize;     // 28, 17 and 14 pixels
typedef enum { LEFT, CENTRE, RIGHT } GfxAlign;
typedef enum { NUB_OK, NUB_HAPPY, NUB_SLEEPS, NUB_SORRY, NUB_BASE } GfxSprite;

/** What the camera sees, on the whole upper screen. */
void gfxCamera(void);
void gfxRect(float x, float y, float w, float h, uint32_t colour);
void gfxDisc(float x, float y, float r, uint32_t colour);
/** [y] is the line the letters stand on. A text wider than [room] gets smaller. */
void gfxText(float x, float y, GfxSize size, GfxAlign align, uint32_t colour, float room, const char *text);
/** Nub, 162 x 168 pixels at scale 1; [x], [y] is his foot, which he also turns around. */
void gfxNub(GfxSprite s, float x, float y, float sx, float sy, float degrees);
