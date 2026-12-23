# Changelog

## 1.7.0
### Changed
- New code layout. Menu spiders, belly camera, camouflage, silk, severed limb physics, camera shake, wave plan, spawn search, cobwebs and blood have new implementations.
- No translations are shipped any more: the English text is read from your own ARACHNID-2.0.0.jar.
### Fixed
- Dedicated server: losing a limb and `/arachnid goto` crashed with NoSuchMethodError.

## 1.6.0
### Changed
- The spider/snake brain, navigation, leg IK and the shared data classes (species, rigs, trail) are no longer part of this mod: they are the original ARACHNID classes, loaded at runtime from your own ARACHNID-2.0.0.jar in `archaic_originals` (ArchaicLib 2.22.66 OriginalCode). Behaviour is identical to the original; this jar holds none of its code.
- The original jar is now needed on dedicated servers too (ArchaicLib downloads it automatically).
- Requires ArchaicLib 2.22.66+.

## 1.5.4
### Fixed
- Hitting spider / titanoboa hitboxes could kick the player ("attempted to attack an invalid entity") or crash out of the world: the client now gets the real part ids from the server instead of guessing them.
- Titanoboa digestion: the camera inside the snake can no longer stay stuck (player dead, snake gone, or digestion stalled -> normal view is restored); a dead or removed player is never held on the snake.

## 1.5.3
### Fixed
- The original ARACHNID 2.0.0 jar is now downloaded automatically from CurseForge (ArchaicLib originals downloader).

## 1.5.2
- Menu crawler test switch also as JVM property `-Darachnid.crawlTest=true`.

## 1.5.1
- Difficulty button moved below the game mode description.

## 1.5.0
- Menu crawlers: now and then a small spider (orb-weaver, banded, funnel-web or trapdoor) walks across menu screens, with crawling sounds.
- "ARACHNID Difficulty" button (Balanced / Nightmare, with tooltip) on the Create World screen; the choice is saved to the config when the world is created.

## 1.4.0
- World generation: spider burrows (rare 10-14 block shafts in land biomes, webs, bones and skulls at the bottom, guarded by a wolf spider, goliath birdeater or Kukulcania that defends its home) and cobwebs hanging from the roofs of big caves.
- Config `worldgen` section (burrows, caveWebs); `/arachnid burrow` digs one at your position.

## 1.3.0
- Limb loss: a Kukulcania (giant spider) bite tears off a limb (left arm, right leg, right arm, left leg in turn) with gore and sounds; the limb flies off as a physics-simulated body part with the player's skin.
- Missing hand: can't use, place, mine or attack with it, held items drop; missing arm: no hand swapping. One leg: hop; no legs: crawl (forced sneak, slow).
- Pick up the limb (right-click) as a Severed Limb item: a club (arm 5, leg 6 damage, 64 uses) or put it in the chestplate/leggings slot to reattach it. Limbs grow back on death.
- Hidden model parts, armor pieces and held items for missing limbs on all players; dripping stumps.

## 1.2.0
- Spider events: every 10-15 minutes (5-10 on Nightmare) a growing wave of spiders (and later titanoboas, with a foghorn) is sent at each player from out of sight, with an action-bar warning, sounds and cobwebs; each wave makes that species faster (saved per world).
- Ambient cobwebs near players every 3-6 minutes, plus ceiling webs in big caves (needs mobGriefing).
- Rare natural spawns in pitch-dark (light 0) Overworld spots with room for the body; Nightmare makes them ten times as common. Other mobs no longer target spiders.
- config/arachnid.cfg with the original options (difficulty, events, cobwebs, limbs, natural spawns).
- Full `/arachnid` command: event [players|info|reset|in], difficulty, height, goto, hunting, status, worldgen, snake status/remove/gulp/profile/goto/hunt, limbs restore.

## 1.1.0
- Added the Titanoboa: trail-body snake (original SnakeBrain), streamed body, CPU-skinned original mesh with per-joint lighting, tongue/jaw/gulp bulge, block smashing (mobGriefing), slither sounds/dust/shake.
- Swallowing: the eaten player rides inside, gets a camera crawling along the body with red tint, heartbeat and gurgle, and dies at the tail unless the snake is killed first (then cut free).
- `/arachnid status` also lists snakes. Needs ArchaicLib 2.21.64.

## 1.0.1
- Fixed: spiders were invisible / drawn far away - body position was synced through vanilla Rotations (wraps % 360); now exact doubles (ArchaicLib 2.20.64).

## 1.0.0
- First backport build.
