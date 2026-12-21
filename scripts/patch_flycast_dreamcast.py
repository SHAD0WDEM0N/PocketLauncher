#!/usr/bin/env python3
"""Fail-closed retail Dreamcast patch for the pinned upstream revision."""
from pathlib import Path
import sys
root=Path(sys.argv[1])

def replace(path,old,new):
    file=root/path
    text=file.read_text()
    if text.count(old)!=1:
        raise SystemExit(f"Pinned patch input changed: {path}")
    file.write_text(text.replace(old,new,1))

# Keep translations, omit arcade flash, printer artwork and derived BIOS font.
replace("resources/resources.cmake","cmrc_add_resource_library(flycast-resources ALIAS flycast::res NAMESPACE flycast)\n\ncmrc_add_resources(flycast-resources\n        WHENCE resources\n        resources/flash/alienfnt.nvmem.zip\t# network settings\n        resources/flash/gunsur2.nvmem.zip\n        resources/flash/mazan.nvmem.zip\t\t# free play, calibrated\n        resources/flash/otrigger.nvmem.zip\n        resources/flash/wldkicks.nvmem.zip\t# free play\n        resources/flash/wldkicksj.nvmem.zip\t# free play\n        resources/flash/wldkicksu.nvmem.zip\t# free play\n        resources/flash/f355.nvmem.zip\t\t# printer on\n        resources/flash/f355twin.nvmem.zip\t# printer on\n        resources/flash/f355twn2.nvmem.zip\t# printer on\n        resources/flash/dirtypig.nvmem.zip\t# 4 players\n        resources/flash/dirtypig.nvmem2.zip\n        resources/flash/vf4.nvmem.zip\t\t# card all day, stage select\n        resources/flash/vf4evob.nvmem.zip\t# card all day, stage select\n        resources/flash/vf4tuned.nvmem.zip  # card all day, stage select, 45 sec time limit, 3 match\n        resources/flash/magicpop.nvmem.zip\t# debug: comm and all errors disabled\n        resources/flash/ochaken.nvmem.zip\t# debug: comm and all errors disabled\n        resources/flash/puyomedal.nvmem.zip\t# debug: comm and all errors disabled\n        resources/flash/unomedal.nvmem.zip\t# debug: comm and all errors disabled\n        resources/flash/westdrmg.nvmem.zip\t# debug: comm and all errors disabled\n        resources/flash/smarinef.nvmem.zip\t# standard cabinet\n        resources/picture/f355_print_template.png)\n\ncmrc_add_resources(flycast-resources\n        fonts/printer_ascii8x16.bin.zip\n        fonts/printer_ascii12x24.bin.zip\n        fonts/printer_kanji16x16.bin.zip\n        fonts/printer_kanji24x24.bin.zip)\n\nif(NOT LIBRETRO)\n    cmrc_add_resources(flycast-resources\n            fonts/Roboto-Medium.ttf.zip\n            fonts/Roboto-Bold.ttf.zip\n            fonts/fa-solid-900.ttf.zip)\n    if(ANDROID OR IOS)\n        cmrc_add_resources(flycast-resources\n                WHENCE resources\n                resources/picture/buttons.png\n                resources/picture/buttons-arcade.png)\n    endif()\nendif()\n\ncmrc_add_resources(flycast-resources fonts/biosfont.bin.zip)\n\ncmrc_add_resources(flycast-resources\n\tWHENCE resources\n\tresources/i18n/fr.po\n\tresources/i18n/hu.po\n\tresources/i18n/ja.po\n\tresources/i18n/pt_BR.po\n\tresources/i18n/sv.po\n\tresources/i18n/zh_CN.po\n\tresources/i18n/zh_HK.po\n\tresources/i18n/zh_TW.po)\n","cmrc_add_resource_library(flycast-resources ALIAS flycast::res NAMESPACE flycast)\n\ncmrc_add_resources(flycast-resources\n\tWHENCE resources\n\tresources/i18n/fr.po\n\tresources/i18n/hu.po\n\tresources/i18n/ja.po\n\tresources/i18n/pt_BR.po\n\tresources/i18n/sv.po\n\tresources/i18n/zh_CN.po\n\tresources/i18n/zh_HK.po\n\tresources/i18n/zh_TW.po)\n")
replace("core/emulator.cpp","\t\t\t\t\t\tif (config::UseReios || !nvmem::loadFiles())\n\t\t\t\t\t\t{\n\t\t\t\t\t\t\tnvmem::loadHle();\n\t\t\t\t\t\t\tNOTICE_LOG(BOOT, \"Did not load BIOS, using reios\");\n\t\t\t\t\t\t\tif (!config::UseReios && config::UseReios.isReadOnly())\n\t\t\t\t\t\t\t\tos_notify(i18n::T(\"This game requires a real BIOS\"), 15000);\n\t\t\t\t\t\t}","\t\t\t\t\t\tconfig::UseReios.override(false);\n\t\t\t\t\t\tif (!nvmem::loadFiles())\n\t\t\t\t\t\t\tthrow FlycastException(\"PocketLauncher requires a real Dreamcast BIOS\");")
replace("core/emulator.cpp","\t\t\t\t\t\t// Content load failed. Boot the BIOS\n\t\t\t\t\t\tsettings.content.path.clear();\n\t\t\t\t\t\tif (!nvmem::loadFiles())\n\t\t\t\t\t\t\tthrow FlycastException(i18n::Ts(\"This media cannot be loaded\"));\n\t\t\t\t\t\tgdr::initDrive(\"\");","\t\t\t\t\t\tthrow FlycastException(\"Dreamcast disc could not be loaded\");")
replace("core/emulator.cpp","\t\t\t\t\t// Elf only supported with HLE BIOS\n\t\t\t\t\tnvmem::loadHle();\n\t\t\t\t\tgdr::initDrive(\"\");","\t\t\t\t\tthrow FlycastException(\"Dreamcast ELF boot is not supported in PocketLauncher\");")
replace("core/emulator.cpp","setPlatform(getGamePlatform(settings.content.fileName));","""setPlatform(getGamePlatform(settings.content.fileName));
        if (!settings.platform.isConsole())
            throw FlycastException("PocketLauncher supports Dreamcast retail discs only");""")
replace("core/hw/flashrom/nvmem.cpp", """bool loadHle()
{
	if (!loadFlash())
		WARN_LOG(FLASHROM, "No nvmem loaded");

	reios_reset(sys_rom->data);

	return true;
}""", """bool loadHle()
{
	throw FlycastException("PocketLauncher requires a real Dreamcast BIOS");
}""")
print("Flycast retail-disc patch applied; BIOS font and arcade resource entries excluded.")
