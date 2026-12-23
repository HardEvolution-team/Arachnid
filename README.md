# ARACHNID Backport (Minecraft 1.12.2)

An unofficial backport of [ARACHNID](https://www.curseforge.com/minecraft/mc-mods/arachnid) 2.0.0 by TheSmiley7 (Forge 1.20.1) to 1.12.2 Cleanroom. Not made or endorsed by the original author.

## What is in here
This repository and the released jar contain **no code and no assets of ARACHNID**: no classes, meshes, textures, sounds, rigs, loot tables or translations.

The mod does nothing without **your own copy of `ARACHNID-2.0.0.jar`**. At run time it reads the original resources from that file, and runs some of the original classes (spider and snake behaviour, navigation, leg animation) straight from it, adapting their Minecraft calls in memory. Nothing from it is written into this mod.

The code in this repository was written for this port to reproduce the behaviour of the original.

## Requirements
- Cleanroom Loader, Minecraft 1.12.2, Java 21+
- [ArchaicLib 2.22.66](https://github.com/HardEvolution-team/ArchaicLib/releases/tag/v2.22.66) or newer
- `ARACHNID-2.0.0.jar` in the `archaic_originals` folder (ArchaicLib can download it from CurseForge for you)

## Links
- Issues: https://github.com/HardEvolution-team/Arachnid/issues
- License: HE-RSAL, see `LICENSE.en.md` / `LICENSE.ru.md` (covers this port's own code only)
