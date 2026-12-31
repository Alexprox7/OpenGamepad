#---------------------------------------------------------------------------------
# OpenGamepad for Nintendo 3DS
#   make       OpenGamepad.3dsx, for the Homebrew Launcher
#   make cia   OpenGamepad.cia, for the HOME Menu; needs makerom and bannertool in PATH
#   make test  the logic, with the compiler of this PC; make preview, the screens as a web page
# Building needs devkitPro (3ds-dev), Python with fonttools and Noto Sans CJK: see README.md
#---------------------------------------------------------------------------------
.SUFFIXES:

TARGET      := OpenGamepad
BUILD       := build
ROMFS       := $(BUILD)/romfs
NOTO        ?= /usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc
VERSION     := 1.11.0
APP_TITLE       := OpenGamepad
APP_DESCRIPTION := Your console as a PC controller
APP_AUTHOR      := Alexprox7
HOSTCC      ?= cc
# quirc stays as its author wrote it
THEIRS      := -Wno-unused-parameter -Wno-sign-compare

ifneq ($(filter test preview,$(MAKECMDGOALS)),)

.PHONY: test preview
test:
	@mkdir -p $(BUILD)
	$(HOSTCC) -std=gnu11 -Wall -Wextra -Werror -fsanitize=address,undefined tests/test_core.c source/core.c -lm -o $(BUILD)/test_core
	$(BUILD)/test_core
	$(HOSTCC) -std=gnu11 -Wall -Wextra -Werror -fsanitize=address,undefined tests/test_ui.c source/ui.c source/lang.c source/core.c -lm -o $(BUILD)/test_ui
	$(BUILD)/test_ui
	$(HOSTCC) -std=gnu11 -Wall -Wextra -Werror -fsanitize=address,undefined tests/test_net.c source/net.c source/core.c -lm -o $(BUILD)/test_net
	$(BUILD)/test_net
	$(HOSTCC) -std=gnu11 -Wall -Wextra -Werror -fsanitize=address,undefined $(THEIRS) -Iquirc tests/test_qr.c quirc/*.c source/core.c -lm -o $(BUILD)/test_qr
	$(BUILD)/test_qr tests/qr.pgm
	$(HOSTCC) -std=gnu11 -Wall -Wextra -Werror tests/client.c source/net.c source/core.c -lm -o $(BUILD)/client
preview:
	@mkdir -p $(BUILD)
	$(HOSTCC) -std=gnu11 -Wall -Wextra -Werror tests/preview.c source/ui.c source/lang.c source/core.c -lm -o $(BUILD)/preview
	$(BUILD)/preview gfx > preview.html

else

ifeq ($(strip $(DEVKITARM)),)
$(error "Please set DEVKITARM in your environment. export DEVKITARM=<path to>devkitARM")
endif
export APP_ICON := $(CURDIR)/meta/icon.png
include $(DEVKITARM)/3ds_rules

ARCH    := -march=armv6k -mtune=mpcore -mfloat-abi=hard -mtp=soft
CFLAGS  := -g -std=gnu11 -Wall -Wextra -O2 -mword-relocations -ffunction-sections $(ARCH) -D__3DS__ -Iquirc -I$(CTRULIB)/include -MMD -MP
LDFLAGS  = -specs=3dsx.specs -g $(ARCH) -Wl,-Map,$(BUILD)/$(TARGET).map -L$(CTRULIB)/lib
LIBS    := -lcitro2d -lcitro3d -lctru -lm
OFILES  := $(patsubst source/%.c,$(BUILD)/%.o,$(wildcard source/*.c)) $(patsubst quirc/%.c,$(BUILD)/quirc_%.o,$(wildcard quirc/*.c))
DATA    := $(ROMFS)/nub.t3x $(ROMFS)/ready

.PHONY: all cia clean
all: $(TARGET).3dsx
cia: $(TARGET).cia

$(BUILD)/%.o: source/%.c
	@mkdir -p $(BUILD)
	$(CC) $(CFLAGS) -c $< -o $@
$(BUILD)/quirc_%.o: quirc/%.c
	@mkdir -p $(BUILD)
	$(CC) $(CFLAGS) $(THEIRS) -c $< -o $@
$(BUILD)/$(TARGET).elf: $(OFILES)
	$(CC) $(LDFLAGS) $^ $(LIBS) -o $@

$(ROMFS)/nub.t3x: gfx/nub.t3s $(wildcard gfx/*.png)
	@mkdir -p $(ROMFS)
	tex3ds -i gfx/nub.t3s -o $@
$(ROMFS)/ready: tools/fonts.py source/lang.c
	@mkdir -p $(ROMFS)
	python3 tools/fonts.py $(BUILD) $(ROMFS) $(NOTO)
	@touch $@

$(BUILD)/$(TARGET).smdh: meta/icon.png
	@mkdir -p $(BUILD)
	smdhtool --create "$(APP_TITLE)" "$(APP_DESCRIPTION)" "$(APP_AUTHOR)" $< $@
$(TARGET).3dsx: $(BUILD)/$(TARGET).elf $(BUILD)/$(TARGET).smdh $(DATA)
	3dsxtool $< $@ --smdh=$(BUILD)/$(TARGET).smdh --romfs=$(ROMFS)

$(BUILD)/banner.bnr: meta/banner.png meta/banner.wav
	bannertool makebanner -i meta/banner.png -a meta/banner.wav -o $@
$(BUILD)/icon.icn: meta/icon.png
	bannertool makesmdh -s "$(APP_TITLE)" -l "$(APP_DESCRIPTION)" -p "$(APP_AUTHOR)" -i $< -f visible,nosavebackups -o $@
$(TARGET).cia: $(BUILD)/$(TARGET).elf $(BUILD)/banner.bnr $(BUILD)/icon.icn $(DATA) meta/app.rsf
	makerom -f cia -o $@ -target t -exefslogo -elf $< -rsf meta/app.rsf -icon $(BUILD)/icon.icn -banner $(BUILD)/banner.bnr \
		-major $(word 1,$(subst ., ,$(VERSION))) -minor $(word 2,$(subst ., ,$(VERSION))) -micro $(word 3,$(subst ., ,$(VERSION))) -DAPP_ROMFS=$(ROMFS)

clean:
	rm -rf $(BUILD) $(TARGET).3dsx $(TARGET).cia preview.html

-include $(OFILES:.o=.d)
endif
