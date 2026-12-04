# TEMPEST CLIENT (Fabric, Minecraft 1.21.11)

Client-side mod. **Fabric API is the only dependency.** Java 21. No server component.

TEMPEST CLIENT bundles an animated **Wing System**, a cinematic **camera**, **HUD boxes**, particle effects (hit, kill,
jump circle, drift), **zoom**, a custom **crosshair**, client-side **weather/time** overrides, a texture **Style Library**
(27 built-in packs) and a singleplayer **practice bot**, all behind one menu.

> Status: this source has **not been compiled or run in-game yet**. See [Known limitations](#known-limitations)
> and [Not implemented yet](#not-implemented-yet) before trusting a feature.

## Keys

| Default | Action | Rebind |
|---|---|---|
| Right Ctrl | Open the menu | Menu > Keybinds, or Options > Controls |
| R | Summon / dismiss wings (with the reveal) | same |
| V | Next wing style | same |
| G | Replay the reveal | same |
| B | Wing takeoff animation (wings must be out) | same |
| F6 | Camera: toggle orbit | same |
| F7 | Camera: play the cinematic sequence | same |
| F8 | Camera: toggle low-angle shot | same |
| Z | Zoom (hold or toggle, set on the Player page) | same |

Keys you already rebound keep their binding (Minecraft stores it in `options.txt`); only new installs get Right Ctrl.

## Menu pages
Home - Wings - Effects - Camera - Combat - Movement - Visuals - Player - World - HUD - Style Library - Keybinds -
Interface. Type in the search box to find any setting.
- **Home**: your name, current world, players online (from the tab list), time the client has been open (this session,
  today, total), launch count, saved profile slots, modules on, then every module as a switch grouped by category.
  There is no friends list: the game has no friends API, so none is shown. Usage times live in
  `config/tempestclient-stats.properties` and are not touched by "Reset all settings".
- **Interface**: theme, accent, opacity, corner radius, window style (Modern, Glass, Flat), menu size (Compact, Normal,
  Large), background (Game, Sunset, Starry Night, Aurora, Galaxy Nebula, Blue Sky) with a darkening slider, three profiles.
  The backgrounds are drawn by code, not images. Game keeps the world visible.

## Wing System
- 14 styles: Void, Storm, Nature, Frost, Flame, Angel, Phoenix, Crystal, Galaxy (feathered), Devil, Dragon, Ender Dragon,
  Wither (membrane), Fairy (insect). Wing size 0.5x-3x, flap speed 0.25x-3x.
- Animations: reveal burst, idle breathing, folding when sneaking, running sweep, flapping in the air, gliding beat,
  and the **takeoff** (spread, hard flaps, settle, 1.3 s) on its own key.
- The vanilla elytra layer is skipped only while the wings are shown on the local player. Items (inventory, hotbar,
  chests, dropped items) are never touched; the change is in the worn-elytra layer renderer only.

## Effects (client-side particles)
- **Hit effect**: particles on the target when you swing at a mob or player. It fires on the swing, not on confirmed damage.
- **Kill effect**: particles when that target dies within 2 s of your last swing.
- **Jump circle**: a ring of dust that spreads out when you leave the ground upward.
- **Drift**: dust floating around you.
- Styles: Dust (takes the chosen color), Crit, Magic hit, Flame, Soul fire, End rod. These are vanilla particles only, not
  3D shapes, and only you see them.

## Player
- **Zoom**: key Z, hold or toggle, strength 1.5x-10x, optional smoothing. It narrows the field of view only; mouse
  sensitivity is not lowered while zoomed.
- **Custom crosshair**: cross, dot, circle or cross + dot; color, size, gap, thickness, outline. It replaces the vanilla
  crosshair in first person, and with it the attack-cooldown bar.

## World (what you see, never sent to a server)
- **Hide rain and snow**: the client reports no rain or thunder.
- **Time of day**: Normal, Always day, Always night, Sunset. Set back to Normal and the server's next time update
  restores the real time.

## Camera
Only the render camera is moved; your yaw, pitch and mouse input are never changed. The perspective you had is
restored when a shot ends.
- **Orbit**: distance 2-12, height -4 to 8, speed -120 to 120 deg/s (negative reverses), easing, fade in/out.
- **Low angle**: eases the camera under the player, looking up.
- **Cinematic sequence**: keyframes `time,angle,distance,height;...` stored in `config/tempestclient.properties`
  (`camSequence`). Default: slow orbit, orbit while rising, drop beneath the player, hold the low shot, fade back.
  Invalid text falls back to the default. Max 64 keys, distance 1-16, height -6 to 12.
- Ends on: pressing the key again, opening the pause menu, death, leaving the world, or the end of the sequence.
  All of them fade back to the normal camera (about 0.4 s for an interrupt).

## HUD
Eight boxes: FPS, Coordinates, Speed, Ping, CPS (left | right), Game time, WASD keys, Mouse buttons. Each has its own
switch, one shared size (50-200 %), and a drag editor (HUD page > Edit layout). Positions are saved. Ping is 0 in
singleplayer because there is no network latency to report.

## Style Library
27 built-in resource packs, one chosen per category (melee, food, armor, crystal, anchor, totem, fire), also listed in
Options > Resource Packs. The number shown is the number actually bundled.

## PvP Bot (Combat page)
A vanilla zombie in armour (Easy, Normal, Hard, Hacker; sword or axe) summoned with the game's own `/summon`.
Singleplayer worlds with cheats on only; refused on servers. Hacker means faster, tankier, longer sight range.
It is not a custom AI and not a player. Not saved between launches.

## Configuration
- Main file: `config/tempestclient.properties`. A pre-rename `tempestwings.properties` (and its three profile files) is
  copied automatically on first start; the old file is left in place.
- Profiles: `config/tempestclient-profile-1.properties` to `-3` (Interface page).
- Missing entries fall back to defaults, so old configs keep working.
- The internal mod id and Java package are still `tempestwings` on purpose: renaming them would break resource-pack
  ids and saved keybindings. Only the public name changed.

## Build
Java 21 and internet (first build downloads Minecraft and Fabric).

    ./gradlew build        # build/libs/tempest-client-1.1.0.jar
    ./gradlew runClient

Fabric Loom 1.14.10 with Gradle 9.2.0 (pinned in `gradle/wrapper`). GitHub Actions (`.github/workflows/build.yml`)
builds the repo as-is, checks for 27 packs and the essential classes, and uploads the jar as `tempest-client-jar`.

## Known limitations
- Not compiled or tested in-game. The first CI run may reveal compile errors.
- The camera can clip through terrain (no collision handling), especially in the low-angle shot.
- The elytra mixin keeps `defaultRequire: 0`, so if its target ever fails to match, the wings still draw but the
  vanilla elytra would not be hidden, silently.
- CPS counts presses of the attack/use keys, not raw mouse clicks.
- Zoom, weather hiding and the time override are mixins on `GameRenderer.getFov`, `World.getRainGradient` and
  `World.getThunderGradient` with `defaultRequire: 0`; if a target ever fails to match they do nothing, silently.
- The time override uses `ClientWorld.setTime`; whether it fully controls the sky on 1.21.11 (which reworked world
  clocks) is untested.
- The Home page's "players online" is the size of the tab list; some servers hide or fake it.

## Not implemented yet
Custom wing library (file format, thumbnails), recording and clip editor, timeline editor, FFmpeg export, the visual
modules Glow, Bloom, Sky, Clouds, Sun rays, enhanced Rain, Mist and Blades, fullbright, item positioning and held-item
swing/ground-item/enchant-glint settings, custom background images and an open-folder button, favourites and a style
gallery with previews, a language setting, and sound options beyond the wing sounds toggle.
