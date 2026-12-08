# Handoff: state of the Golf GTI Mk2 mod

Written at the end of a long working session so that the work can continue in a fresh chat. Read this together
with `README.md` (player-facing description of every feature).

## Where things are

- Repository `WaspNeedle61/qltaoafr`. `main` holds only a one-line README. All of the mod lives on branch
  `hoplite/pella-2b163c21`, open as pull request #1 ("Add Golf GTI Mk2 car mod for Fabric 1.21.1").
- Fabric mod for Minecraft 1.21.1, Yarn mappings, Java 21, Fabric Loom 1.9.2. Mod id `golfgti`.
- Build: `./gradlew build` (JDK 21). The jar is `build/libs/asphalt-and-blood-<version>.jar`.

## What the user asked for, in order

1. Check the project and build the jar. Done.
2. More realistic car and interior, and crash damage physics. Done, tested in game.
3. Much heavier destruction: flying debris, rollovers, fire, explosions, deeper crushing. Done, tested in game.
4. A head unit that plays the player's own tracks, and Russian localization. Done; screen tested in game, playback
   confirmed by capturing the game's audio output (see "Testing without a sound card").
5. Twelve improvements, listed below. All have since been run in game; the pull request description records what was observed. Not yet seen: the reverse position of the gear lever (the gear engages), rain spray as distinct from the rain itself, a second player, singleplayer.
6. MP3 in the head unit (`Mp3Stream`, JLayer) and cabin acoustics (`CabinAcoustics`, `SoundSystemMixin`: a low-pass filter per playing sound, plus interior engine and cabin-drone loops). Measured from the audio capture, not listened to.

## The twelve items of the last request and their status

"Tested" means seen working in a running client and server in this session.

Fix what breaks the illusion
- Occupants turn with a rolling car and the first-person camera rolls. `EntityRenderDispatcherMixin` seats the
  passenger in the body frame (see version 1.2.0 below), `CameraMixin` rolls the view, `GolfEntity.getPassengerAttachmentPos` keeps the
  head where it belongs. First-person roll was filmed and looks right. The third-person view of an occupant in
  an overturned car was NOT seen yet (the test villager was thrown out because it had no belt). `Belts` was
  added to the entity NBT so that `summon ... {Belts:1,Passengers:[{id:"minecraft:villager",NoAI:1b}]}` with
  sideways `Motion` into a wall gives a belted passenger in a car on its roof: do that and look.
- Flat tyres are drawn squashed (`CarMesh.drawFlatTyre`, mesh part `tyre`), the corner sags. Tested.
- Reverse gear moved to beyond first, left and forward (`GEAR_CELLS` in `GolfRenderer`). Not looked at in game.
- Sounds: all regenerated after a measured audit (`tools/gen_sounds.py`), seven new ones (stall, grind, belt,
  scrape, burst, wind, gravel). Captured in-game audio shows a 30 Hz firing tone at idle, 220 Hz at the limiter,
  the 400/500 Hz horn, silence with the engine off, no clipping. Nobody has listened to them with ears.

Driving feel
- Manual clutch (toggle K, pedal G), stalling and bump starting. Tested: gear refused without the pedal,
  pulling away, stalling when braked to a stop in gear, stalling when started in gear. Bump start not tested.
- Per-wheel suspension: each wheel follows the ground, the body takes terrain roll and dips on landing
  (`clientTick`, `wheelTravel`, `terrainRoll`, `heave`). Compiles; not judged visually on kerbs yet.
- Surfaces: `GolfEntity.Surface` (road, dirt, gravel, sand, snow, slick, ice) sets grip and rolling drag; dust,
  snow and rain spray particles, step-sound tyre roar, gravel and wind loops, skid marks (`SkidMarks`). Coasting
  on sand against stone was measured on the server. Particles and skid marks were NOT looked at.
- Wear and gauges: coolant temperature (dashboard needle and HUD gauge), brake fade, tyre wear with blow-outs,
  five new HUD lamps in a row above the cluster (oil, coolant, brake, belt, tyre). The HUD gauge was seen;
  the lamps, overheating and tyre wear were NOT tested.

Destruction
- Driving through fences, glass panes, glass, leaves and plants (`smashThrough`, `SmashPayload`). Tested from
  the driver's seat and with driverless cars; no "moved wrongly" warnings.
- Loose parts: bonnet, doors and tailgate flap on their hinges, bumpers and exhaust drag, mirrors and exhaust
  drop off as debris (`LOOSE` tracker, `L_*` flags). A parked car with everything loose was seen. Flapping at
  speed, the bonnet tearing off above 86 km/h and the dragging sparks were NOT seen.
- Dirt and scratches: overlay passes with `dirt.png` and `scratches.png` (`CarMesh.drawGrime`). Seen at full
  strength and after a real slide. Dirt building up while driving and washing off in rain was NOT tested.
- Seat belts (key O) reduce injury to 35%; unbelted occupants are thrown out of heavy crashes and rolls. A
  villager was thrown out as expected. A survival-mode player, the belt visuals (`belt_worn_0..3`) and the belt
  lamp were NOT tested.

Version 1.2.0 (all run in game, see the pull request for what was observed)
- Gear lever by hand: `GearLever` (client). `GolfRenderer.drawGearLever` reports where the knob is relative to the
  eye; aimed at and with the attack key held, `EntityLookMixin` hands mouse movement to `GearLever.drag`, which
  moves the lever through the gate and calls `GolfEntity.selectGear` / `gearGate`. The shift up / down keys are
  gone. `ClientPreAttackCallback` keeps the click from hitting anything, the car itself included.
- Mirrors: `MirrorRenderer`. The glass quads are the parts `mirror_l_glass`, `mirror_r_glass`, `mirror_in_glass`
  (turned towards the driver's eye by `mirror_glass` in the generator). Before each frame one visible mirror is
  redrawn: the camera goes to the eye's reflection behind the glass (`CameraMixin`), looking square through it
  with an off-centre frustum whose near plane is the glass (`GameRendererMixin.getBasicProjectionMatrix`), into a
  small framebuffer, in the game's own panorama mode. Chunk culling loops for ever on an off-centre frustum, so
  the second projection the game asks for per pass is a centred one of the same reach. Not live in third
  person, from outside, or with Fabulous graphics.
- Occupants are drawn in the frame of the body shell (`GolfRenderer.applyBodyFrame`, shared by the car, its
  occupants and the mirrors), sitting on the cushion heights in `EntityRenderDispatcherMixin`, scaled to clear the
  headlining and squashed under a crushed roof. Before, they were only turned with a rolled car and sat low
  enough for their feet to go through the floor. The first-person camera still rides the entity position, not
  the body frame: on a slope the view does not pitch with the car.
- Number plates have a black backing: their back faces showed through the culled bumper skin from below.

Version 1.3.1 (all three seen in game)
- White specks under the dashboard: the fascia runs down to the floor but its atlas panel `P_DASHFACE` ends at
  y = 0.40, so the lowest rows sampled the neighbouring panel, the front number plate. The projection is clamped.
- Rain in the cabin: `WorldRendererMixin` redirects the height the game draws each rain column down to
  (`World.getTopY` in `renderWeather`) so that columns over a car stop at its roof, and drops the splash particles
  of `tickRainSplashing` that would land under a car.
- Wipers: `render/WindscreenRain`. A 40 x 16 grid of wetness per car over the windscreen (points from the `screen`
  anchor), drawn with `textures/entity/drops.png` (`tools/gen_damage.py`); cells swept by a blade between two
  frames are cleared (blade angle from `wiperAngle`, blade extent from the `wiper_blade` anchor). Client-side only,
  each viewer has their own drops. The rear window and side glass stay dry.

Version 1.3.0
- Seen in game: wreckage can be stood on and is pushed by a player; key cutting and locking ("The car is locked");
  spare wheel fitted in creative; the fuel pump (20 to 25 l); head unit with playlist and shuffle buttons, the clock
  and a click on the seek bar (0:04 to 0:38 of 1:00); with two clients on one server, a passenger's client was sent
  a 10 MB track it lacked (byte-identical), and a crash with both aboard left both seated with no errors; the door glass wound down with V.
- Compiled but NOT seen or heard in game: echo in enclosed spaces (`CabinAcoustics.listen` / `tuneRoom`, an EFX
  reverb on an auxiliary send), the blown-exhaust loop, pad wear and brake pads, tyre set, coolant, the jack check in
  survival,
  `feelForGround` for driverless cars, `MAY_SMASH` (no predicted block smashing when the server would
  refuse), queued track uploads (a second track asked for while the first was still uploading used to be dropped).
- Still never tested: singleplayer, rain spray, loose parts tearing off, the built jar in a normal launcher.
- `TrackRelay` keeps up to three tracks in server memory (16 MB each) for ten minutes.

Fixes made earlier at the very end of a session (they compile):
- seat belt key changed from L to O (L is vanilla's advancements key and opened that screen);
- `GameRendererMixin` hides the floating first-person hand while seated in the car;
- occupants sit lower under a crushed roof (a head was poking through a flattened roof);
- car sound loops are placed ahead of a listener who is inside the car (the engine was all in the right ear);
- `Belts` saved in NBT.
The first thing to do in a new session is to start the game and check that these three mixins apply without an
injection error, then go through the NOT tested points above.

## Known rough edges

- Debris lies for twenty minutes, is solid once at rest (`isCollidable`), is knocked on by cars and salvaged by using it. Compiled, not yet seen in game.
- `door_l_center` / `door_r_center` anchors are the centres of the doors alone (they used to include the mirror).
- The head unit shares only file names between players. MP3 is decoded by the bundled JLayer library (LGPL).
- Server-simulated (driverless) cars now sample the ground under each wheel (`feelForGround`) for traction; the lean itself is client-side animation as for any car. Compiled, not yet seen in game.
- A client that predicts a smashed block is corrected by the server if `mobGriefing` is off, which shows as a hiccup.

## Code map

Common (`src/main/java/dev/golfgti`)
- `entity/GolfEntity.java` (about 2,500 lines): everything about the car. Sections are marked with comment
  rules: state access, tick, physics (`simulate`, `simulateTumble`, `detectImpact`, `vault`, `smashThrough`),
  server (`serverTick`, `tickWear`, `tickDamage`), crash damage (`applyImpact`, `spawnDebris`, `shed`, `explode`,
  `repair`), client (`clientTick`, `spawnEffects`), interaction, passengers, persistence.
  The driver's client simulates the car and sends `CarStatePayload` every tick; the server owns switches,
  damage, parts, fire, wear. Client hooks are static fields set in `GolfGtiClient` (`clientStateSender`,
  `clientImpactSender`, `clientActionSender`, `clientSmashSender`, `clientSkid`, `clientScrape`).
- `entity/DebrisEntity.java`: torn-off panels, wheels, mirrors, exhaust.
- `net/`: `CarStatePayload`, `CarActionPayload` (switches; `SEATBELT` is the one action any occupant may send),
  `CarImpactPayload`, `CrashFxPayload` (server to client), `RadioPayload`, `SmashPayload`.
- `GolfGti.java`: registration and server packet handlers.

Client (`src/client/java/dev/golfgti/client`)
- `render/GolfRenderer.java`, `render/CarMesh.java` (mesh loading and all drawing helpers), `render/CrashDeform.java`
  (per-vertex crush), `render/DebrisRenderer.java`, `render/CrashFx.java`, `render/ShardParticle.java`,
  `render/SkidMarks.java`, `render/RollTransform.java`, `render/SmokeParticle.java`.
- `radio/`: `HeadUnitScreen`, `RadioPlayer`, `RadioSound`, `TrackLibrary`.
- `DriverControls.java` (keys), `GearLever.java` (the lever in the hand), `DashHud.java`, `CarSounds.java`, `mixin/`;
  `render/MirrorRenderer.java` (live mirrors).

Generated assets (never edit the outputs by hand)
- `tools/gen_assets.py`: mesh `models/entity/golf_gti.json` (named parts and anchors), both 2048 atlases, HUD sheet,
  icons, previews in `tools/out/`. It checks its own export (`verify_export`). The renderer relies on these
  part names: `body_paint`, `body`, `glass`, panels `bonnet`, `bumper_front`, `bumper_rear`, `door_l`, `door_r`,
  `hatch` (each with optional `_paint`, `_glass` and a `_center` anchor), `wheel`, `wheel_bare`, `tyre`, `brake`,
  `mirror_l`, `mirror_r`, `exhaust`, `belt_worn_0..3`, `steering`, `wiper`, needles, `gear_lever`, `handbrake`,
  pedals, and lamp overlays `lt_*`, `beam_*`. Hinge anchors: `bonnet_hinge`, `hatch_hinge`, `door_l_hinge`,
  `door_r_hinge`, `exhaust_mount`. Seat, axle and exhaust constants in `GolfEntity` mirror the generator.
- `tools/gen_damage.py`: `cracks.png`, `scratches.png`, `dirt.png`, shard particle textures.
- `tools/gen_sounds.py`: every `.ogg` (needs numpy and ffmpeg with libvorbis).
- Python: `uv venv .venv && uv pip install --python .venv/bin/python -r tools/requirements.txt` (numpy and Pillow are
  pinned to the versions the output was verified with; Python 3.12).
- `tools/regen_all.py` is the entry point: `--list`, `--only a,b`, `--sounds`, `--check` (CI's `generated-assets` job).
  Order matters (assets, fleet, customs, collision, ... customs_lang). Verified on numpy 2.5.5 / Pillow 13.0.0: every
  generator except the sound ones reproduces the committed files byte for byte, apart from the files in `KNOWN_STALE`
  (five fleet item icons, `saloon_customs.json`, `estate_customs.json`, `customs_workbench.png`, `customs_bg.png`,
  `customs_icons.png`), which were committed from older script versions; the scripts themselves are deterministic and
  give the same bytes on Pillow 10 to 13. Sounds are not byte-reproducible (the Ogg encoder differs by build), so
  `--check` skips them. The block tags `mineable/pickaxe.json` and `axe.json` are written by `gen_items.py`.

## How the mod was tested (reproducible)

- JDK 21 from Adoptium unpacked to `/tmp/jdk`; `apt-get install xvfb xdotool libgl1-mesa-dri mesa-utils imagemagick`.
- Server: put `eula=true` in `run/eula.txt`; `run/server.properties` with `online-mode=false`,
  `level-type=minecraft\:flat`, `enable-rcon=true`, `rcon.password=test`, `rcon.port=25575`. Start with
  `./gradlew runServer --args="nogui"`. Commands are sent over RCON with a 30-line Python client.
- Client: `Xvfb :99 -screen 0 1280x720x24`, then
  `DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 ./gradlew runClient --args="--username Driver --quickPlayMultiplayer localhost:25565 --width 1280 --height 720"`.
  Keys are pressed with `xdotool`, screenshots taken with `import -window root`, films with `ffmpeg -f x11grab`.
- Driverless crash tests: `summon golfgti:golf_gti x y z {Switches:0,Motion:[0.0d,0.0d,2.2d]}` (2.2 blocks per
  tick is 160 km/h), then `data get entity ... Damage|BrokenParts|Loose|Roll|Char|EngineHealth`.
  `Damage` packs seven zones, eight bits each (front L, front R, rear L, rear R, side L, side R, roof).
  The flat test world is grass, which now counts as dirt: lay stone for speed tests.
- Read the state of the car the test player sits in with `execute as Driver on vehicle run data get entity @s <path>`.
- Testing without a sound card: OpenAL Soft can write to a file. Start the client with `ALSOFT_DRIVERS=wave` and
  `ALSOFT_CONF` pointing at a file containing `[general]` `drivers = wave` and `[wave]` `file = /tmp/game_audio.wav`.
  The file is 32-bit float stereo; analyse its tail with numpy.

## Ideas the user was offered and has not asked for

More cars (16V, base model, Mk1), customisation (plates, wheels, lowering, sunroof), ownership (keys, fuel pump
block, jack and spare wheel, workbench), head unit playlists, seek bar and streaming tracks to other players.

## Fleet (v1.4.0)

- Eight more vehicles (saloon, estate, coupe, pickup, crew_pickup, box_truck, dump_truck, bulldozer), all `GolfEntity` with a different `VehicleSpec` (`entity/VehicleSpec.java`). The Golf's spec is written out in Java; the rest are read from `data/golfgti/fleet.json`.
- `tools/gen_fleet.py` owns the fleet's meshes, atlas (`fleet.png`, `fleet_paint.png`), icons, item models, recipes, lang entries and `fleet.json`. Its meshes are far simpler than the Golf's (about 1,500 quads against 9,000).
- `CarMesh` holds one mesh per vehicle; `CarMesh.select(car)` picks the one drawn from. Anything that reads anchors outside `GolfRenderer.render` must select first.
- Mesh additions: `wheel_rear` (twin wheels), `wheels.4+` (second rear axle, shares the state of wheels 2 and 3), `tool` / `tool_paint` with `tool_pivot`, `tool_rest`, `tool_active`, `track_pad` with `track` and `track_pitch`, and the anchors `pane_split`, `crumple`, `bumper_lamp_z`.
- `F_TOOL` switch (key R, `CarActionPayload.TOOL`): dozer blade down (cuts `shovel_mineable` blocks through the existing smash path) or tipper body up (empties the load behind).
- Checked in-game under Xvfb with a dev server and client: all nine render, lorry and coupe drive, the dozer cuts a two-high dirt bank and drops the dirt, the tipper raises and empties. Not checked: crash damage, debris, mirrors, rain, wipers and belts on the new vehicles; the dozer slewing; multiplayer with a second client.
- Known limits: only the cab hitbox of long vehicles collides with entities; rear doors are not separate panels; the tracks do not counter-rotate when slewing.

## Real counterparts (v1.5.0)

- The eight fleet vehicles are now modelled on real ones: saloon = Mercedes-Benz 190 E 2.0 (W201), estate = Volvo 240 estate (B230F), coupe = Porsche 944 S2, pickup = Toyota Hilux N50 2WD (22R) (replaced in 1.11.0 by a 2000 Dodge Ram 1500, see below), crew_pickup = Land Rover Defender 130 crew cab (200Tdi), box_truck = Mercedes-Benz 814 (LK), dump_truck = KrAZ-256B, bulldozer = Caterpillar D7G. Registry ids are unchanged; only names, shapes and figures changed.
- `FLEET` in `tools/gen_fleet.py` holds the real figures: dimensions in metres, `spec` with mass, idle, red line, a torque curve in N·m drawn through the factory's peak torque and peak power, gear ratios, final drive, tyre radius, drag area, turning radius, tank, engine size and fuel. `spec_of` turns them into `fleet.json`.
- `VehicleSpec` gained an own torque curve (`curve`, `idle`, `redline`), `topGear` (the D7G has three), `fuelIdle` / `fuelPower`, and `rpm()` now maps the Golf's engine speeds onto each engine's idle-to-red-line range (`rpmSpan()` for differences).
- Mesh additions: `pod`, `pod_paint`, `pod_lt` with `pod_hinge` and `pod_angle` (the 944's pop-up lamps, raised while the dipped beam is on), and `kmh_max` / `rpm_max` for the dial scales.
- Sources and confidence: power, torque, weights, tanks, top speeds and the car gearboxes were checked against published figures. The gear ratios and axle ratio of the 814, the Hilux gearbox and final drive, and several overhangs and heights are from memory or estimated, as are the D7G ratios, which are derived from its travel speeds (3.7 / 6.5 / 10 km/h at 2,000 rpm). The 814's torque is taken as 402 N·m; one source gives a higher figure.
- Checked in-game: all nine render; the 944's lamps rise at night; the 190 E reached about 140 km/h in 20 s and fifth gear; the KrAZ settled at about 62 km/h in fifth; the D7G stays in three gears and slews; the KrAZ body raises. Not checked: the D7G's top speed, fuel use, crash damage and debris on the new shapes, a second client.

## Fleet bodywork (v1.6.0)

- `tools/gen_fleet.py` `loft` now builds each section from a dense profile (rolled-under sill, crease, rounded shoulder, glass, cant rail, crowned top), and `warp` bows and rakes nose and tail afterwards. `ring(z)` still returns the four key points; `B.skin(z, y)` follows the real surface and is what details should be placed with.
- Paint is shaded per vertex: `paint(..., bright=)` picks a brightness along the ramp in `fleet_paint.png` (`shade_of`). The art is drawn at `K = 2` pixels per unit into a 2048 px atlas.
- Wheels have a set-back face with cut-out openings and a brake disc behind; glass has rubbers; bonnets and boot lids have shut lines; cars have a scuttle panel.
- About 4,000 to 5,000 quads per vehicle now (Golf: 9,000).
- Checked in-game beside the Golf at eye level, front and rear, all nine; the 944's lamps still rise; a cockpit view; the tipper. Assets can be hot-reloaded in a dev client by copying them into `build/resources/main` and pressing F3+T.

## Shell tearing (v1.7.0, Golf only)

- `PARTS` gained `P_FRONT_CLIP`, `P_REAR_CLIP`, `P_ROOF` (bits 25 to 27). `VehicleSpec` has `tears` and the planes `cutFront`, `cutRear`, `cutRoof`, `cutLining` (`"cuts"` in the Golf's spec; the fleet has none and never tears).
- Server: `GolfEntity.tearShell(section, thrown, force)` spawns a `DebrisEntity` of kind `FRONT_CLIP` / `REAR_CLIP` / `ROOF` carrying the car's parts mask and crush (`setShell`), marks what went with it as lost, and applies the consequences (engine dead, tank gone, rear passengers and boot thrown out). Triggers sit at the end of `applyImpact`, in `explode()` and in the explosion branch of `damage()`. `repair()` keeps torn sections torn; `refit()` (iron block) restores one.
- `damage()` also routes projectiles (glass), mobs (`batter`), tools (`smash`) and blades (`slash`) into damage instead of the pick-up counter. `onStruckByLightning` is overridden.
- Client: `CarMesh` splits `body_paint`, `body` and `glass` quads at the two planes on load and classifies every quad by section; `setCut(mask)` leaves sections out for the car, `setOnly(section)` draws one for wreckage (`DebrisRenderer.drawShell`). Anything drawn outside `GolfRenderer.render` must leave both at 0.
- Checked in-game: each section missing alone and all together; a wall at about 120 km/h (front clip off, crumpled, car on fire) and at 180 km/h (all three sections as wreckage); TNT behind the car (rear clip); a pickaxe on the side (glass, mirror, dents, door off); a sword (tyre); an iron block (roof back). Not checked: the roof peeling in a rollover, a broadside, lightning, mobs, arrows, saved worlds reloading torn cars, a second client.
- Known limits: the rear clip keeps the stretch of roof above it, so a car that has lost only its roof still has a hoop over the back seat; door window frames stay on the doors; the hitbox and mass do not shrink with the car.

## 1.8.0: Golf Customs

- `tuning/Tuning.java` is the whole catalogue: slots, options, prices and what each does to the physics. A car carries
  it as one long (`Mods` in NBT, three bits a slot); `GolfEntity.getMods()` is read by `simulate()`, the renderer and
  the sounds. `tuning/Customs.java` is the server-side till; `block/CustomsWorkbenchBlock` opens the sheet
  (`OpenCustomsPayload`), `client/CustomsScreen` is the sheet and sends `TunePayload` orders.
- While the sheet is open the client sets `previewing`/`previewMods`/`previewColor` on the car, so the car in the
  world wears the preview too; `getFittedMods()` is what is really there.
- Parts: `tools/gen_customs.py` writes `models/entity/golf_customs.json` and its atlas; `CarMesh.loadCustoms` adds
  them to the Golf's parts as `mod_<part>`. They are drawn with `CarMesh.CUSTOMS` / `CUSTOMS_PAINT` after everything
  that uses the Golf's own atlas (one buffer at a time: see the order in `GolfRenderer.render`). Finishes and liveries
  are overlays mapped by position in `CarMesh.drawOverlay`.
- Art, block models, recipes: `tools/gen_customs_art.py`. Sounds: `tools/gen_customs_sounds.py`. Language and
  `sounds.json` entries: `tools/gen_customs_lang.py`.
- Checked in-game under Xvfb (dev server and client): every body part, wheel, finish, livery, neon and tint renders;
  the sheet opens from the workbench, previews, buys with emeralds in survival (and refuses when short), is free in
  creative; the captured audio shows the workshop sounds playing. Not checked: how the performance parts feel on the
  road (the multipliers are applied in `simulate()` but nobody has driven them), the turbo and exhaust sounds while
  driving, the three horns, custom parts on a crashed or torn car, a second client, and the sounds by ear.
- Known gaps: wreckage of a torn-off custom bumper is drawn as the standard one (closed in 1.14.0); rim colour on the standard alloys
  tints the whole rim; the order sheet is laid out for GUI scales 2 and 3 at 16:9.

## 1.9.0: the Porsche 944 in detail, and in the workshop

- `tools/gen_fleet.py` models the 944 S2 (`coupe`) far more closely than the rest of the fleet: see `details_944` and
  the 944-only interior code. Its shell dimensions and running gear are unchanged.
- `Tuning.fits(spec)` says which cars the workshop takes: the Golf and the 944. A car's parts are in
  `models/entity/<id>_customs.json` (`golf_customs.json` for the Golf); `CarMesh.loadCustoms` loads whichever exist.
- `tools/gen_customs.py` fits the 944's parts to its mesh as `gen_fleet.py` wrote it (class `Stock` measures bumper
  plans, sill width, deck and bonnet heights), so run it after `gen_fleet.py` whenever the 944's shape changes. Its
  file carries the anchor `additive`: the bumper options are drawn beside the standard bumpers, not instead of them.
- `Tuning.stats(spec, mods)` gives the bars of the order sheet; the 944 starts above the Golf.
- Verified only by `./gradlew build` and by offline renders (`tools/out/fleet_coupe_*.png` from `gen_fleet.py`, and a
  throwaway flat-shaded render of the customs parts on the 944). At the owner's request nothing here was run in
  Minecraft: the 944's new model, its parts in the workshop and the order sheet on a 944 are all unchecked in-game.

## 1.10.0: the Mercedes-Benz 190 E in detail, and in the workshop

- `tools/gen_fleet.py` models the 190 E (`saloon`) to the 944's level: see `details_190e` and the saloon's interior
  code. The 944's helpers it shares (`brake_944`, `cluster_944`, `pedals_944`, `plate9`) took parameters; the
  high-density art of both cars is packed by a max-rects packer into rows 790-2048 of the fleet atlas (14% free).
  Every other vehicle's geometry and anchors were compared with the previous commit and are identical.
- `tools/gen_customs.py`: `FITTED = ("coupe", "saloon")` lists the fleet cars that get workshop parts; `fitted()`
  builds them from the car's own mesh. Add an id there and to `Tuning.fits` to take in another car.
- Verified only by `./gradlew build` and offline renders, as for 1.9.0; nothing about the 190 E has been run in
  Minecraft.

## 1.11.0: Dodge Ram in place of the Hilux, off-road tuning, workshop repairs

- `pickup` is now a 2000 Dodge Ram 1500 regular cab 4x4 (5.9 V8, NV3500, all-wheel `drive`), modelled in
  `tools/gen_fleet.py` to the level of the 944 and 190 E (`details_ram`, `VIEWS_RAM`). The id, item and recipe are
  the Hilux's. Its mesh carries the anchor `bed` (bulkhead z, tailgate z, floor y, rail y, inner half-width). The
  fleet atlas grew to 2048x4096 to hold its art; every other vehicle's geometry and anchors are identical to before.
- `Tuning.offroader(spec)` marks a vehicle that is tuned as an off-road truck. For it the suspension slot holds lift
  kits (`rideDrop` is negative; the renderer scales the wheels up by half the lift), the tyre slot has mud tyres,
  `Tuning.offroad(spec, mods)` adds to `spec.offroad`, the spoiler slot is gear in the bed (drawn on the body: anchor
  `bed` in `pickup_customs.json`), and `Tuning.variant` gives the slots their own option names
  (`golfgti.customs.<slot>_offroad.N`; engines are named per vehicle, `engine_<id>`). `stats()` returns a fifth
  value for it. Parts: `fitted_offroad` in `tools/gen_customs.py`.
- Repair: `GolfEntity.repairCost()` (from tracked data, so the client shows the same price) and `workshopRepair()`;
  ordered with `TunePayload.REPAIR`, first row of the sheet.
- Verified only by `./gradlew build` and offline renders. Nothing in this version has been run in Minecraft: the Ram,
  its parts, lift kits and wheel scaling, the repair order and the 4096-high atlas are all unchecked in-game.

## 1.11.1: the proving ground

- `tools/gen_proving_ground.py` draws the site into a grid and writes it as fill commands to
  `data/golfgti/function/proving_ground.mcfunction` (run with `/function golfgti:proving_ground`) and as a plan to
  `docs/proving_ground.png`. Edit the generator, not the function. It relies on `GolfEntity.surfaceUnder` for what
  each strip of ground does, and on wooden fences being smashable for the cones.
- Not run in Minecraft: the command syntax, block states and whether every chunk of the site is loaded when the
  function runs are unchecked.

## 1.12.0: the rest of the fleet in detail, and in the workshop

**Nothing in this version was run in Minecraft.** It was verified only with `./gradlew build` (JDK 21) and the offline
renders `tools/gen_fleet.py` writes to `tools/out/`. Everything below needs a look in the game.

Models (`tools/gen_fleet.py`):
- Shared helpers the five vehicles are built from: `cabin_art` / `cabin_fleet` (dashboard, dials via `cluster_art_fleet`
  and table `CLF`, door cards, seats, pedals, column), `wheel_art_fleet`, `tread_art`, `drum_brake`, `leaf_spring`,
  `coil_spring`, `damper`, `silencer`, `ladder_frame`, `lorry_gear`, `badge`, `plate_art`, `strip_art`, `chequer_art`.
- Per vehicle an `art_*`, `details_*` (FLEET key `extras`), `interior_*` (`interior_fn`), `brake_*` (`brake_fn`) and a
  `VIEWS_*` set (`views`): `240` (estate), `defender` (crew_pickup), `814` (box_truck), `kraz` (dump_truck), `d7g`
  (bulldozer). Close-ups: `python3 tools/gen_fleet.py <id> --views=front34,dash,...`.
- The bulldozer has no lofted shell: `bulldozer()` hands its dimensions to `details_d7g` and calls `station_d7g` in
  place of `dozer_station` (kept as the fallback).
- Ids, FLEET dimensions and specs, part names and anchors are unchanged. `crew_pickup` gained the anchor
  `bed = [z_front, z_rear, floor_y, rail_top_y, inner_half_width]`. The `dial_*` anchors moved with the new dashboards,
  and `bonnet_center` / `exhaust_center` follow the parts' bounds. `data/golfgti/fleet.json` must not change for a
  model edit: check it with `git diff` (a part poking past the old bounds moves nose/tail/half_width; the D7G's
  drawbar jaws were shortened for this reason).
- Quads: estate 7053, crew_pickup 6762, box_truck 6428, dump_truck 5458, bulldozer 2280 (plus its track pads).
  The detailed-art block of the 2048x4096 atlas is 9 % free: the next vehicle's art will need a taller atlas or
  smaller `k` values.
- After every vehicle the other meshes were compared with the previous commit, geometry and anchors, ignoring atlas
  coordinates: identical each time.

Workshop:
- `Tuning.fits` takes the whole fleet. `Tuning.offroader` (pickup, crew_pickup), `Tuning.truck` (box_truck,
  dump_truck), `Tuning.dozer` (tracked). `Tuning.applies(spec, slot)` hides slots (the dozer: wheels, rim colour,
  tyres, suspension, skirts; lorries: rim colour), `Tuning.slots(spec)` is what `CustomsScreen` lists, and
  `Tuning.options(spec, slot)` is the per-vehicle option count `Customs` validates orders against (1 for a hidden
  slot, so the server refuses it). Names: `Tuning.variant` picks the `estate`, `defender`, `offroad`, `truck` and
  `dozer` sets of `tools/gen_customs_lang.py`.
- Parts (`tools/gen_customs.py`, FITTED): `fitted(..., estate_roof)`, `defender`, `lorry`, `dozer`. Anchors of a
  `*_customs.json` are flags read by `CarMesh`: `additive` (parts beside the standard bumpers), `bed` (spoiler slot on
  the body), `tool_livery` (part liveries ride on the tipper body), `tool_front` (front slot rides on the blade),
  `roof` (bonnet slot stands on the cab roof or canopy and stays when the bonnet is lifted or lost).
- Twin rear wheels: `GolfRenderer.drawWheels` draws the customs model's rear rim and tyre parts (`rim_N_rear`,
  `tyre_rear`) at the rear axle and on `wheels.4+` (the KrAZ's third axle); `lorry_wheels` builds them.
- Liveries on lorries and the dozer are parts (`mod_livery_N`), not textures; `Tuning.options` caps them at 3.

To check in the game, in rough order of risk: alloys and trims on the 814's twin rears and both KrAZ rear axles
(offset, spin); the workshop sheet for the D7G (five slots absent, option counts, prices); blade fittings following
the blade as it lowers; tipper liveries following the body as it tips; air horns and lamp bars staying on the roof
with the bonnet open; the forestry screens (the `mesh` tile may read as solid); z-fighting of decals standing 1-4 mm
off panels (engine doors and guard on the D7G, the 814's box lettering); dial needles on all five new instrument
panels; seat and camera positions against the new interiors; the Defender's `bed` anchor (nothing reads it yet);
lift kits and tyre sizes on the lorries; frame rate with several 7000-quad vehicles in view.

## 1.12.1: review fixes to 1.12.0

- The Volvo's engine row was shown as the raw key `golfgti.customs.slot.engine_estate`: `Tuning.nameKey` renamed every
  slot whose variant is `estate`, and the engine's variant is the vehicle id. Only the spoiler slot is renamed now.
- What rides on the tool (a tipper's part livery, a blade's fittings, the paint finish over `tool_paint`) was drawn
  with the crash deformation while the tool itself is drawn unbent, so on a damaged lorry or dozer it would have
  parted from the tool. `GolfRenderer.unbend` sets the deformation aside for those draws.
- Checked by script rather than in the game: every vehicle, slot and option has its English and Russian name and,
  where the slot is a part, its mesh in `<id>_customs.json` (rear pairs for twin wheels included); the Golf, 944,
  190 E and Ram meshes are identical to 1.11.1. (The built jar used to be committed in `dist/`; it is now published through GitHub Releases and `dist/` is ignored.)
- Found and left alone: `fleet.json` did change in 1.12.0 against the note above (estate tail and half width by
  3 mm, crew_pickup nose by 7 mm, and the Defender's exhaust anchor, now at its side exit). Regenerating the assets
  in this sandbox changes a few hundred pixels in `fleet.png`, `livery_4.png` and two item icons, so they were built
  from older script versions (see `KNOWN_STALE` in `tools/regen_all.py`); the generators themselves are deterministic.

## 1.13.0: collision by outline, the crawler crushes, Killdozer armour

**Not run in Minecraft**, like everything since 1.9.0: built, and the data checked by script.

- `tools/gen_collision.py` measures each mesh (rods, posts, mirrors and stacks left out) and writes
  `data/golfgti/collision.json`; `VehicleSpec.outline` holds it as slices `[z0, z1, half width, top]`. **Run it after
  any change to a vehicle's mesh.** The square hitbox (`width`, `height`) is unchanged and still does the stepping.
- `GolfEntity.limitByOverhangs` collides every slice with blocks (band from 1.15 up to the slice's top, never less
  than 1.5; the box is the slice turned to the heading), replacing the fixed `probes`. `keepClear()` eases living
  things out of the outline (server: creatures; client: its own player). `outlineHit()` is the ray test that
  `client/OutlinePick` uses, from a new injection at the return of `GameRenderer.updateCrosshairTarget`, to make
  the whole vehicle the crosshair's target. `GolfRenderer` draws the outline when hitboxes are shown.
- `GolfEntity.crushes()`: a tracked vehicle with its engine running breaks every block in its outline's way that has
  a hardness (not fluids, not unbreakable ones), up to the height of the slice over it, through the existing
  `smashThrough` / `SmashPayload` path, so the mobGriefing rule and build protection still apply. Shovel-mineable
  ground is exempt unless the blade is down. Cost grows with hardness (`Smash.crush`).
- Killdozer armour: third option of the dozer's cab guard slot (`mod_spoiler_2`, atlas tile `armour`),
  `Tuning.killdozer`, `Tuning.price` (40), `Tuning.armour(spec, mods)` x3.
- To check in the game first: that cars still pass a two-block gap and park against walls without snagging when
  turning; lorries under lintels; `keepClear` near doors when getting out; using a lorry by its far end; the dozer
  through a house and a wood (frame rate, drops), and that it still climbs a dirt slope with the blade up; the view
  from the driver's seat through the armour's slits (eye height was estimated).

## 1.13.1: vehicles meet each other by outline too

- 1.13.0 left vehicle against vehicle to the game, which only stops one square hitbox at another: a bonnet went
  through a boot, and a lorry's body was thin air to traffic. `GolfEntity.limitByVehicles` (called at the end of
  `limitByOverhangs`) sweeps this vehicle's outline boxes against every nearby vehicle's (`outlineBoxes()`: the
  slices cut across into pieces about 0.5 square, so an angled vehicle is boxed closely). Overlapping already, a
  vehicle may draw away from the other's middle but not push further in.
- `shuntOtherCars` finds the vehicle that was struck by its outline, so hitting a lorry's tail damages and shoves it.
- Not run in Minecraft. To check: nose to tail contact between two cars, a car against the side and the tail of a
  lorry, two cars side by side in adjacent parking bays (they must not lock together), crash damage on both.

## 1.14.0: ragged shell tears (Golf only)

- `client/render/ShellTear.java` replaces the plane cuts in `CarMesh`: the skin and trim are cut into fine strips
  along a wandering, slanted line around each of the spec's `cuts`, and curled lips of metal (faces marked `LIP`)
  are added along every cut, drawn only where the tear is bare. Glass is not cut; a pane goes with one section.
- Six variants. `GolfRenderer` picks one from the car's UUID hash (`CarMesh.setTear`); `DebrisEntity` carries that
  seed and the car's fitted-mods mask (set in `GolfEntity` where wreckage is thrown, saved as `Tear` and `Mods`),
  so wreckage shows the matching edge and `DebrisRenderer` draws custom bumpers, bonnet and hatch/spoiler on it.
- The fleet has no `cuts` and is untouched.
- Checked only with an offline render of the real tear code on the Golf mesh (`docs/torn_ragged.png`). Not run in
  Minecraft. To check: front, rear and roof torn off on two different Golfs (edges should differ), the wreckage
  edge matching the car's, no holes in the remaining shell, custom bumpers and spoiler on torn-off clips, wreckage
  from an older world (no seed saved: standard parts).

## 1.15.0: standing on vehicles, back doors, body-coloured mirrors

- **Decks.** `tools/gen_collision.py` writes a fifth number per outline slice: the height along the middle (the
  floor of a load bed; elsewhere the same as the top). `GolfEntity.keepClear` no longer only eases creatures out of
  the outline: whoever is over it within `DECK_STEP` of the surface is held up on it (position snapped, `onGround`
  set), on the deck between the sides and on the top within 0.3 of the edge. Those on board are kept in `aboard`
  and moved by the vehicle's displacement and turn each tick (`carried*`); pressed against a bed side from inside,
  they are moved back to their last footing (`footing`) instead of out. The server does this for creatures and
  items, each client for its own player; the server only notes players as riding (so `runOver` spares them) and
  resets their floating count through `mixin/FloatingAccessor` (`golfgti.mixins.json`, the first common mixin), so
  that a server without allow-flight does not kick them.
- Checked on a dedicated dev server with armour stands on a Ram: one in the bed rests at 0.94, on the bonnet at
  1.54, on the cab roof at 2.25; all follow a move of one block and a quarter turn of the truck. Not checked: a
  player doing any of it (walking, jumping in and out, riding at speed, another player driving), mobs wandering
  off, the tipper's body raised (the deck is measured with it down).
- **Back doors.** `gen_fleet.py: split_rear_doors` (vehicles with `rear_doors=True`) moves what lies between the
  B-pillar shut line and the seam, as deep and tall as the front door, from `body`/`body_paint`/`glass` into
  `door_rl`/`door_rr` (+`_paint`, `_glass`), cutting quads at the shut lines, and gives them hinge and centre
  anchors; `fleet.json` gets `rear_door` (where along the car they are). Entity: `P_DOOR_RL/RR` (bits 28, 29),
  `L_DOOR_RL/RR` (bits 10, 11), `flap[4..5]`, `rearDoors()` masks them on vehicles without; debris kinds 13 and 14.
  The renderer's `PANELS` simply has two more entries.
- Checked: offline renders of the three cars with a door swung (`docs/rear_doors.png`); on the dev server a 190 E
  that explodes throws wreckage kinds 13 and 14 and a 944 does not. Not seen in a client: the doors drawn shut,
  swinging and as wreckage, their glass breaking with the side windows, liveries across them.
- **Mirrors.** The housings are paintwork (`mirror_l_paint`, `mirror_r_paint`) on the five cars; `GolfRenderer`
  and `DebrisRenderer` draw them with the paint. Not seen in a client.

## 1.16.0: ruptures in crushed panels, steel-backed lips, wiring (Golf only)

- `ShellTear.Rupture`: two openings per crush zone (`GolfEntity.ZONES` order), of kind `SPLIT`, `WEDGE`, `PETALS`
  or `SEAM`, each a field that is positive inside the opening (`field`). Faces near one are cut up to `cell()` and
  marked with the rupture's number in `Torn.ruptures`; the curled edge carries `RUPTURE_LIP` as well. `CarMesh`
  draws a marked face only while its rupture is closed and a lip only while it is open (`setRuptures`, bits from
  `CarMesh.ruptures(zones)`: first at crush 0.45, second at 0.72). `GolfRenderer` sets it from the car's crush,
  `DebrisRenderer` from the crush the wreckage carries.
- Lips: `Edge.tongue` gives petals their triangular length, `Edge.folds` makes the pleats at the wide end of a
  wedge (`Work.pleat`). Skin curls are painted on the side that was outside and have a steel face (in `body`, plain
  colour from `metalUv`) on the other. `wires` hangs five strands from each side of the front and rear tears.
- Which kind goes where is drawn from the variant's `Random` in `Rupture.all`; changing the order of draws there
  changes every variant.
- Mesh size: the torn Golf skin is 6,100 to 9,300 quads (1,446 untorn), the structure about 8,500 (3,519); built
  once per variant, about 50 ms each.
- Checked only with offline renders of the real code on the Golf mesh (`docs/ruptures.png`). Not run in Minecraft.
  To check: openings appearing at the two crush levels in each zone and closing again when dents are beaten out,
  the same openings on a torn-off section, no see-through gaps beside an opening, frame rate with several wrecked
  Golfs in view.
- The fleet has no `cuts`, so no ruptures either.

## 1.17.0: the 944 tears, tuning packages

- The 944 (`coupe`) has `cuts` in `tools/gen_fleet.py` and `fleet.json`: front 0.62 (door leading edge is 0.58),
  rear -0.80 (door trailing edge -0.74), waist 1.00, lining 1.38. A cut must not fall inside the doors, which are
  drawn apart from the shell. Everything else follows from `VehicleSpec.tears`, as for the Golf.
- `ShellTear.Rupture.all` scaled its heights by nothing and so assumed the Golf's waist; they are now scaled by
  `cuts[2] / 1.13`, which is 1 for the Golf (its ruptures are unchanged).
- Pop-up headlamps (`pod`) are left off the car once the front clip is gone and drawn, shut, on the clip.
  Workshop parts on torn-off panels are drawn for every car whose shell tears, not only the Golf.
- Checked: offline renders of the real `ShellTear` on the 944 mesh (`docs/porsche_944_torn.png`); on the dev server
  TNT round a 944 leaves front clip, rear clip and roof as wreckage. Not run in a client.
- Tuning packages: `Tuning.PRESETS` (data, per `Tuning.Style` of vehicle), ordered with `TunePayload.PRESET` and the
  preset's index. `Customs.order` checks the index and that the preset is offered and changes something, prices it
  from the car's own fitted parts, then fits each changed slot. `CustomsScreen` lists them under "Tuning Packages".
  Strings come from `tools/gen_customs_lang.py`. The row reuses the livery icon. Compiles; the screen has not been
  seen in a client, and the choice of parts per vehicle was made from the option names.

## 1.16.1: wreckage scatters

- Reported from a client: torn-off sections lay exactly where they came off while the body was thrown several
  blocks. Reproduced on the dev server with TNT beside a Golf (body 13.5 blocks, front clip 0).
- Causes, all in the common code (every vehicle): (1) `DebrisEntity.move` collided with the car the piece had just
  left, whose box it starts inside, and bounced back; (2) for blows from outside (`applyImpact` with `solid` false:
  shunts, blasts, mobs) `thrown` pointed against the blow; (3) the push out from the car's middle could cancel the
  throw; (4) ground friction 0.7 stopped a panel within two blocks.
- Now: `DebrisEntity.CLEARING` (12 ticks) during which wreckage neither collides with vehicles nor is knocked on by
  them; `thrown` follows the blow when the car was struck; `GolfEntity.outwards` scales the push by distance from
  the middle and drops the part against the throw; each piece gets its own speed and a turn off the line; friction
  0.86 for panels, 0.8 for sections; a blast throws a section at 0.4 to 0.9 blocks a tick by its strength.
- Checked on the dev server only (Golf, TNT at 2.5 and 3.2 blocks): the roof lands 4
  to 15 blocks off, the front clip 5.5 to 7.6 blocks along the blast, the body 11 to 13.5. Not checked: a driven
  crash (needs a client), how far pieces fly at motorway speeds, whether pieces now end up inside walls' reach.


## Race tracks and lap timing (v1.18.0)

- `tools/gen_tracks.py` builds two circuits as functions: `golfgti:race_track` (the Golf-Ring) and `golfgti:monza`.
  A circuit is a list of straights and arcs (`GOLF_RING`, `MONZA`); two straights are left as `None` and solved so
  the lap closes. To add a circuit, add a list and a `Site(...)` line in `main()`; the first and last segments must
  be the main straight, driven westwards, as the pits are painted in axis coordinates along it.
- Sites are larger than the loaded area, so the start function summons a marker, force-loads the site tile by tile
  (96 x 96) and schedules `<name>/tick`, which lays one `tile_N` per turn once its corners are loaded
  (`execute if loaded`), then runs `<name>/done`: releases the chunks, teleports whoever is near to the pit lane and
  removes the marker. Running a start function again restarts the build.
- Lap timing: blocks `timing_line` and `timing_sector` (plain blocks), read in `GolfEntity.tickTiming()` on the
  server from the block under the car's middle. State is per car and not saved. A lap needs a driver and at least
  five seconds; direction is not checked, and sectors are not required for a lap to count.
- Found while testing: the client froze for good when a player was teleported far from the car in the same tick as
  being taken out of it (`MirrorRenderer.render` drew a mirror thousands of blocks away and the game's frustum
  search never ended). `MirrorRenderer.render` now refuses a glass more than eight blocks from the eye.
- Checked in-game: both functions build completely on a flat world and release their chunks; the pit teleport; a
  lap started and finished on the line with the time in the chat; looks by day and night. Not checked: a whole lap
  driven, the sector message (the HUD was hidden), gravel slowing a car, building on uneven terrain, a second client.
- Not done: a rally stage. Hills need slab ramps, because a block-high step at speed throws a car (`vault`), and
  there are no gravel or dirt slabs for the cars to read as loose surface.

## 1.23.0: the off-roader (Mercedes-Benz G 500 4x4²)

- `tools/gen_offroad.py` (imported by `gen_fleet.py` after `gen_emergency.py`) builds `g_wagon` on the second atlas.
  Its portal axles are parts of their own, `axle_0` and `axle_1`, each with an anchor of the same name at the middle
  of its beam, and the anchor `rigid_axles` tells `CarWheels` to swing them and lean the wheels with them.
  `lt_lock_1..3` are the lit faces of the three lock switches (`CarLamps`).
- New optional keys in `fleet.json`, all read in `VehicleSpec` with defaults that leave every other vehicle as it
  was: `step` (1.0), `vault_speed` (12), `travel` (0.16), `ford` (0.9), `approach` (0), `locks` (false).
- `approach` is the important one. `CarCollision.limitByOverhangs` probes the bodywork beyond the hitbox from 1.15
  above the vehicle's feet, so on a terraced slope the nose met the second step before the hitbox had climbed the
  first. `overhangLift` raises the probes of an end by what the wheels under it have already risen, growing with
  the distance out and capped by the approach angle. `CarClient.groundHeight` gives a climber no ground where its
  ray starts inside a block, so a wall is not climbed and the nose does not lift onto it.
- The lock level is counted in the two equipment bits (`F_TOOL` = 1, `F_SIREN` = 2; `GolfEntity.lockLevel`), so no
  new tracked data. `F_SIREN` is only cleared on a driverless vehicle that has a siren.
- Workshop: `g_wagon` in `gen_customs.py` (the Ram's set measured to this body, the Defender's snorkel, a roof rack
  in the spoiler slot under the variant `wagon`), `Tuning.OWN` limits the roof and exhaust options.
- Checked in-game (dev server and client under Xvfb, seed 4242, a snowy hillside by the spawn): it renders, drives,
  climbs the hillside from (-6.5, 64, 2) heading south to y 72 where a two-block face stops it; the Defender stops
  at z 14.9 after one step. On a stone strip with one block-high step the G crossed at about 28 m/s and went on
  accelerating, the Defender at about 19 m/s was thrown and left at 2-3 m/s. The equipment key cycles the locks and
  the message shows. Not checked in-game: wading depth, the lock lamps close up, the workshop parts on the car,
  crash damage and tearing, the axles with a wheel lost, a second client.

## 1.24.0: the winch and the rally stage

- `entity/Winch.java`: the server owns the line (tracked `WINCH`, the hook as a vector, and `WINCH_TOP`, NaN while
  the line is on its drum, else the height of the edge above the hooked block or minus infinity if there is none).
  The pull is in `CarPhysics.simulate` (`winch.pull` before the overhang check, `winch.lift` after it), so it runs
  on the driver's client, or on the server for a car nobody sits in. `Winch.serverTick` lets go at the hook, when
  the hooked block is gone, the bumper is lost or the car is on its roof. Not saved: a reloaded car has its line in.
- Fitted: `VehicleSpec.winch` (`"winch": true` in `fleet.json`, the G) or an off-roader with front bumper option
  `Tuning.WINCH_BUMPER`. Key `key.golfgti.winch` (default `;`, `CarActionPayload.WINCH`); `Z` is the head unit's.
  The cable is drawn by `TowRope.drawWinch`.
- `tools/gen_rally.py` (step `rally` in `regen_all.py`) subclasses the `Site` of `gen_tracks.py` and reuses its
  `trace`, `raster` and `write`; the road's height is a per-sample profile in half blocks (`Stage.profile`), the
  ground a blend of the road's height and a hill (`Stage.ground`). `gen_tracks.write` takes its last line of chat
  from `self.arrival` if a site has one.
- A car on a bottom slab reads the block under the slab as its surface (the game looks half a block below the
  feet), which is what makes slab ramps on gravel loose going. Measured on three strips with the 190 E, six seconds
  flat out from rest: stone 103 blocks, gravel 66, andesite slabs on gravel 68.
- Checked in-game (dev server and client under Xvfb): the G hooked onto a post 23 blocks away from the foot of a
  two-block ledge, was lifted over the edge and reeled in to the post in about ten seconds, and the line let go;
  the stage builds completely; the Lancia crosses the line, climbs the first ramp flat out without being thrown,
  takes the jump and goes through the ford with its engine running.
- Found while testing: built in mid-air, the ford's gravel bed fell out of the world (there was nothing under it),
  so the bed now lies on a layer of stone.
- Not checked: a whole lap driven by hand, the sector splits, the winch on the Ram and the Defender with the winch
  bumper fitted, winching out of deep water, a second client. Laying out a site this size force-loads 576 chunks at
  once, as the circuits and the city do; on fresh terrain on a slow machine that froze the server for about a
  minute, which a default server's watchdog (60 s) does not survive.

## 1.25.0: soft ground, low range, descent control, winching vehicles

- `entity/Bog.java` holds every number of the soft-ground model as pure functions (tested in `BogTest`). `GolfEntity.bog`
  (0 to 1) is simulated with the drivetrain in `CarPhysics.simulate`, sent to the server in `CarStatePayload`, pushed
  to the other clients in the tracked `BOG` and saved. `CarPhysics.softness()` says which blocks give way;
  `Surface.MUD` is new (mud used to read as road).
- Low range, descent control and soft tyres are three bits in the machinery state (`Machinery.LOW_RANGE`, `DESCENT`,
  `AIRED_DOWN`), saved as `OffRoad`. Which vehicles have them: `low_range` (the ratio) and `airdown` in `fleet.json`.
  Low range multiplies `Gearbox.totalRatio`. The physics has no slope force, so descent control is a crawl control:
  it brakes above `Bog.DESCENT_SPEED` and gives a little throttle below it, and limits the fall speed off a ledge
  with ground within 2.3 blocks.
- Winch on a vehicle: tracked `WINCH_TARGET` (the id, negative if it is the winching vehicle that moves).
  `Winch.tickTarget` on the server moves the hooked vehicle the way `Tow.tick` moves a towed one, and cannot move
  one with a driver (its client simulates it), in which case the winching vehicle is drawn in instead.
- Keys: `key.golfgti.transfer` ('), `key.golfgti.tyre_pressure` (-). Status line in `DashHud`.
- Checked in-game: Golf, Defender and G bog from rest on mud; the G leaves on three locks, the Defender on soft
  tyres; descent control down the terraced hillside; the G drags a bogged box lorry out and rights a Defender.
- Not checked: deep snow and powder snow in game (only mud), the other clients' view of a bogged car, winching a
  vehicle up a bank, the self-pulled case against a heavier vehicle, soft tyres on the road.

## 1.26.0: rally mode, a second stage, rally fittings

- `entity/Rally.java`: a stage run per car (idle, counting down, running), driven from `CarPhysics.tickTiming` on
  the server. Blocks `stage_start` and `stage_finish` (assets and words written by `gen_rally.block_assets`).
  Times are a `PersistentState` (`golfgti_rally.dat`): stage, then player, then name and ticks.
- Pace notes are vanilla marker entities the stage's `done` function summons (`Site.write` now appends a site's
  `summons`): tags `golfgti_rally`, `golfgti_note`, `gn:<number>:<code>`; the start has `golfgti_stage`,
  `gs:<name>`. `Rally.callNote` asks for markers near the car every four ticks and reads out the next number.
  The codes and their words are `NOTES` in `gen_rally.py`; corners are graded by `grade(radius)`.
- `gen_rally.py` builds both stages from one `Stage` class with a theme (`FOREST`, `DESERT`). A stage is still a
  closed loop to `trace`; the finish is `RUN_OUT` blocks of road short of the start.
- Rally fittings: `rally_kit` in `gen_customs.py` (parts `skirts_3`, `bonnet_3`, `bonnet_3_glow`, `armour_2`,
  `armour_3`), called for the Golf (through `Stock("golf_gti")`), the 944, the 190 E and the Volvo; `Tuning.OWN`
  gives those four a fourth skirt and bonnet option. `GolfRenderer` fits `mod_armour_<n>` where a mesh has it.
- Checked in-game: the countdown, a pace note with "into", the finish with time, best and record on a short stage
  laid by hand (twice, so the record was read back); both stages build; the Lancia off the line on both; lamp
  pods, mud flaps and cages on the Golf and the 190 E.
- Not checked: a whole stage driven by hand to its finish, the sector splits in a run, a jump start, the pod's
  lamps lit, the fittings on the 944 and the Volvo, the workshop screen offering the new options, a second client.
  A vehicle with a driver cannot be moved by `/tp` (its client puts it back), which is why the finish was tested on
  a short stage.

## 1.27.0: the visual overhaul

- Renderer: `CarMesh.smooth(data)` gives every part vertex normals (faces within about 42 degrees share them),
  cached per array and used by `CarMeshDraw.emit` unless a crash deformation is bending the part. The lacquer's
  reflection is `CarMeshDraw.OVER_SHEEN` (texture `textures/entity/sheen.png` from `tools/gen_shading.py`, looked up
  by the height of the reflected eye ray) and `OVER_GLINT` (the sun), drawn by `CarCustoms.drawSheen` after the
  paint finishes; the panes get the same through `CarMeshDraw.glassSheen`. Wreckage and the trailer do not have it.
- Effects: `tools/gen_fx.py` writes every particle sprite and `particles/*.json`, the lamp halo, light pool and skid
  tread. `render/FxParticles` registers the factories. Fire, sparks and flashes draw through `FxSheet.ADDITIVE`,
  which the game only draws because `mixin/ParticleManagerAccessor` adds it to the particle manager's list of
  sheets. `render/LampGlow` queues halos and pools from `CarLamps` and draws them after the entities.
- Screens: `tools/gen_gui.py` writes `cluster.png` (512, blurred by its `.mcmeta`) and `widgets.png`; `GuiKit` and
  `SkinButton` draw the shared panels and buttons. The customs screen and its art are as they were.
- Items and blocks: `tools/pixelart.py`, `item_icons.py`, `block_art*.py`, `skin_art.py`, `skin_chars.py` are
  helpers the item, village and track generators import. The dealer's desk and the fuel pump are `nonOpaque` now
  that their models are not cubes.
- Vehicles: `tools/icon_common.py` frames and outlines every vehicle icon; the fleet's swatches are material tiles.
- Checked in-game (dev server and client under Xvfb): the sheen by day, lamps, halos and pools at night, the
  instrument cluster while driving, tyre smoke, exhaust, skid marks, the smoke of a burning wreck, a crash into a
  wall, the fireball, every block and item. Also the dealer, head unit, manual, settings and
  customs screens, and the backfire, dust, mist, droplet, mud, steam, glass and shard particles spawned by command.
  Not checked: rain spray, dust and snow thrown by a moving car, a second client.
- The saloon, coupe, estate and pickup gained bumper mouldings, lamp and plate frames, arch flares and side strips
  in `tools/gen_fleet.py`; their interiors are unchanged. Run the generators with the pinned packages in
  `tools/requirements.txt`, or `regen_all.py --check` reports differences.

## 1.28.0: Monza scenery and blood on vehicles

- Monza: `tools/gen_tracks.py` dresses the site (`Site.verges`, `walls`, `main_stands`, `terraces`, `gantry`,
  `banking`, `marshals`, denser `trees`). The road, kerbs, gravel, timing and pit lane are as before; the banking
  asserts that it does not run into the lap. Built and looked over in a dev client; no timed lap was driven.
- Blood: `tools/gen_damage.py` writes `blood_spatter.png` and `blood_soak.png` (both tile seamlessly) and a
  finer `screen_blood.png`. `CarMeshDraw.drawGrime` draws them as `GRIME_BLOOD` (spatter, from any level) and
  `GRIME_GORE` (the smear, from a heavy blow); `GolfRenderer` lays both over the paint and, after the glass, over
  the windows that are present, with `CarMeshDraw.skipPanes` keeping them off the windscreen, which
  `WindscreenRain` covers. What the server stores is unchanged. Checked on the Golf from outside only.

## 1.29.0: run over in detail, bloody tyres and their prints

- `CorpseEntity.beneath` now takes where the body lies along the car as well as across it. `struck` is the bumper
  meeting a body in the road (from 3 m/s, if it stands higher than 0.55 of the wheel radius): it is knocked on
  ahead, at most once in 30 ticks. `Impact.wheelOver` picks the one wheel over it; front and rear wheel of a side
  each crush once. `sever` takes limbs off a lying body, a limb at full squash becomes a `CHUNK`, a chunk becomes a
  splash. `shed` stops making pieces where 48 lie within six blocks. `jostle` eases overlapping bodies apart.
- Pieces have their own bounding boxes (`getDimensions`): limb 0.4 x 0.22, flesh 0.22 x 0.14, stain 0.8 x 0.06.
- `CorpseEntity.splash` leaves a `STAIN` where no body lay (four minutes; merges with one within 0.7 blocks).
  `wet` (NBT `Wet`) counts down the ticks for which blood comes off on tyres; `wetTyres` tests each wheel against
  the pool, whose radius is `pool()`, shared with `CorpseRenderer`.
- `GolfEntity.TYRE_BLOOD` (NBT `TyreBlood`) holds a byte per wheel; `BLOOD_WHEELS` now means all four. An old
  save's wheel byte in `Blood` is spread over the four. It wears off by distance in `BodyWork.tickWear`.
- Client: `CarWheels.drawTyreBlood` draws `blood_soak.png` over each tyre as `GRIME_TYRE`. `CarClient` calls
  `clientBloodTrack` for every wheel with blood on it; `SkidMarks` keeps those prints in a second layer drawn with
  `textures/effect/blood_track.png` (from `tools/gen_fx.py`).
- Checked in-game (dev server and client under Xvfb): a driverless Golf sent at 80 km/h through two zombies, a
  villager and a cow; a Golf pushed at 36 km/h over a lying body, a limb, a piece of flesh and a stain, with the
  results read back from NBT. Not checked: a driven car, vehicles other than the Golf, crawlers, alloys, rain.

## 1.29.1: tyres wear clean as the car is driven

- `GolfEntity.stepX/stepZ` give how far a car moved from one tick to the next. On the server `prevX` is no use
  for a car a player drives: its position is set between ticks by the driver's packets, so `getX() - prevX` is
  zero there. `CorpseEntity` and the tyre wear in `BodyWork.tickWear` use the step. `speed` is not used for the
  wear either: it over-reads under wheelspin.
- Wear is `TYRE_BLOOD_WEAR` 255ths per block, a soaked tyre being clean after 100 blocks. `GRIME_TYRE` draws the
  tread at the level itself and the walls at 2.5 times it; the print's strength is 1.3 times the level.
- Checked in-game with a player driving (`ride Driver mount`, keys by xdotool): a tyre level of 248 read 230,
  203, 162, 105, 38 and 0 at 14, 24, 41, 63, 89 and 119 blocks; a lying body driven over was knocked on and
  crushed and bloodied only the two tyres of its side.

## 1.30.0: gore in more detail

- `BloodTracks` (a `PersistentState` per world, `data/golfgti_blood_tracks.dat`) holds the tyre prints: at most
  6000 segments, 12000 ticks each, aged faster in rain. `BodyWork.tickWear` calls `BloodTracks.roll(car)`; new
  segments go out each tick in `BloodTrackPayload`, the whole set on join and on changing dimension. The client
  draws them in `BloodPrints`; `SkidMarks` is rubber only again.
- The top byte of `Blood` is the sills and arches now (`BLOOD_SILLS`); `CarSave` reads the byte as tyre blood only
  from a save without `TyreBlood`.
- `Wounds` (weak map, server) opens on a survivor of 1.5 or more harm: 200 to 1200 ticks of blood, slowness for
  anything but a player. `CrashDamage.underWheels` uses `Impact.wheelOver` for the living too and remembers
  which wheel hurt last, so the rear wheel is let in before the 12-tick interval.
- `Dismember` finds limbs by the names of the model's parts through `ModelPartAccessor`, so models that are not
  bipeds or quadrupeds (spider, bee, squid, frog) come apart too. `BloodParticle`, `BloodSpots` (client-only
  landing spots), `blood_pool.png` and `blood_spot.png` from `gen_fx.py`, three sounds from `gen_sounds.py`.
- Checked in-game (dev server and client under Xvfb): a driverless Golf at 80 km/h through zombies, a villager,
  a cow and a chicken threw drops and left spots, pools and prints; a zombie of 400 health survived with
  slowness for 582 ticks; spider, bee, squid and frog bodies and pieces render; prints were still there after
  a trip to the Nether and back, and after stopping and restarting the server and the client. Not checked:
  the sounds (no audio device), rain, a second client, a player driving over the living.

## 1.30.1: no cars at the car shop and the garage

- `gen_village.py` no longer puts display cars into the dealership and customs templates, and `gen_city.py` none into
  the city's showroom, forecourt and garage bay; the shopkeepers and price boards stay. `gen_city.py` still draws
  the three paint colours of the forecourt cars from its generator, so the rest of the city came out unchanged.
- Bought cars are delivered to the forecourt as before (`Dealership.deliver`). Villages and cities already made
  keep their cars.

## 1.31.0: the world reacts

- `BlockSmash.smashable` knows three more kinds (`SMASH_SIGN`, `SMASH_CRATE`, `SMASH_RAILING`); `scatter` replaces
  `breakBlock` for everything but earth, plants, leaves and what a crawler crushes: drops are thrown on with the
  car's motion, splinters are sent as `BLOCK` particles, and a column of things that stand on one another comes
  down with its foot (seven blocks at most).
- Ruts are `BloodTracks` segments whose strength is `2 * kind + weight` (`Segment.kind()`, `weight()`), so the save
  and the packet are as they were; `BloodPrints` draws them from `rut.png`, tinted. `Ground.roll` (from
  `BodyWork.tickWear`) lays them, presses snow, and drips `fuel_spill` under a leaking tank.
- `FuelSpillBlock`: scheduled ticks carry the fire (3 to 5 ticks a block, the 26 neighbours), random ticks dry it
  up. It is registered flammable so that flint and steel can light the air over it. `FuelCanisterItem.useOnBlock`
  pours `POUR` blocks away from the player. `Ground.burn` and `Ground.blast` are called from the fire tick and
  `explode`.
- `Traffic.tick` (every fifth tick, from `GolfEntity.tick`) and `Spray.tick` (every fourth, from `tickWear`) look
  for creatures by the car's own step, so they work for a car a player drives.
- `ThrownPayload` tells clients whom a car has thrown; `Ragdoll.pose` turns them in
  `LivingEntityRenderer.setupTransforms`.
- Checked in-game (dev server and client under Xvfb, a driverless Golf at 80 km/h): a lamp post, barrel, fence
  row, iron bars and flower pot were broken and their items found 15 to 25 blocks on; ruts in sand, mud and
  snow; a line of fuel burnt round a corner, up a step and to planks; one canister used by a player poured four
  blocks up to a slab and was consumed; a burning car with a holed tank left a trail of fire; a cow, a sheep, a
  pig and a villager got out of the way; a husk was thrown over the bonnet turning over. Not checked: the horn
  and a driven car (no driver in these runs), spray from a ford or a wet road, ruts in rain-wet earth, a second
  client.

## 1.32.0: weapons swung by hand

- `WeaponItem` (three `Kind`s) and `Melee` in `dev.golfgti.combat`. The client decides only that the weapon met
  someone and where: `Swordplay` (client tick) sweeps the line of sight between this tick's look and the last
  one's in five steps while attack is held, and sends `StrikePayload` (target, thrust, degrees a tick, height and
  side on the target). `ClientPreAttackCallback` swallows the game's own click with a weapon in hand.
- The server (`Melee.strike`) checks reach and line of sight, keeps its own readiness per player (the game's
  attack cooldown is reset by every hand swing, so it cannot be used), and reckons harm from `swing`, `zone`,
  `pierce` and `harm`, all unit-tested. Killing blows call `CorpseEntity.leave(..., cut)`, which takes the part
  the blow landed on; survivors get `Wounds.open`.
- Guarding is `UseAction.BLOCK` plus `ServerLivingEntityEvents.ALLOW_DAMAGE`: the blow is dealt again at a
  fraction and the item is put down first, because the game treats anything held up with that action as a full
  shield. Difficulty scaling is undone before the blow is dealt again (`Melee.unscaled`).
- `HeldItemRendererMixin` brings the weapon up and leans it while attack is held (`Swordplay.pose`).
- Checked in-game (dev server and client under Xvfb, mouse by xdotool): a longsword thrust took 5.9 and a cut
  10.3 off a husk and lamed it; an axe swing at the neck of a zombie left a body without a head and the head
  beside it; against a husk in iron a sword cut did 3.4 and a mace blow 5.6; guarding against a husk for five
  seconds left 13.7 health where not guarding left 8. Not checked: the stun, the disarming, the half-sword
  thrust, players fighting each other, a second client. Guarding has no pose of its own in first person.

## 1.33.0: the weapons of today, and no jack

- The three `WeaponItem.Kind`s are renamed and redrawn, ids included: `longsword` is `machete`, `battle_axe` is
  `fire_axe`, `flanged_mace` is `sledgehammer`. The numbers and the fighting are as they were; the thrust from the
  guard (`fromGuard`, once `halfSword`) is the machete's. Worlds saved with the old ids lose those items.
- The sledgehammer is an iron block on two sticks. Icons are drawn in `tools/item_icons.py`, as before.
- The jack is gone, with its recipe and its place in the mechanic's stock: wheel and tyre work asks only that the
  car stands still and empty (`BodyWork.canWorkOnWheels`).
- Not checked in-game: only the build and the unit tests were run. `docs/melee.png` still shows the old axe.

## 1.34.0: wounds that last

- `combat/Trauma` holds what a living creature has lost or broken (attachments), `entity/Wounds` the bleeding;
  `combat/DressingItem` is the bandage and the tourniquet. A blow of 4 or more from a creature opens a wound on a player.
- `entity/Drag` ties creatures and bodies to a car (tow rope) or to a hand, and keeps the boot (`Machinery.boot`,
  two bodies). A stain left by a faded body cannot be taken hold of.
- `CrashDamage` severs under the wheel through `Trauma.sever`, as the axe does. Client: `PainPose`, `BloodLayer`,
  `DragRope`.
- Checked in-game: a limb off a living zombie, stains on player and weapon, bleeding to death, both dressings,
  villagers fleeing, gossiping and refusing to trade, a towed zombie hauled and hurt. Not checked: dragging a body
  and the boot, severing under the wheel, the kneeling and crawling poses, a towed creature ending as a body.

## 1.35.0: pads and coolant that are needed

- Both were items with nothing to do: pads took hours of braking to wear and cost at most half the braking, and the
  engine never ran hot unless the radiator was holed. The numbers are now in `entity/Wear` (`WearTest`).
- Pads wear six times as fast; `Wear.padBite` replaces the old `1 - 0.5 * wear`, and past `PADS_GONE` the brakes
  grind and keep 30%. The brake lamp blinks from `PADS_LOW`.
- Coolant is a level (`GolfEntity.COOLANT`, `coolantExact`, saved as `Coolant`; absent means full). It boils off with
  load (`Wear.boilOff`), runs out of a holed radiator, and its lack raises the temperature the thermostat holds
  (`Wear.shortageHeat`). The bottle and the workshop fill it.
- Not checked in-game: only the build and the unit tests were run.

## 1.36.0: bodies that are hauled

- A dragged body used to keep the yaw it died with and glide. `CorpseEntity` now carries the haul state (by hand or
  by rope, how far it has been pulled, and the vehicle it is being lifted into); `Drag` turns it towards the pull.
- The pose is in `client/render/CorpsePose` (hand drag, rope tow, folding into the boot) and is applied by
  `CorpseRenderer` on the creature's own model; the pool under a body fades once it is hauled off.
- Stowing is no longer instant: a 16-tick lift during which the tailgate is open (`CabinState`), then the body is
  stored. A lift in progress counts towards the two-body limit.
- Checked in-game with a zombie's body: dragging by hand, towing behind the rope, lifting into the boot. Not
  checked: taking a body out of the boot, other creatures, a player's body.

## 1.37.0: the pump-action shotgun

- `combat/Shotgun` is the gun apart from the game (`ShotgunTest`): the shells (`Shell`: pellets, speed, the distance
  over which speed falls by e, harm, spread), and the action as a state (`State`: tube, chamber, spent, cocked) with
  what the one button does to it (`Pull`: fire, click, rack). `combat/ShotgunItem` keeps that state and the times
  of the last shot, rack and load in the stack's custom data, and does the shot on the server: each pellet is
  followed in 8-block pieces (`fly`), slowing and falling, through glass, into water, to a body; what one shot did
  to one body is added up (`Hits`) and dealt once (`wound`), with the zones of `Melee.zone` and the limbs of `Trauma`.
- The client (`client/Gunplay`) only sends `net/GunPayload` (trigger or load) and draws: the first-person pose, the
  two-handed hold for anyone seen from outside (`BipedEntityModelMixin`), the kick of the view, the empty hull.
  Everything drawn is driven by the times on the stack, counted from when this client first saw them (`since`).
  The stack the game draws in a hand is stale while only its data changes: `Gunplay.held` asks the hand itself.
- The model is `tools/gen_shotgun.py` (step `shotgun` of `regen_all.py`): one item model for each of seven places
  of the fore-end, chosen by the `golfgti:pump` predicate, and one with the muzzle flash (`golfgti:flash`). The gun
  is built 46 units long and shrunk to three quarters so that the flash fits inside the limits of a model.
  The six sounds are in `gen_sounds.py`.
- The load key is read from the keyboard directly (`Gunplay.loadPressed`): it shares R with the car's tool key.
- Checked in-game: loading, racking, firing from the hip and aimed, the kick, the flash, the fore-end and the roll
  for loading in first person, the hold in third person, a zombie and a husk killed, a head taken off.
  Not checked: the sounds by ear (no audio here), slugs, glass, water, a second client watching, shooting players,
  shooting from a vehicle. A shot does nothing to a car but stop at it.

## 1.38.0: what a shot does is seen

- `Shotgun.limb` says what one shot's harm in one limb leaves of it (hit, broken, off, shattered) and
  `Shotgun.bursts` whether the head goes with the shot that kills; `ShotgunItem.wound` now deals with every limb a
  shot reached, not only the worst hit. A shattered limb is `Trauma.shatter` (the living) or the `shattered` mask of
  `CorpseEntity.leave` (the dead): the part is gone as with `sever`, but scraps are shed in place of the limb.
- Where a creature was shot is `Trauma.TORN`, a synced, saved attachment: six bits for parts that were hit and six
  more for parts laid open. `client/render/WoundLayer`, a feature on every living renderer, draws the creature's own
  model again with `wound_shot.png` / `wound_open.png` (from `gen_gore.py`) on those parts only, using the part
  layout of `Dismember`. The textures do not know any creature's skin layout, so they are even all over.
  A body carries it in its saved creature under `CorpseEntity.TORN`, since `drawn` strips attachments.
- Players are not marked (`Trauma.tear`): nothing would ever take the marks off them.
- Checked in-game: a zombie's legs shot from ten blocks (one leg off, crawling, legs and trunk torn), a husk's arm
  shot off at three, a husk's head burst by the shot that killed it. Not checked: slugs, four-legged creatures and
  those with one-part models, a second client.

## 1.39.0: a revolver, brass knuckles, and a new name

- The mod is now called **Asphalt & Blood** (`fabric.mod.json`, the creative tab, the jar: `archives_base_name`).
  The mod id, the Java package and every `golfgti:` id are unchanged on purpose: renaming them would empty every
  existing world of its cars and items. The tab's name is also written by `gen_fleet.py`.
- `combat/Revolver` is the revolver apart from the game (`RevolverTest`): six chambers as a string, the one the hammer
  falls on next first; `fired`/`clicked` turn it, `emptied` drops the fired cases, `loaded` fills the first free one.
  `combat/RevolverItem` extends `ShotgunItem`, so everything that asks for a gun (`Gunplay`, the mixins, the
  payload) takes it as one. `ShotgunItem.trigger`/`load` now only find the gun held and call its `pull`/`feed`,
  which the revolver overrides; the shot itself (`ShotgunItem.fire`) is shared and takes the report and the length
  of the barrel. The round is `Shotgun.Shell.MAGNUM`, with `tears == false`: `Shell.limb` then stops at a broken
  limb and the head does not burst.
- The revolver's model is `tools/gen_revolver.py` (step `revolver`, after `shotgun`): built in the shotgun's space
  and cut from the shotgun's sheet, sights on the line of the shotgun's bead and grip at its wrist, so the poses of
  `Gunplay` serve both. Only gui, ground and fixed are laid out afresh (`centred`). `revolver_fire` is in
  `gen_sounds.py`; the click, the round going in and the cases falling are the shotgun's sounds at a higher pitch.
- Brass knuckles are `WeaponItem.Kind.BRASS_KNUCKLES`: blunt, reach 1.9, punch 5, hook 6. The one exception made
  for them is in `Melee.pierce` (armour is not crushed by a fist). Icon in `item_icons.py`, blood in `gen_gore.py`.
- They are worn, not held. Their item model has scale 0 in every hand view, so the game draws nothing for the item;
  `client/render/KnucklesModel` puts a band and four studs on the arm instead: as a feature on players seen from
  outside, and from `PlayerEntityRendererMixin` (`renderArm`) on the arm seen from within, which
  `HeldItemRendererMixin` has drawn as for an empty hand. Only players get it: a mob that picks them up shows nothing.
  Checked in-game in first person (at rest, guarding, swinging) and from outside; not with a slim skin or left-handed.

## 1.40.0: the knuckles on the hand

- Only the version: the worn brass knuckles described under 1.39.0 (`KnucklesModel`) are what 1.40.0 adds to it.

## 1.41.0: dynamite, and hands on the weapons

- `Dynamite` holds the numbers (fuse, power, reach, what a body takes at a distance) and is what `DynamiteTest` tests;
  `DynamiteItem` lights and throws, `DynamiteEntity` flies, burns down and goes off, `DynamiteRenderer` draws it.
  The model, its six fuse lengths (two frames each) and texture come from `tools/gen_dynamite.py`.
- `Hands` draws the player's arms on the held weapon from `HeldItemRendererMixin`, just before the item is drawn, so
  they follow every pose. Each `Hold` is a position and forearm direction in the item's own space, set by eye.
- Checked in-game in first person: each weapon at rest, revolver and shotgun aimed, dynamite lit, thrown and going off
  among zombies and a pig. Not checked: a slim skin, a left-handed player, the off hand, multiplayer with two clients.

## 1.42.0: the Vanilla Unicorn

- A third village building, `vanilla_unicorn`, in `Village.BUILDINGS`: `gen_village.py` writes its template in the five
  palettes, `gen_village_blocks.py` the `unicorn_sign` and `dance_pole` blocks, `skin_chars.py` the two skins.
- `BartenderEntity` is a `MechanicEntity` with `Village.barStock()` for his list. `DancerEntity` does not move: the
  turn about the pole is drawn by `DancerRenderer`/`DancerModel`. An emerald used on her is taken as a tip.
- Checked in-game: the template placed by `/golfgti village vanilla_unicorn <type>` in all five palettes (one
  bartender, two dancers each, the bartender's seven offers), a tip, and `/place structure` villages: the club came
  up in plains, savanna and taiga ones.
- Known: in desert and snowy villages (11 tried) none of the three buildings was placed, the two older ones
  included. They are tried first at every house plot and refused each time, so it is the footprint that does not
  fit those layouts, not the pool. A plains village can also fill its big plots with the other two and leave the
  club out.

## 1.43.0: the dancers' figure

- `DancerModel.data()` adds two tilted 4x4x3 boxes, `bust_right` and `bust_left`, to the body; `skin_chars.dancer()`
  paints them at (0,32) and (16,32) of the skin. Checked in-game from all sides as she turns
  (`docs/village_dancer.png`).

## 1.44.0: four dancers

- `DancerEntity.look()` (0..3) follows from the block she stands on, so nothing is stored or sent; the two of a club
  stand four blocks apart and so differ. `skin_chars.DANCERS` lists the looks in the same order as
  `DancerRenderer.TEXTURES` and `DancerModel.hair`: keep the three in step.
- `DancerModel` has slim (3-wide) arms and hair boxes for every look on the head (`hair_fall` and locks, `ponytail`
  and `knot`, `bob`, `tail_right`/`tail_left`), shown by look. Hanging ones undo the head tilt, or they would go
  into her back. The skin's rows 40-63 are hair strands for those boxes; the fringe is on the hat layer.
- Checked in-game: the four side by side, from front, side and back as they turn (the picture above, retaken).

## 1.45.0: the club's VIP room

- The room is a second template, `village/<type>/vanilla_unicorn_vip` (17x4x13), placed `Village.CELLAR_DEPTH` (4)
  below the club's by `PoolStructurePieceMixin` -> `Village.digCellar` as the club's piece is built, and by
  `/golfgti village vanilla_unicorn <type>`. It must not be part of the club's own template: with the box four
  blocks deeper the club was given no plot in 7 plains villages out of 7, against 2 of 5 at the same places
  with the old box (why the jigsaw generator refuses it was not found). With the split it is 2 of 5 again, host
  and third dancer four blocks under the bar.
- `gen_village.py`: a `Plan` may have a `below` plan; whatever is put under y = 0 goes there, so `vip_room()` is
  written in the club's own coordinates.
- `VelvetRopeBlock`: its collision shape is empty for a player for whom `Village.isVip` holds (a `vip_pass` in the
  inventory, or creative mode); the client decides the same from its own inventory, so there is no rubber-banding.
- `BartenderEntity` and `DancerEntity` read a `Vip` flag from NBT (set by the template): the host sells
  `Village.vipStock()`, the dancer answers a tip with effects. `ChampagneItem` is a drink.
- Checked in-game: placed by command (plains, desert, the latter turned), rope shut without a pass and open with
  one, the stair walked down, champagne drunk (effects, empty bottle), a private dance (effects, emerald taken),
  the host's list; natural plains villages as above.
- Known: on a superflat world the cellar would go below the world, so the command leaves the room floorless
  there; test on a raised platform.

## 1.46.0: the dancers reworked

- `DancerModel` is no longer a biped: `base` (height only) carries `hips` -> `waist` -> `chest` -> head and arms
  (each arm with a `forearm`), and the two legs (each with a `shin`, `toe` and `heel`). Buttocks are two tilted
  boxes on the hips, as the bust is on the chest. A dance is a `float[]` of joint angles (`routine`), blended into
  the next over `BLEND` ticks; with `GROUND` set the hips' height follows from the legs so the feet stay down.
  `DancerModel.turn` is the angle round the pole, the routines turning at different speeds: the renderer uses it.
- Skins are `tools/dancer_art.py`, 128x128, twelve of them (`LOOKS` x `COSTUMES`). The model declares the sheet as
  64x64, so each model unit has 2x2 pixels; the boxes in that file must match `DancerModel.data()`.
- `DancerEntity` keeps `Look`, `Costume`, `PoleHome*` and a custom name in NBT; one without a look (a template's,
  a spawn egg's, an older save's) chooses on its first tick one the dancers within 16 blocks lack. Look and mode
  are tracked data; a tip sends entity status 80 (kiss) or 81 (wave).
- A VIP dancer's tip sets her `COMING` (navigation to the guest), then `PRIVATE` (faces him, `DANCE_TICKS`), then
  `RETURNING`; she is snapped to her pole's exact spot and yaw at the end, since the renderer turns her about a
  point `POLE` blocks in front of her.
- Checked in-game: the four routines at a pole, the three costumes, a tip (kiss/wave), a private dance in the VIP
  room (she crossed the room, danced, effects given, went back to the exact spot), three different looks and
  names in one placed club. She may step onto the low table to reach a guest sitting behind it.
- The Jenny Mod's models were asked for and not used: that mod has no open licence (its mirrored source says so),
  so nothing of it is in the repository.

## 1.47.0: the VIP room for adults

- Game rule `vanillaUnicornAdult` (`Village.ADULT_RULE`, on by default). With it on, a dancer with the `Vip` flag
  is shown in a fourth costume, `lingerie` (`DancerEntity.VIP_COSTUME`, never among a dancer's own three: her own
  stays in `ownCostume` and in NBT), and her private dance alternates every `LAP_TICKS` between facing the guest
  and mode `LAP`: her back to him, `DancerModel`'s `LAP_DANCE` pose. Off, neither happens.
- Kept soft on purpose: lingerie and suggestive dancing, no nudity beyond that and no sex acts.
- Checked in-game: the costume, both phases of the dance from the guest's place and from the side, and the rule
  switched off mid-dance (she was back in her stage costume at once). The coloured squares that may fill the view
  then are the guest's own speed and regeneration particles, not the model.

## 1.48.0: the club's lights, music, choice of dancer and soft bust

- `village/Club.java` registers what is new: `stage_light` and `club_speaker` (the mod's first blocks with block
  entities), `stage_curtain`, four sound events and the two payloads of the dancer choice. `gen_village.py` puts
  them in the template: black concrete for the ceiling in place of the froglights, three lights before the stage
  and one over the aisle, the curtain behind the poles, a speaker on the stage and one in the VIP room.
- Beams: `StageLightRenderer` draws two cones and a pool on `RenderLayer.getDragonRays()` (additive, no depth
  write), each triangle in both windings. `StageLightBlockEntity.haze` (client ticker) measures how far the beam
  falls and spawns dust in it.
- Music: `ClubSound` (client) picks the loudest loaded speaker, casts two rays at it and crossfades two looping
  streams started together, `club_music` and `club_music_muffled`, plus `club_crowd`. It keeps the time the track
  has run in real time; `DancerModel.time` and the lights go by `ClubSound.clock`. The routines were made whole
  numbers of sways (25 ticks = 2 beats): lengths 200/125/150/200.
- The track is synthesised in `gen_sounds.py` (`club_music`, 16 bars, 40 s exactly, tails wrapped round the loop).
- Choice: a non-emerald use of a VIP dancer sends `OpenDancerChoicePayload`; `DancerChoiceScreen` shows four
  client-only `DancerEntity` figures; `ChooseDancerPayload` ends in `DancerEntity.choose`. The VIP dancer keeps a
  name for each look (`LookNames`) and the costume asked for (`AskedCostume`, -1 for the default).
- Bust: `village/Bounce.java` is the spring (tested in `BounceTest`); `DancerModel.bounce` rebuilds the chest's
  place in the world as the renderer draws it and turns the lag into pitch, yaw and shift of `bust_right/left`.
- Checked in-game (dev server and client under Xvfb, the club placed on a stone platform): lights, curtain and
  beams render; the audio written by OpenAL was full-range in the room, 98% below 150 Hz outside the wall and
  silent 54 blocks away; the choice screen opened, Ruby in a bikini was asked for and the server had her look,
  name and costume; a tip brought the private dance. The bust's lag was logged at 0.2 to 2.5 sixteenths on the
  pole before the gains were lowered by a fifth; the final gains were not looked at again in-game.
- Not checked: the music by ear (no sound card here), two clients, a village-generated club, the other palettes.

## 1.49.0: a bra for the lingerie, and a topless costume

- The lingerie skin had no bra, only a heart in the costume's colour with a gold tassel on each breast, which read
  as bare breasts with pink, purple or teal nipples. `dancer_art.py` now paints it a lace bra (cups on the bust
  boxes, straps and a back band on the chest), and has a fifth costume, `topless`: the same below the chest, the
  bust bare, a 2x2 nipple in the new `nipple` material, which is the look's own skin darkened and reddened.
- `DancerEntity.TOPLESS = 4`, `ALL_COSTUMES = 5`: the appearance packs the costume modulo five now. Costumes from
  `VIP_COSTUME` up need the game rule, in `choose`, in `vipCostume` and in the choice screen.
- Checked in-game under Xvfb: the choice screen with five costumes, both new skins on the podium.



## 1.50.0: the VIP room's dancer strips for tips

- `DancerEntity` counts the emeralds a VIP dancer is handed (`Tips`, `SinceTip` in her NBT). `Tipping.stripped(tips)`
  gives the costume they have her down to: `TOPLESS` from `Tipping.TOP` (15), the new `NUDE` (5) from `Tipping.ALL`
  (30); `vipCostume` puts that before whatever was asked for. The count is cleared `DRESS_TICKS` (3600) after
  the last tip and when another look is chosen. A sneaking guest hands over the rest of the thirty in one use.
- `nude` is a sixth sheet of `dancer_art.py`: every part skin (the `bare` switch of `part`), the bust as topless,
  a navel, a tuft in her hair's colour, the heels kept. It cannot be asked for in the choice screen or by its
  payload (`choose` refuses anything above `TOPLESS`).
- Checked in-game under Xvfb: 30 emeralds handed over sneaking, `Tips` 30 on the server, the nude sheet drawn.

## 1.51.0: streetwalkers in the villages

- `StreetwalkerEntity` extends `DancerEntity` for its figure, looks and renderer, and replaces what she does:
  `DancerEntity.mobTick` now calls `live()`, which she overrides. Two modes are hers, `STREET` (5) and `EMBRACE`
  (6), with poses `corner` and `embrace` in `DancerModel`; `COMING` is shared. Her costume is a seventh sheet,
  `street` (`STREET_COSTUME` 6), painted by `street()` in `dancer_art.py`.
- `Streets` brings them out: every 200 ticks at night in the overworld, for each player within 48 blocks of a
  bell (a `MEETING` point of interest) with fewer than two of them about it, one is put on the ground within 14
  blocks of the bell. Those are `Passing` and are discarded by day once no player is within 24 blocks; one from
  the egg or `/summon` stays. All are discarded while `vanillaUnicornAdult` is off.
- `Services` holds the three offers, their prices (5, 12, 30) and how long each keeps the screen dark.
  `OpenServicesPayload` opens `ServicesScreen`; `ChooseServicePayload` comes back and `buy` checks reach, state
  and emeralds on the server. `InterludePayload` starts the client's `Interlude`, a black fill over the HUD
  fading in and out. The acts are deliberately not modelled or animated: an embrace, then the dark.
- Checked in-game under Xvfb: the list opened, 30 of 64 emeralds taken for the whole night, the embrace, the
  dark screen, the effects after; a bell set down at night brought out two, and the rule turned off removed them.

## 1.52.0: what is seen of a streetwalker's services

- `DancerModel.embrace` now sways and has a kiss every few seconds (lean, head over, heel up). A new mode
  `AFTER` (7) with the pose `tidy` follows `EMBRACE` for `AFTER_TICKS` (70): a hand at her hair, one smoothing
  her skirt; it ends with the blown kiss and `STREET`. The effects are given as `AFTER` begins.
- `Services.COMPANY` sends no `InterludePayload`: the whole of it is the embrace, seen. The other two fade as
  before, and `Interlude` draws hearts rising over the dark, swelling on a heartbeat.
- The acts are still not modelled or animated, on purpose: what is animated is what leads in and what follows.

## 1.53.0: touching the VIP dancer's breast

- `DancerChoiceScreen` has a button (adult rule only) sending `TouchDancerPayload`; `DancerEntity.touch` checks
  the room, reach and `Tipping.TOUCH` (45) emeralds in the inventory, takes them and sets her `COMING` with
  `touchPaid`. On arrival `come()` swings the guest's hand and sends status `TOUCH` (82); `leave()` refunds if
  she never arrived. The emeralds do not count as tips.
- Client: `react` holds her hands behind her head for `TOUCH_TICKS`; `bounce` gives the left `Bounce` four
  `push`es, ten ticks apart, in the chest's own frame.



## 1.54.0: the body under the costume

- `tools/dancer_art.py` has `body_chest`, `body_waist`, `body_hips`, `body_arm`, `body_forearm`, `body_thigh`,
  `body_shin`: each gives how much lighter or darker a pixel of bare skin is. `skin()` lays them over the nude
  sheet, and `body_chest` over the topless one. A new material `areola` rings the nipple; the bare bust is shaded
  round. The other costumes' sheets are unchanged.
- No genital detail is drawn, on purpose: a patch of hair and the creases of the hips are all there is.


## 1.56.0: builds, more looks, more that moves, more routines

- `DancerEntity.LOOKS` is 6 (`ebony` with the hair `curls`, `silver` with `braid`): `tools/dancer_art.py` paints
  them, `DancerRenderer.LOOKS` names them, `DancerModel` has the two hair parts. A VIP dancer saved with four
  look names gets the other two when she next settles.
- `village/Figure.java` is the build of each look. `DancerModel.apply` scales `pelvis`, `belly` (the boxes of the
  hips and waist are now children of those joints, so that scaling them does not scale what they carry), bust,
  cheeks and legs; `DancerRenderer.scale` her height.
- `DancerModel.Soft` holds a `Bounce` for each side of the bust, each cheek and the hair. `bounce()` walks the
  frame from hips to chest to head and sets cheeks (and the width of the thighs, undone on the shins), bust,
  and the hanging hair parts.
- Routines at the pole, in order: `ROUND SPIN WAVE CLIMB TWERK LEAN FLOOR KNEEL`; `CYCLE` 1375 ticks. A pose has a
  new slot `RAISE`, added to the hips' height whatever `GROUND` is (on her knees the shins lie on the floor).
\n

## 1.57.0: models, icons, animations, particles and sounds beyond the vehicles

- `tools/gen_melee.py` builds the item models of the machete, fire axe, sledgehammer and brass knuckles (and their
  bloody variants); the `display` scales there are matched to the size of the old sprites in the hand.
- `tools/club_art.py` and `tools/gen_village_blocks.py` build the club's furniture and the oil drum;
  `tools/item_icons.py` the redrawn icons; `tools/gen_sounds.py` synthesizes the sounds listed in `sounds.json`.
- `ShopNpcModel` animates the shopkeepers. It adds to the head's roll, which the game never resets, so it zeroes
  it first each frame.
- `UsePose` with `BipedUseMixin` and `HeldUseMixin` poses the arm in third and first person while a dressing or
  the champagne is used.
- `FlutterParticle` is the particle of `fizz` and `fibre`; `wisp`, `Streak` and the redrawn water droplets
  come from `tools/gen_fx.py`.
- 1.57.1 put the blood in flight back as it was in 1.56.0 (`BloodParticle`, four `blood_N` frames): the redrawn
  drops, strings and mist of 1.57.0 looked wrong in play.


## 1.58.0: villagers as people, and held up at the point of a weapon

- `CitizenRenderer` is registered for `EntityType.VILLAGER` over the game's own renderer; the entity is untouched.
  `CitizenModel` is a biped with a bust, skirt, bun, long hair and stick that a look shows or not. `CitizenModel.look`
  picks sex, age and skin from the villager's UUID; a baby villager is a boy or a girl (the biped halves a child itself).
- `tools/gen_citizens.py` paints `textures/entity/citizen/<look>.png`, `<look>_bare.png` for all but the children, and
  `job/<trade>.png`, drawn over the same model. The names of looks and trades are listed in both the script and the
  Java (`CitizenModel.MEN` and the rest, `CitizenRenderer.TRADES`); a trade of another mod simply has no overlay.
- `village/Holdup.java`: each tick the server casts each armed player's look (`ShotgunItem` 12 blocks, `WeaponItem` 4).
  A villager under it gets the synced attachment `FEAR`, is rooted and turned to the player, and after 12 ticks the
  player is sent `OpenHoldupPayload` (`HoldupScreen`); the answer is `HoldupChoicePayload`. Closing the screen sends
  `LET_GO`. `BARE` (synced, saved) is a stripped villager; `ROBBED` (saved) the time it was last robbed.
- Kill pulls the trigger of a gun in hand, and the villager dies 12 ticks later whether or not it fired.
- A villager let go is not held up again for 200 ticks, or it would never get away from a player still aiming.
- 1.58.1: `<look>_bare.png` is the person with nothing on (it was underwear), drawn with the restraint of the dancers'
  nude sheet. A corpse did not look like who had died: `CorpseEntity.drawn` drops the UUID that `CitizenModel.look`
  reads. It now saves it as `GolfWho`, and `GolfBare` for one stripped; `CorpseRenderer` puts both on the body it draws.
  Bodies left before 1.58.1 carry neither and keep a look of their own.
- 1.58.1: Kill from the menu leaves a body (`CorpseEntity.leave`) if the gun's own shot has not already left one; before, the villager simply died.
- 1.58.2: a stripped man's sheet has his sex drawn: hair on row 10 of the body's front, flesh on row 11 and on the
  top two pixels of the legs' inner edge (the left leg is the right one mirrored, so one column does for both).
- 1.58.3: a stripped man's sex is a part of `CitizenModel` (`sex`, a child of the body: shaft and scrotum), built at
  twice its size and scaled by half in `setAngles`, so its texels are half the body's. `gen_citizens.py` paints it
  at `SHAFT` and `SAC`; the paint of 1.58.2 on the body and legs is gone but for the hair.
- 1.59.0: `village/Intimacy` runs a scene between two grown figures as a list of `Stage`s (a pose each, how the
  second stands to the first, ticks); the pose is a synced attachment that `client/render/LovePose` (players and
  villagers, through the biped mixins) and `DancerModel.love` draw. A rooted scene holds both in place and turns the
  player to look across the pair, so the third-person camera `LovePose.tick` switches to has them side on. Nobody
  undresses where `vanillaUnicornAdult` is off, and a baby is never in one. `Courtship` (sneak-use a grown villager:
  liking per player, partner, follow, bed; a blow or a robbery costs 60 liking and the partner) and `Couples`
  (villagers paired by `Person`, meeting by day, indoors at bedtime, a kiss for the breeding hearts that
  `VillagerHeartsMixin` drops) are built on it, as are the streetwalker's two dearer services and the VIP dancer's
  `Tipping.MORE`. Not tried in game: a couple's night indoors, and the hearts mixin against real breeding.
- 1.59.1: a player undressed for a scene carries `Intimacy.UNDRESSED` too (1 the man of the two, 2 the woman, by its
  part in the scene, not its skin). `BarePlayerLayer` draws a villager's bare body under the player's own head;
  `PlayerEntityRendererMixin` hides the body, limbs and second layer meanwhile and `ArmorFeatureRendererMixin` the
  armour. The sac is a part of its own (`sac`) so that the shaft alone turns to `CitizenModel.ERECT` while
  `Intimacy.roused`. `CameraMixin` lowers the third-person camera 0.7 during a scene.
- 1.60.0: a rooted scene with `undress` now opens clothed (a dancer down to `TOPLESS`), strips at its first stage
  past the kiss, and has `asleep(100)` appended as the two lying together after; broken off there it still counts
  as whole. `Intimacy.toBed` moves it onto a free bed within 3 blocks (hips where the halves meet, facing the
  foot, since one lying has its head behind it). A player in such a scene has `CHOICE` set in `POSE`: the use
  key (`LovePose.early`, read before the game takes it) opens `PositionScreen`, and `ScenePositionPayload` ->
  `Intimacy.choose` spends the time left in the one position. New poses `OVER`/`SPREAD` (`Place.UNDER`: he is
  turned about over her) and stage `licking`. Sounds `love_*` and `bed_creak` are in `gen_sounds.py` (run with
  the names to regenerate) and were checked by subtitle only, not by ear. Not done: chair, table, bath, car.
- 1.60.1: the nude dancer sheets have an anus: `dancer_art.skin` paints it on the faces of the two buttocks that
  face each other, at the edge next her body (half on each), and the cleft's shadow now deepens toward the body
  rather than away from it. Checked on the sheet, not in game.
- 1.60.2: the two of a scene now meet. Before, in no position did a mouth or a sex reach the other (0.2 to 0.5
  of a block short; at `oral` a dancer's head was level with his chest). `SceneFit` (main, tested) has the
  heights the kneeless figures fix (`HIS_HEIGHT`, `HER_HEIGHT`, `LYING_LOW/HIGH`) and bends a dancer to them by
  her `Figure.height`: `kneelLean`/`oralApart` (she sits on her heels and leans until her mouth is at his sex;
  the stage's `apart` follows), `squat` (standing over him), `astrideThigh` (knees on the ground, hips between
  the root of his sex and its tip). `oral` and `licking` now take `hers`. New poses `KNEEL_LOW` (he bows to her
  at `licking`) and `STAND_BEHIND` (feet apart behind a villager bent over). `LovePose`: the kneeling ones lean
  from the hips, `LYING` and `OVER` are shifted so his sex is on the scene's axis, `OVER`'s feet reach the
  ground. `DancerModel.love`: `SPREAD` had her thighs at -0.9 from straight down, which with her hips on the
  ground put her legs under it (they hang from `base`, not from her back): now -2.4; and she has a pose for
  `LYING`/`ASLEEP`, where she used to stand in `embrace` beside him lying. Two facing far apart are centred on
  the scene (`Intimacy.run`). Every number was worked out by forward kinematics of both models outside the
  game (at rest within 0.05 of a block for every look); none of it has been seen in game.
- 1.61.0: the player is a man. `Courtship.scene` always gives him "his" part (before, with a male villager he
  had "hers" and a woman's bare body), so `UNDRESSED` 2 no longer arises from the game. "His"/"hers" are parts,
  not sexes: `Intimacy.male` decides the voice heard and what `strip` sets. With a man as "hers", `licking` is
  `oral` turned about (`KNEEL`/`STAND`: he has a sex to kneel to, at a standing man's height), and
  `LovePose.tall` gives a kneeling man the player's lean (the village women are drawn at 0.97). The other
  positions need nothing: their numbers were already checked at a man's scale. `Person.ownSex` (one in eight,
  bits 9 to 11) and `Person.suited` let `Couples.pair` marry two men or two women; `Couples.leads` picks which of
  two alike the couple is ticked from; two women get kiss and `licking`. Position labels are now said to the
  player ("Their mouth on you"). Not seen in game.
- 1.62.0: the villagers on the dancers' standard. `CitizenModel` is still a `BipedEntityModel` but jointed: the
  pelvis hangs from a waist and carries cheeks, a cleft strip, the skirt, sex and sac; thighs and shins, upper
  arms and forearms; a bust of two boxes; held items follow the hand through the elbow (`setArmAngle`). Every
  anatomical part is shown only on one `grown` (and bare, but for the bust); children have no bare sheet
  (`CitizenSkinsTest`). Sheets are 128x128 read as 64x64, painted by `tools/folk_art.py` from
  `tools/gen_citizens.py`; the left limbs share the right's pixels. `FolkRig` (joints, forward kinematics) and
  `FolkPose` (the poses and their fits) are pure and in main; `LovePose.rig` puts them on villagers and on the
  undressed player (`BarePlayerLayer`); `FolkFitTest` meets the two of every position within 0.05 of a block and
  keeps what rests on the ground within 0.03 of it. `STAND_BEHIND` is gone (a villager goes on all fours like a
  dancer); `RECEIVE` (14) is a woman standing still over one kneeling to her. The client blends between poses
  over 14 ticks and the server eases the two who are not players to their places over 10 (`Intimacy.eased`).
  `LovePose.beat` is slightly irregular, for the dancers too. Not done: soft-body bounce for the villagers' new
  parts; faces and clothes only partly repainted.
  The dancer's anus was painted on the faces of her cheeks that touch, where nothing shows. Now a part `cleft`
  (uv 56,25) sits between them, set back; the cheeks are narrower by `PARTED` and stand off the middle, by
  `PARTED_BENT` more as `HIP_P` grows; `dancer_art.CLEFT` paints the strip (dressed: what the inner edge of a
  cheek wears), with the anus low on its back face when nude. None of 1.62.0 was seen in game.
- 1.63.0: ten acts and a climax. `Intimacy.POSITIONS` is 10 (the five before keep their numbers, 0 to 4): 5 a
  sixty-nine (`SIXTY_UNDER`/`SIXTY_UNDER_BACK` under, `SIXTY_OVER`/`SIXTY_OVER_MAN` over, `Place.FRONT`: both lie
  one way, her head to his feet), 6 their hand on him (`STAND_ON_HIM`, `KNEEL_ON_HIM`), 7 his hand on them
  (`KNEEL_ON_HER`/`KNEEL_ON_HIM`, `STAND_ON_HER`/`STAND_ON_HIM`), 8 he on them and 9 they on him in water
  (`STRADDLE_HIM`/`STRADDLE_HER` over `LYING`). Ids 15 to 24 are new. `ActFit` (main, pure) names the poses
  and works out each stage's `apart` for the partner there is (`ActFit.Subject`: a dancer of a build, or a
  villager at a size and sex); `FolkActs` has the villagers' poses (the player is drawn so too), solved on
  `FolkRig` by Newton with a few starts; `DancerRig` is new, the dancer's own joints (the 31 of `DancerModel`) and
  boxes as forward kinematics, and `DancerPose` fits her for four of the acts, grounded by her lowest box (the
  `RAISE` joint). `DancerModel.love` takes those four from `DancerPose` and keeps its own for the rest.
  What the fits hold to: a hand is put at a man's sex (0.75 high, `HIM_REACH` before him) or a woman's crotch
  (0.66 high) by whoever stands bending the knees to that height at any size, so the kneeling one's arm is the
  same for all; the sixty-nine's mouths meet to 0.00 at rest, 0.03 at the ends of her rocking (a dancer's
  mouth-to-sex is under 0.02); water starts at a man's tip held out (`FolkActs.HELD`, so `roused` is false and
  `CitizenModel.show` is given `Intimacy.sexTurn`) or a woman's crotch, and falls on the front of the chest of
  the one lying, 0.2 to 0.4 below it. Squatting over a man's mouth is the only way both of a dancer's
  contacts can be met (kneeling, her crotch cannot reach his mouth); a dancer, being taller, needs his head
  thrown back (`SIXTY_UNDER_BACK`), a villager his chin down. The man over a man meets the root of his sex
  (`FolkActs.ROOT`): the middle cannot be reached for every size.
  Choosing: `Intimacy.choose` refuses what does not apply (not the player's own scene, a baby, no `undress`, a
  number out of range, the end already building) and the menu (`PositionScreen`, two columns, rows shrink to the
  screen) names each act for the partner: bit 17 of `POSE` tells the client that the other is a woman (`PoseBits`
  has the packing, tested: pose in the low byte, heading in 9 bits above, bit 17, bit 20 for the choice).
  Climax: `Intimacy.arrange` lengthens the last act by `Pace.EXTRA` (80 ticks) if it is one that has an end
  (`ActFit.climaxers`: oral and a hand on him are his, licking and a hand on her hers, behind, astride, on top
  and the sixty-nine both; a kiss, hands held and water none). The rise is the last `Pace.riseFor` (up to 160)
  ticks before that, and the server sets the attachment `CLIMAX` on both then (`Pace.code`: the tick the rise
  began mod 2^19, its length, whether this one and whether the other climaxes), so that every client works the
  same clock: `LovePose.moment` gives the stroke (`Pace.stroke`: the hips' time runs up to 2.2 times faster,
  then at a quarter through the climax; the stroke deepens a quarter more, so `FolkPose.rig` takes beats to
  1.25) and, for the one it is for, `FolkActs.tensed` / `DancerPose.tensed` (arched, head back, arms drawn in,
  a shudder; only the shudder where a mouth is at the other's sex, and a smaller arch lying so that nothing
  goes below the ground; tested for ground and contact). The climax lasts 56 ticks, then 24 spent.
  Server side (`Intimacy.building`): breath every 15 down to 7 ticks and louder, voices more often, a cry at
  2, 22 and 42 ticks into the climax, hearts at 2 and 32, and for a man five spurts of six `golfgti:spurt`
  droplets from his tip (the same FK as the figures) to the other's mouth, belly or back by their pose (a
  dancer's pose is approximated by a villager's at her height). Scenes with no player (couples) and the
  streetwalkers' and dancers' services get it all, since it is in `run`. `after.accept(whole)` is as before.
  Water (`Intimacy.water`): three bursts of 70 ticks across the act, two `golfgti:stream` droplets a tick,
  launched by `Stream.launch` to reach the chest in `Stream.FLIGHT` (7) ticks by the game's own rule (gravity,
  move, 0.98 drag; tested), where the particle is gone: `DropletParticle` has two new tinted kinds, yellow and
  white, on the droplet sprites (`tools/gen_fx.py` lists `stream` and `spurt` for their JSON); a splash, and
  vanilla drip and splash sounds, no new sound files. Couples: a man's couple may have his hand then from
  behind, or the sixty-nine (not an old man's).
  Not verified: any of it in game. The poses were fitted by forward kinematics only; arms, legs and heads were
  not checked against each other or the other's body (an arm may pass through a body), the hand that holds
  the man's sex is within 4 cm of it, a dancer's existing poses are not tensed under test (their joints are in
  `DancerModel`), and the size of the particles, the mix of the sounds and the menu at small GUI scales were
  not seen. Water on them has him stand at her head over her, his feet either side of it, which on a bed is on
  the mattress.

## 1.64.0: the car, the audience, size, skin

**Not seen in game, any of it.** Everything below was fitted and tested by forward kinematics and unit tests only
(`./gradlew build`, `tools/regen_all.py --check`); the game was not run.

- **Size (`village/Size`).** Every man has a `Size(length, girth, sac)` told from the upper bits of `Person.bits`
  (the player's from their UUID, the same code): length 1.6 to 2.3 model units (the poses are worked out for 2.0),
  girth 0.75 to 1.4, sac 0.75 to 1.35, two throws for a bell and the thickness and sac following the length. The
  point 1.5 of 2 along the shaft (`Size.PIN`) is where the poses have it at every length; the root draws back into
  the body for a longer one. `FolkPose.sex(..., Size)`, `ActFit.tip`/`Subject.sex`/`spout`, `FolkActs.meets` and
  `lyingSex` take the size; `Intimacy` gives the spurt and the water their own man's. `CitizenModel.show(..., Size)`
  moves the pivot of the shaft by `Size.root()` and scales shaft and sac; `BarePlayerLayer` gives the player's.
  The range is that wide and no wider because the existing fits already stand 0.037 to 0.045 off at the ends of a
  stroke (hand on him, from behind) and the contact limit is 0.05; widening it would have meant refitting them.
  `SizeFitTest` meets the smallest, middling and largest in every act with a man's sex (oral, from behind, on top,
  astride, sixty-nine, both hands, water both ways, with dancers of all six builds).
- **Skin (`tools/gen_citizens.py`, `folk_art.py`, `SkinTone`, `PlayerTone`).** The player's undressed body is
  now one of eight generated bodies per sex (`player_man_N`, `player_woman_N`, tones `SkinTone.TONES`, the same list
  in the generator) painted by the villagers' own `skin_body` (ribs, navel, collarbones, hip creases, pubic and
  body hair, hands and feet) with a lean build, and `skin_body` now warms elbows, knees, knuckles and the tops of
  the shoulders (this repaints the villagers' `_bare` skins too). `PlayerTone` reads the face square of the player's
  skin texture back from the card once, takes the middle half of it by brightness (`SkinTone.face`), picks the
  nearest tone and tints the body by what is left (never more than 12% darker: a tint can only darken).
  Failing to read it gives the fair tone untinted. A tan line was not painted.
- **Cars (`CarActs`, `CarScene`, `Intimacy.CAR_POSITION` 10).** One more menu entry, shown by `PositionScreen` only
  where `CarScene.near` finds a car; `Intimacy.choose` checks it again on the server (`CarScene.find`: within 6
  blocks, `GolfEntity.freeForScene`: whole, parked under 0.4 m/s, empty, not carried, unlocked or yours, owner or
  nobody's; a low flat bonnet by the outline at the nose; room to stand and ground under both). Poses: `BONNET_HIM`
  25 (he stands close behind, knees bent so that his tip is at her crotch), `BONNET_HER` 32 + level (she is bent
  over it, forearms flat on it, her crotch at `CarActs.CROTCH` whoever she is, so that one pose of his serves all);
  the level is the bonnet's height in steps of 0.05 from 0.70, `CarActs.LEVELS` 8 (0.70 to 1.05), so no number
  but the pose id travels. Folk poses are solved by Newton on `FolkRig` (`CarActs`), dancers' on `DancerRig`
  (`DancerPose.carHer`, `DancerModel` takes them from there). Placement: she stands 0.42 before the nose, her hands
  0.30 back of it on the bonnet, he behind her by `CarActs.apart` (`Stage.apart`, `Place.FRONT`); the scene is
  moved there (`Scene.at`/`yaw`) and put back (`leaveCar`) if another position is chosen. Which cars: the Golf,
  saloon, estate, coupe, rally car and police car (`CarSceneTest`); not the pickups, the G-wagon, trucks, bus,
  bulldozer or motorbike (bonnets 1.3 and up, or no bonnet). **Not done: the back seat**, and any car above 1.05 at
  the bonnet; the roof and the interior of each body were not measured. FK fits (`CarFitTest`): feet within
  0.03 of the ground, the arm resting within 0.03 of the bonnet, crotch at 0.64 within 0.03, nothing of her body
  in the bonnet ahead of the nose, his tip at her crotch within 0.05 at every beat to 1.25 for the smallest,
  middling and largest sex, for the woman, the old woman, the man and every dancer build; the climax keeps
  hands on the bonnet. Climax as for behind (both). The pair rock together by 0.02 (a dancer has no forward
  joint, so only the man's rock moves relative to her; within the 0.05).
  The lock: `GolfEntity.holdForScene` sets `sceneUntil` to the world time plus 5 and `Intimacy.run` renews it
  every tick; `sceneHeld()` makes `canAddPassenger` false, `CarInteraction.interact` refuse (message), and
  `CarPhysics.simulate` treat the handbrake as on (the switch itself is never touched). It lapses of itself five
  ticks after the scene does and `end` also clears it, so a death, a logout, a removed or destroyed car, an
  unloaded chunk or a server stop leaves nothing behind. The scene breaks off if the car is removed, rolled, boarded,
  moved 0.5 block or turned 10 degrees.
- **Audience (`Onlookers`).** Every 10 ticks, for each scene with the two undressed and in the act
  (`Intimacy.sightings`): a player's scene is public outdoors or in the club (a dancer partner); grown villagers
  (never a child: `Onlookers.eligible` is false for a baby whatever else holds, tested, and a baby is
  filtered from the query before anything else) within 16 blocks and in sight (`Onlookers.sees`: glass and open
  doors are seen through, not stone or a shut door) look at it, the nearest four at most, by temperament
  (`temperament(Person.bits)`: a quarter shocked, half amused, a quarter indifferent, always the same villager).
  Shocked: a no, one step back (a `WalkTarget` 3 blocks away), some walk off 12 after two seconds more, a little
  bad gossip about the player once. Amused: they stay, a yes now and then, hearts, a little good gossip once.
  Indifferent: a glance for three seconds. Couples' own scenes are watched, now and then, by the amused of the
  village in sight. No pathfinding but the one target each. A player who watches a villager couple's scene from
  14 blocks, in sight, for 100 ticks is noticed (`Onlookers.noticed`, by the man's temperament): shocked, the
  scene is ended (`Intimacy.interrupt`; they dress) and both look at the player; amused, he turns his head to the
  player for three seconds (`Intimacy.glance`, which overrides the server head yaw; whether the client head
  follows under `CitizenModel` was not seen) and hearts; indifferent, a message that they have not noticed. The
  consequence is the village's own gossip (`startGossip`, as `Trauma` does), so trade prices and `Courtship`'s
  shunning move a little.
  Children: the rule is in one place (`eligible`) and the couple watcher checks `isBaby` on both; no entity
  but a grown `VillagerEntity` that is not in the scene is ever given a look target, sound, particle or gossip.
- Not verified: everything on screen (the sex at either end of its range, the body tones and their tint, the
  poses against the car meshes, hands and chest against the grille and the windscreen, the player's head on
  the generated neck), the look and walk of the onlookers, the sounds' mix, the menu with its extra row at small
  GUI scales, and the read-back of the skin on a real client.

## 1.65.0: arousal, the club's night, the stall, orders and ties

- **Not seen in game.** Build and unit tests pass (197); the client bar, the key, the tied arms and the stall block model were not looked at on a real client. Nothing here was run.
- **Arousal/stamina (`Desire` maths, `Arousal` attachments `AROUSAL`/`STAMINA`, synced to the owner only, persisted):** pole +1/s and lap or private dance +3/s within 9 blocks in sight; touch +12, tip during a dance +6, watching a couple +2/s (`Onlookers`), two per second of foreplay (`Intimacy.run`). It fades by one every other second. `Intimacy.arrange` scales the last act's build once per scene (1.3× at none, 0.7× at full; middle for non-player scenes). A climax (`building`, c ≥ 2) sets arousal to 15 and takes 40 stamina; `Intimacy.begin` with undress refuses a player under 25 stamina ("too tired") and returns false, so callers that took emeralds before it must refund (the dancer's flows already do). Stamina +1/s, +1 fed (food ≥ 18), +4 asleep. HUD: `IntimacyClient`, shown in the club (dancer within 16), in a scene or arousal > 0.
- **Orgy (`Orgy`):** at time of day 16500 in a world where a player is within 24 blocks of a free dancer, grown dancers and villagers within 24 of her pair off through `Intimacy.begin` (up to six pairs, re-paired every 100 ticks, two kept free while a player is near). Use with an empty hand on a free one starts the player's own scene. Ends after 2800 ticks or with no player within 48. `Onlookers.tick` returns early while it is on. Cut: the bartender-pays trigger, and real three-body scenes.
- **Stall panel (`GloryholeBlock`, `Gloryhole`, `Intimacy.beginSolo`):** generated model/texture/item/loot/recipe (`club_art.gloryhole_*`, `gen_village_blocks.gloryhole`); one is placed in a stall in the VIP room by `gen_village.vip_room`. `beginSolo` is a scene with `his == hers == player`, a standing pose, `solo` skipping the second figure, its climax code, spurts and onlooker sightings. Afterwards 40 % tells who (a random grown dancer or villager within 40 blocks), otherwise "you never find out". The hidden partner is only a name; nobody is moved.
- **Dominance (`Dominance`, `DancerEntity.domina`):** sneak + use with an empty hand on a VIP dancer at her pole, 10 emeralds (refunded if she cannot start). Four random orders (sneak 20 ticks, hold still, look at the floor, look at her, crouch-walk within 1.6 blocks), 8–11 s each, checked every tick from sneaking, pitch, view angle and horizontal movement. A miss: attack sounds, slowness, one damage only above two hearts; three misses end it. All four ends in a kiss and a random act. Cut: a rope visual; the dominatrix offer has no screen entry.
- **Tied to the bed (`Intimacy.TIED`, `TIE_POSITION` 11):** a toggle in the position menu on a bed scene, or the partner asks at the start (dancer 30 %, amused villager 35 %, indifferent 12 %, shocked never). Client: `LovePose.rig` and `DancerModel.setAngles` put both arms over the head when the body is in a lying pose. The acts are unchanged.
- **Safeword (`Safeword`, `SafewordPayload`, key `key.golfgti.safeword`, End):** the server ends the player's dominance session and scene (which dresses and releases them, also the wall), removes slowness, no penalty.

## 1.66.0: voices of violence

- **Never heard in game.** The sounds were synthesised and checked only for length, peak level and silence (`ffprobe`/`volumedetect`); nobody listened to them and nothing ran on a client or server. How human they sound, their balance and the cooldowns are all unverified.
- **Synthesis (`tools/gen_sounds.py`, `_cry` and `voice_*`):** glottal buzz with jitter/shimmer/vibrato along a pitch contour, vowel formants that open with effort, breath noise, amplitude roughness. Kinds: pain, scream, agony, burn, grunt, whimper, gasp, fright, rattle (female and male, 2-3 variations each), `voice_pant` (player), foley `flesh_shot`, `body_fall`, `blood_drip`. Subtitles come from `gen_village_blocks.NAMES`; `sounds.json` entries were written by hand.
- **Wiring (`combat/Voice.java`):** `Trauma.hurt` -> cry by cause (shot -> pain/scream, blade -> scream/agony, blunt/fist/fall/dragged -> grunt, run-over/explosion -> agony/scream, fire -> burn); `AFTER_DEATH` -> rattle, body fall, witnesses; `Trauma.take` (limb loss) -> agony; `Wounds.tick` drain -> whimper (player: panting) quieter as health falls, plus an occasional blood drip; `Holdup` -> gasp when the gun is drawn, whimper while held.
- **Limits:** per-entity cooldown (25-120 ticks, randomised), at most four voices per half second across the server, at most two witnesses cry per event. Only players, grown merchants (villagers, traders, mechanics, bartenders), dancers and car dealers speak; babies, animals and monsters get nothing new except the bullet-into-flesh foley on any shot target. The player always has the male voice.

## 1.67.0: the club's VIP area made whole: a hall, a bedroom, a restroom and a stall window

- **Not seen in game.** Nothing here was run in a client or on a server. What exists: the generated templates (checked by `ClubLayoutTest`: shut in, stairs lead down, rooms reachable, closet not), the Java compiling, and unit tests of the fits of the acts at the window (`HoleFitTest`, see `HoleActs`). How the rooms look, whether the dancer finds her way to the bed, whether the window block culls and shows her as hoped, and the menus are all unseen.
- **Why some clubs had stairs into the ground (`Village.cellarOfElement`, `Cellars`):** the VIP area is a second template, put under the club by `PoolStructurePieceMixin` -> `Village.digCellar` each time a chunk of the club is generated, and it was looked up in an `IdentityHashMap` by the pool's own element. A village is built a chunk at a time; once the chunk the structure began in has been unloaded (or the server restarted) the piece is read back from the saved structure as a *new* element, which is not in the map, so the chunks built after that got the club's stairwell (in the club's own template, at y 0) but no cellar. Hence "sometimes". Now the element is looked up by what it says of itself (`Single[Left[golfgti:village/<type>/vanilla_unicorn]]`), which a read-back piece says too (`Cellars.of`, tested). The cellar stays a separate template: a one-piece club (box 4 deeper) was given no plot in 7 villages out of 7 in 1.45.0. Clubs already generated without a cellar part keep it missing; nothing repairs them.
- **Layout (`gen_village.vip_room`, club coordinates; the cellar template is still 17x4x13, placed 4 below the club):** a shell of polished blackstone brick (x 2..16, z 0..12) with every room cut out of it, floor row y -4, rooms y -3..-1, the club's own floor as roof; the stone-brick apron (x 2..4) is forced to stone brick in the club template so gravel or sand never falls into the rooms. Hall x 3..11, z 7..11 (lounge, the host's bar in the south-west corner, the stairs along z 10 as before, arriving at (11,10)); alcove x 10..12 z 4..6; stage x 13..15 z 1..3 (podium, pole at (14,2), curtain at x 15, VIP dancer at (13.9,2.5) facing east, apron seats at x 12); passage x 13, z 4..7 beside the stage to the bedroom x 13..15 z 8..11 (double bed at x 14, 15 with heads south, rug, soul lantern, candles, 3 high); restroom x 3..8, z 1..5 (three cubicles with doors at x 3, 5, 7, basins, tinted-glass mirror, white/grey tiles, door to the hall at (8,6)); the glory cubicle is the east one (x 7) and its east wall at x 8, z 2 is the stall window with a one-block closet behind it (x 9..10, z 2, ledge at x 9). Nothing in the code finds the stage, pole, seats or curtain by offsets: the dancer's home is where she spawns and the pole is `POLE` before her.
- **Bedroom service (`DancerEntity.bedroom`, `BedroomDancerPayload`, `Tipping.BED` = 120 emeralds, button in `DancerChoiceScreen`):** the VIP dancer on her pole takes the emeralds, comes over (COMING), says to follow her (`leading`), walks to the nearest free bed within 10 blocks and 1 level of her pole, waits where the guest lags, and when both are within 3 of it runs the same stages as "have her" (`Intimacy.begin` puts them on the bed and the position menu is there). Nothing is taken if she is busy, there is no bed or the player is already in a scene; after paying, the 120 emeralds are given back if she cannot start, the guest goes off (> 40 blocks), 700 ticks pass or he dies or leaves. Afterwards she dresses and returns to her pole as after any other service. **Old clubs:** the bed is looked for in the same level as the pole; a club generated before 1.67.0 has none, and the button answers "This club has no bedroom" without taking anything.
- **Restroom blocks:** `golfgti:toilet` (generated model/texture/item/loot/recipe), `golfgti:stall_window` (panel 2 px thick flush with its front, opening 12.8 px across and 15 px high from the floor, a 12-px ledge at its back) and `golfgti:stall_ledge`. The 1.65.0 `golfgti:gloryhole` block and `Gloryhole.beginSolo` scene are left as they were for clubs already generated.
- **The window (`Stall`, `StallWindowBlock`, `Intimacy.beginHole`, `DancerEntity.freeForStall/enterStall/leaveStall`):** used from its front, a free grown dancer (on her pole, no guest, not a street corner, within 48 blocks) is put in the closet (mode `GLORY`, her name not drawn: `DancerRenderer.hasLabel`), 12 emeralds are taken once the scene has begun (none if nobody is free or the scene cannot start), and the player is stood before the front face of the panel as `HoleActs.stand` has him; `PositionScreen` shows the four acts (from behind, anal, mouth, hand; positions 12..15). When it ends she is put back where she was, and he is told who she was 40 times in a hundred. The scene's position of her is `HoleActs.apart`; climax: both for the first two, hers for mouth and hand (`ActFit.climaxers`); his spurts land on the small of her back.

## 1.68.0: the glory stall turned round, relieving yourself, fists

- **Not seen in game.** Nothing here was run in a client or on a server. What exists: fit tests (`HoleFitTest`, all six builds x three sizes x beats, tolerances unchanged: 0.05 for contact, 0.03 for height), pure-logic tests (`BladderTest`, `FightAndIndecencyTest`, `FistsTest`), the layout test, the generators (`regen_all.py --check` clean) and a green build. How it looks, sounds and plays is unchecked: the pose in the opening, the sex out on the player, the stream and puddle, the NPC reactions, the punch animations on the three NPC models.
- **The stall (`gen_village.vip_room`, `HoleActs`, `DancerPose.holeHer`, `Stall`, `StallHoleBlock`, `DancerEntity.glory`):** reversed from 1.67.0. She is on the player's side, bent at the hip with her back level, legs apart, her head, arms and chest through a thin panel (`golfgti:stall_hole`, 2 px thick, opening 10 px wide from the 9th to the 15th pixel) into a closed closet of black concrete (x 9..11, a pillar at 12). Coordinates are "x" from the face of the wall, negative before it: contact -0.30 (anal -0.152, her anus being further forward on her), 0.73 high (anal 0.84), her feet at `HoleActs.station()` = -0.306 for every build. Her height is met by standing with her feet apart (`holeHer` bisects the leg roll, knees fixed at 0.2), which keeps her knees off the wall; the shortest build has no spare and stands with her legs together. His pose is solved on the same contact: upright (hip pitch 0.02), knees 0.3, feet 0.7 apart for sex (0.15 for anal, where it is higher); mouth and hand lean or kneel. Residuals over all builds, sizes and beats: up <= 0.015, along <= 0.011, across 0.000. The stall is 2 x 2 (x 7..8, z 1..2) with two toilet cubicles left; no window or ledge in new clubs (the blocks `stall_window`, `stall_ledge` stay registered; old clubs keep theirs, and their window now only says nobody is there).
- **Always there:** the template puts a dancer with NBT `Glory` at the station. `DancerEntity.holdStation` keeps her there (position, yaw, mode `GLORY`, nude costume where the adult rule allows and invisible where it does not, pose attached through `Intimacy.station`), rolls her look anew each day (`gloryDay`) and makes her immune to suffocation. She is not a free dancer (`freeForStall` needs `ON_POLE`), is out of the orgy (`Orgy.free`) and has no menu (`interactMob`). Her label is off. The client sways her (`DancerModel.setAngles`: mode `GLORY` and the pose hers). If she is gone, `StallHoleBlock.randomTick` (about once a minute per block in a loaded chunk) spawns a new one at the station. Fixed on the way: `Intimacy.holeAt` had the sign of the stand the wrong way about (the 1.67.0 scene put the man on the other side of where `HoleActs.stand` meant).
- **Relieving (`Relief`, `Bladder`, `ReliefPayload`, `ReliefClient`, `BarePlayerLayer.exposed`, `CitizenModel.drawSex`):** key N held; attachments `bladder` (persistent, owner only) and `relieving` (all). The bladder is 0..1000, starts at 350, +1 a second, +100 for a potion, milk or honey drunk (read at the last tick of the use), -5 a tick while going; the bar shows from 600 and a word at 850 every two minutes. Server side each tick: the tip from `FolkPose.sex(stand, HELD)` turned by the body yaw, the arc by the game's own rule from the view at 0.32 blocks a tick (a raycast per step; grown bodies only, never a child's), two `golfgti:stream` droplets launched with `Stream.launch` to the landing point, a drip sound, splashes. A puddle (`golfgti:urine_puddle`, 1 px like the fuel spill: random ticks dry it, rain washes it, 16 a chunk) at the first top face hit, growing to nine cells; none at a toilet (`golfgti:toilet` within 2.5) or in water. Start and continue only on foot, standing, not in a scene, with the adult rule on and no child villager or trader within 16 blocks (distance only, no line of sight: the strictest and simplest).
- **Reactions (`Indecency`, pure `mood` / `putsOut` / `gossip`):** every ten ticks grown villagers, shopkeepers, the bartender and dancers within 12 that can see the tip (`Onlookers.sees`) react, each once per 160 ticks. Villager: its `Onlookers` temperament (shocked: gasp, step away, minor negative gossip; amused: laugh, rare heart, rare minor positive; indifferent: nothing), and a shocked one indoors within 14 is angry. Bartender, shopkeeper: angry indoors near, shocked outside. Dancer, streetwalker: amused, a quarter not caring, never shocked. Angry: sound, particles, a scold in chat (once per 400 ticks), no service from that one for two minutes (`Indecency.refuseService`, in the use-entity callback), and the second time within three minutes a bartender or shopkeeper puts him out (teleport outside the nearest door, else a shove) and the staff of the club (bartender, dancers, the stall) serve him no more for five minutes. Made water on (the stream lands in a grown body): angry for all, major negative gossip, and the fight-back below if they are the sort, else a villager runs. There is no law in the mod, so no fine.
- **Fists (`WeaponItem.Kind.FISTS`, `Melee.kindOf/cooldown/tough`, `Swordplay`, `HeldItemRendererMixin`):** no item; an empty main hand strikes as `FISTS` through the same payload and `Melee.strike`. Against `BRASS_KNUCKLES`: reach 1.7 (1.9), cut 3.6 (6), thrust 3.0 (5), push 0.4 x swing (0.55), ready again in 7.7 ticks (8.3), bones break at harm 7.5 (5), wounds open at 12 (8), blood at 9 (6), armour helps as against the knuckles. The client claims the attack button for the bare hand only when the crosshair is on nothing or on a creature: not at a block (mining stays vanilla unless a swing is already held), not on a vehicle, not with an item in use. No guard (nothing to hold up). The first-person hand uses the same `Swordplay.pose`; third person the same server swing.
- **Fighting back (`FightBack`):** hit by fists or knuckles (not blades or guns), a grown villager, shopkeeper, bartender, dancer or streetwalker answers by who it is and its id: braveness bartender 0.9, shopkeeper 0.7, villager man 0.5, woman 0.3, elder 0.12, streetwalker 0.2, dancer 0.12; of the rest half call for help (up to three brave ones within 18 come) and half run. A fighter finds a path to the player every 10 ticks (1.77.0; it used to drop its path each tick and step in a straight line), closes to 1.9 blocks, winds up for 8 ticks (a visible arm swing on all three NPC models) and strikes if the player is still within 2.25 and in sight: 2 to 3.5 (bartender 2.5 to 4) blunt, knockback 0.35, never below three hearts, 26 to 44 ticks between blows, blocked by the weapon guard or a shield, dodged by moving away. It is over when the player is further than 10 for five seconds, has not been struck or has not struck for 20 seconds, is at or under three hearts, creative or in a scene, 14 blows have been thrown, or the NPC is under 30% health (a villager then runs). Children never fight and are not drawn in; iron golems are vanilla.
- **Registered where:** blocks `stall_hole` (`Club`) and `urine_puddle` (`GolfGti`) in static initialisers of classes touched at init, as `stall_window` and `fuel_spill` are; attachments `bladder`, `relieving` in `Relief` (`Relief.init()` from `Village.init`); payload `relief` in `Relief.init`; the key binding in `ReliefClient.register`, called from the client initialiser. No new sounds, particles or entity types.
- **Cut or uncertain:** no guard with bare hands; fighting NPCs now path to the player (1.77.0: re-found every 10 ticks, with the old straight step as a fallback when no path exists); the closet is lined with black concrete but light comes in through the opening; the refill spawn could duplicate a dancer if a chunk's entities load after its block ticks; the man's wide stance (0.7 rad a leg) and the shortest build with her legs together want a look.

## 1.69.0: consensual play: trait, limits, trust, orders, collar and leash, marks, words, begging, denial

- **Not seen in game.** Nothing here was run in a client or on a server. What exists: the build and 234 tests (`ConsentTest` is new: trait share, attitude spread, eligibility of children and the frightened, trust gates, decline-then-stop, tolerance, aftercare against walking off, denials, begging reveal, mark fade, wash-off). The menu layout, the overlay sheets (UV rectangles for the two models are read from the model code, not tried), the poses chosen for the orders, the leash following, the sounds and every line of dialogue are unverified.
- **Trait and limits (`Consent`, pure):** from `Person.bits`, salted: one in four has the trait (stable). For each of six plays (orders, begging, words, spanking, holding back, collar) an attitude: enjoys 40%, puts up with 40%, will not 20%, stable per character and play. Trust 0..100 per player and character in attachment `trust` (persistent map by player id, as `Courtship.LIKING`), default 20; `limits_known` (same shape) is what the player has learned. Thresholds: orders 10, begging 25, words 35, spanking 45, holding back 55, collar 60, public collar/leash 80 plus `Onlookers` AMUSED. `decide`: below the threshold NOT_YET; will not: DECLINES once, STOPS_PUSHED the second time (-15); puts up with: OK four times then STOPS_TIRED (-5), from the third each costs 2 trust; enjoys: OK, +2. Aftercare +6 (rest stage ran 60 ticks or more), walking off -4, a blow on her -30 and a stop, safeword 0.
- **Starting (`Play.invite`, all checks in one place, each says why in the action bar):** adult rule, not a child (`isBaby`), alive, not `Holdup.afraid`, no weapon or gun in the main hand, the trait (else `Play.decline`: polite no; a villager's liking falls by 2), trust at least 10, indoors for both, nobody busy, `Arousal.ready`. Entry points: villager: courtship menu action `PLAY` (liking 45; on `TALK` one with the trait and the liking may hint, `play_hint`); VIP dancer: new button in `DancerChoiceScreen` -> `PlayStartPayload` -> `DancerEntity.play` (needs `Play.acquainted`: tipped to the top or a bedroom visit, creates the trust entry), checks trait and trust before the bedroom's price is taken, then `lead()` begins the session at the bed instead of the scripted scene; streetwalker: `Services.PLAY` (outside `COUNT`, so the service tests stand), price 40, checked in `buy` before payment, session begun in `come()`; refund if it cannot begin.
- **The session (`Play`, `Intimacy.beginPlay`):** a scene with `play` set: the two stand hand in hand dressed (stage 3600 ticks) then the usual lying-together stage; `use` opens `PlayScreen` (via `LovePose.early`) with a button to the old `PositionScreen`; acts chosen there are capped at 700 ticks in play. State to the menu in `PlayStatePayload` (ten varints), actions in `PlayChoicePayload`; every action is validated against `SESSIONS` (the player's own, partner alive, grown, unafraid, still the scene's partner), then `Play.attempt` -> `Consent.decide`. Orders restage the scene without a finale (none brings anyone to the end): strip (`undressBoth`), kneel (STAND/KNEEL, apart oral+0.45), crawl (STAND/BENT facing him at 1.1), present (STAND/BENT back to him at 0.7), hold still (hands). **Spanking:** menu or a bare hand on the partner (`Melee.strike` hook, plus `AttackEntityCallback`; inside a session she is never struck, a weapon ends it with the hurt penalty); needs the partner bent (`BENT`); `ENTITY_PLAYER_ATTACK_WEAK` pitched up, moan or gasp/whimper/grunt by attitude (`Voice`); attachment `marks` 1..5, synced, one level per 4800 ticks. **Words:** six phrases (MINE GOOD OWNED PLEASE LOVED NAUGHTY, drawn in Latin whatever the language; the menu labels are translated) on chest, belly, back, buttocks, thigh, only on bare skin; attachment `writing` (one char a place), synced, gone after a day, rain or water. **Begging:** she asks (every 900 idle ticks, or on "Make them beg") only for what she enjoys and trust allows; at the last 50 ticks before her climax she begs to be let; the player answers allow or refuse. **Denial (`Intimacy.hold`/`release`):** in the window before a partner climax the build is stopped, held (up to 1200 ticks, then released), the rise starts again a third short; allowed 3 times if she enjoys it, once if she puts up with it, never if she will not (the button is greyed once she has said so; pressed again it ends the session). A released hold gives louder moans, more hearts (10 against 4, at five moments), +3 trust. The climax is not longer (the clock's length is fixed); stronger means louder and more hearts only.
- **Stopping:** safeword -> `Play.safeword` then the old path: no penalty. Her stop (`Play.stop`: message, `Intimacy.interrupt`, dress, trust change) on a second press of a refused play, tolerance used up, a blow, or fear. Sneaking or walking off ends the scene as before and counts as walking off unless the lying-together stage had run 60 ticks (`Intimacy.lastRest`).
- **Collar and leash (`CollarItem`, `LeashItem`, items `collar`, `leash`, recipes in `gen_items.py`: leather + iron nugget):** used on a villager: if it has the trait, likes the player (45), trusts (60) and does not refuse collars it wears it (`Play.collarOn`), used again it takes it off; in a session by the menu (needs the item; dancers return it at session end). Drawn on the neck as a band in the sheet below. The leash, held in either hand, makes a collared villager walk after the player (`WALK_TARGET`, as partners follow); let go if the item is put away, 20 blocks, fear. Not done: crawling on the leash during a session, leashing dancers.
- **Seen (`MarkLayer`):** one `FeatureRenderer` for villagers, dancers and streetwalkers: the model is drawn again with a generated 512 x 512 sheet of the same UV layout (made at first use from a 3x5 font in the code, cached by state) holding the collar band, red on the buttock boxes (alpha by level) and the words at fixed rectangles. Left buttock and thigh of the villager model are mirrored boxes: words read reversed there. Marks and words show only when the skin is bare (`Play.bare`); the collar always.
- **World:** every 20 ticks `Play.watch` (villagers near a player): marks fade, writing washes, leash held or released, and outdoors a collared, leashed or written-on (bare) villager is shown to grown villagers with `Onlookers.display` (the same reactions and gossip as scenes, never a child); a collared one outdoors without trust 80 and a bold temperament takes the collar off (-3 trust), one under trust 15 takes it off anywhere.
- **Registered where:** attachments (`trust`, `limits_known`, `collar`, `marks`, `marked_at`, `writing`, `written_at`, `leash`, `playing_with`) and the three payloads in `Play.init` (from `Village.init`); items `collar` and `leash` as static fields of `GolfGti` (creative tab entries beside the car key); client: `PlayClient.register` and the `MarkLayer` in the existing feature callback. No sounds, blocks, entities or particles added.
- **Cut or uncertain:** reversed roles; crawling along on the leash within a session; dancers on a leash; a longer climax; Cyrillic words on the skin; the quality of the poses (kneel, crawl, present reuse `KNEEL`, `BENT`, hands) is a guess; the left side words are mirrored on villagers; a spanking needs the partner bent but not specifically across a lap.

## 1.70.0: the Molotov cocktail

- **Not seen in game.** Nothing was run in a client or on a server; only the build and unit tests (`MolotovTest`) ran. Balance, the held pose, the flame icon and the thrown tumble are unverified. (1.71.0 replaced the flat icon with a 3D model; see below.)
- **Item** `golfgti:molotov` (stack 8): shapeless glass bottle + fuel canister + string. Not fillable at the pump (cut). Icon and models from `tools/gen_looks.py` (`golfgti:lit` / `golfgti:flicker` predicates, registered in `MolotovRenderer.register`).
- **Lighting and throwing (`MolotovItem`):** hold use to draw back, release to throw (needs 3 ticks), speed 0.6 to 1.1 over 12 ticks (`Molotov.throwSpeed`). Lit if, at release, flint and steel or a fire charge is in the other hand (1 durability / 1 charge), or fire, lava or a lit campfire is within 2 blocks, or the thrower burns. Otherwise unlit. No timer.
- **Entity (`MolotovEntity`, registered statically in `GolfGti` like dynamite):** breaks on the first block, entity, car part or water. On water: splash only. Unlit: an unlit `FUEL_SPILL` pool. Lit: pool ignited at its first cell (existing `FuelSpillBlock` spreading), only if `doFireTick`; living things within 2.5 blocks burn 5 s, the one struck 8 s plus 2 damage; any `GolfEntity` in range gets `bodywork.ignite(120..320)`. Villagers within 24 blocks are frightened (`Trauma.frighten`). Burn screams come from the existing fire-damage path in `Voice`.
- **Pool (`Molotov.pool`):** 21 columns within radius 2.5, each reached from a neighbour already poured, ground found 0, -1, +1 or -2 blocks from the centre.
- Cut: window-aware car ignition, pump filling, extra AI.

## 1.71.0: a lighter, and a Molotov with its own model

- **Not seen in game.** Only the build and unit tests (`MolotovTest`) ran. The model, the flame flicker, the draw-back pose, the tumble, the glass over the fuel and the Lighter's model are unverified.
- **Lighter** (`golfgti:lighter`, stack 1, `item/LighterItem`): shapeless iron ingot + flint. Right-click plays a lever click and does nothing else. Not used up. In the same creative tab as the Molotov. Model and sheet from `tools/gen_lighter.py` (box case, brass collar, wick, a lid thrown back); lang `item.golfgti.lighter*` in en_us and ru_ru.
- **Lit or unlit (`Molotov.lights`, `Molotov.spendsTool`, `MolotovItem.carriesLighter`):** a lighter anywhere in the thrower's inventory (main, hotbar, off hand; for a non-player, either hand) lights the bottle, creative included. The old ways still work: flint and steel or a fire charge in the other hand, fire/lava/lit campfire within two blocks, a burning thrower. `spendsTool` stops the flint and steel or fire charge being spent when a lighter or a nearby fire did the lighting. With none of them the bottle flies unlit and spills fuel as before. The thrown entity's lit state is the existing tracked `LIT` flag, so the flame shows only when lit.
- **Model (`tools/gen_looks.py`, since 1.76.1):** a 3D item model of a green glass bottle on a 128x128 sheet (30 elements): octagonal slices for body, shoulder, neck and lip, amber fuel painted into the lower part of the glass, a paper label reading PETROL, twine round the neck, a check-cloth rag stuffed in the mouth with a tail. `molotov_lit_a` / `molotov_lit_b` add two crossed flame quads with two flame frames; the `golfgti:lit` and `golfgti:flicker` predicates pick them as before. Display transforms for hand, GUI, ground and fixed are in `molotov_display`.
- **Animation:** the flame flickers by swapping the two models every two ticks (no `.png.mcmeta`). In hand, `Hands.draw` cocks the arm back and up as the bottle is drawn, over `Molotov.CHARGE_TICKS`. The thrown bottle keeps its end-over-end spin in `MolotovRenderer`, with flame and smoke particles from `MolotovEntity.tick` when lit.
- **Known gaps:** on another player's client their inventory is not known, so their drawn bottle shows a flame only when flint and steel, a fire or burning explains it; the thrown bottle is correct for everyone. The glass is translucent over the fuel and may sort oddly. No new fire-starting.

## 1.72.0: NPCs with their own will

- Not tested in-game; build and 275 unit tests passed. Everything below applies to grown villagers only (not dancers or streetwalkers, who have their own service flow), only where the adult game rule is on, and the safeword (End) ends all of it at once.
- **Decision logic** is pure and unit-tested: `Taste` (preferences), `Memory` (what a villager remembers), `Bond` (relationship level, jealousy, perks, home string), `Initiative` (who may make a first move, how keen, waits), `Lead` (role swap). `Will` is the runtime that hooks them into the game.
- **Preferences (`Taste`).** For each of the ten acts of the position menu (`Intimacy.act`: 0 mouth on you, 1 mouth on them, 2 behind, 3 astride, 4 on top, 5 sixty-nine, 6 hand on you, 7 hand on them, 8 and 9 water) a villager likes, tolerates or refuses, stable from `Person.bits`. Everyone likes at least two of the first five. Water acts are liked by one in ten, refused by seven, and never suggested. The hook is in `Intimacy.choose`: a refused act is declined with a line (`Will.allows`), pressed a second time it ends the scene (trust −15, liking −3, and the memory is a bad one); an act not yet open at the level is "not yet". A liked act raises liking +2 and trust +1. During a choosing scene the villager suggests an act it likes, at most twice. Acts open with the level: stranger and acquaintance 0–4, lover 0–7, partner all. A love scene from the courtship menu is now the kiss followed by the villager's own plan (liked acts first, none refused) instead of the fixed four stages (`Courtship.love`).
- **Memory (`Memory`, attachment `golfgti:memory`, a string per player id on the villager).** Count, last game day, good and bad meetings, last outcome, and a hurt that fades 20 per day. Written in `Intimacy.end` through `Will.ended` for undressed, rooted scenes with a player: good if seen through or climaxed with nobody pushed, bad if the villager stopped it or was pressed twice, neutral otherwise (a safeword is neutral and adds trust +1). Missing or broken data reads as empty, so old saves load. It feeds greetings (once a game day within 6 blocks, by level, cold while hurt), willingness (`Bond.loveNeeds` lowers the liking needed for love by level and mood; "not today" after a bad end or a deep hurt) and the initiative score. Lovers and partners also lift the village's gossip of the player once a day, which is the trade discount.
- **Levels (`Bond.level`).** Stranger (no meetings), acquaintance (one), lover (three good, at least twice the bad), partner (the existing courtship partner, from the diamond). Perks: more acts, cheaper love, a better trade price, more advances. Becoming a lover is by memory alone; partner is still the proposal.
- **Initiative (`Initiative`, `Will.advance`).** About every five seconds per player, a villager within 10 blocks and in sight, grown, awake, unafraid, not busy, not fighting, not trading, with liking of at least 30, a good standing in the village, no spouse, and not taken by another player, rolls against a chance from its score (liking, trust, its arousal, level, memory, temperament, less hurt). The player must be idle (no scene, play, dominance, orders, car, weapon in hand, blood). Waits: 5 minutes per player, 10 per villager, 20 after a decline, 5 after an ignored advance; an offer stands 35 seconds. The advance is a chat line with clickable **[Accept]** and **[Decline]** (`/golfgti will accept`, `/golfgti will decline`, no permission needed). Declining costs 1 liking. Accepting indoors starts a love scene with the proposed act first; accepting outdoors makes the villager follow the player for three minutes until both are under a roof and close, then the scene starts on its own.
- **Role swap (`Lead`, `Will.startLead`).** A partner who is dominant (one in three, never the submissive trait), with trust 40 and liking 60, may offer to lead: the player asks from the court menu (**Let them lead**) or the villager offers on its own; either way the player must press **[Accept]** each time. Orders are come here, hold still (about 5 seconds), kneel (sneak next to them for 3 seconds) and be kissed (a kiss scene); each is judged by what the player does and has a deadline. Obeying gives trust +2 and liking +1; letting one go (timeout, or **[Not that]**, `/golfgti will refuse`) gives a teasing line and trust −1. Two let go in a row ends it; at most six orders; a good session adds trust +3 and counts as a good meeting. The villager honours the safeword at once and stops when hurt, afraid or left behind. Nothing touches the player's health. Player limits are a per-player mask of excluded kinds (default none): `/golfgti will limits`, `/golfgti will limit <come|hold|kneel|kiss> <allow|forbid>`. Each kind also needs trust (10, 25, 40, 30), and kneel and kiss in the open need `Consent.publicOk`. There was no existing limits UI for the player, so this is a command.
- **Jealousy (`Will.jealousy`).** Every second, scenes seen by `Intimacy.sightings` that a player is in are checked for a courtship partner of that player within 16 blocks and in sight, once per two minutes. By temperament: the shocked are angry (liking −10, trust −3, a confrontation line, walks to the player), the amused are turned on or hurt, the rest hurt or shrug. Hurt lowers liking and trust and sets a hurt that fades with days; a gift (×3 its worth) or a talk (20) eases it, with a softening or forgiving line. No violence. Group scenes do not exist outside the club night, so "turned on" is only a line, hearts and some arousal, not a join.
- **Moving in and riding along (court menu, partner only).** *Ask to move in here* stores the nearest bed (within 5 blocks) as home on the villager (`golfgti:home`, with the world) and the villager's id on the player (`golfgti:live_in`); one live-in per player, a new one replaces the old, and *Send home* clears it. At night (12500–23000) a live-in partner who is not following walks back to the home point; it also remembers it as its brain home. *Ride along in the car* sets `golfgti:rides` and follow: when the player is a passenger of a car with a free seat (`GolfEntity.hasFreeSeat`) the partner within 12 blocks boards it, and gets out once no player is in it; the old follow code walks or teleports it in between. *Come with me* off ends riding too.
- **Controls.** Court menu (sneak and use a villager): new rows *Ask to move in here / Send home*, *Ride along in the car / Stop riding along*, *Let them lead*. Chat links and `/golfgti will ...` for answers and limits; End is the safeword. Strings are in both lang files, with three variants for most lines.
- **Not verified in game.** Every line, chat link, the walking to find a roof, the kiss scene as an order, the car boarding (seat order, and whether other code ejects the villager), the home walk at night and the hurt and greeting timing. No client rendering was added besides three menu rows; the court menu is taller and may not fit very small windows.
- **Known rough edges.** Only villagers; dancers are unchanged. Initiative state (waits, offers, lead sessions) is in memory and resets on restart; memory, homes, riding flag, limits and live-in are saved. A villager that has moved in has no bed claimed in the vanilla sense, so it may not sleep in it. Greetings use the actionbar and may be overwritten. Ride along only works with the player in a `GolfEntity`, and the villager boards after the player, so it never takes the driver's seat. The shared-bed action, play sessions and the old love scene still exist alongside; a stranger needs more meetings before the later acts open.

## 1.73.0: harder play, the stage, rough tastes and the camera

- Not tested in-game; build, `verifyResources` and 324 unit tests pass, and a dedicated server starts with everything registered (nothing was seen or heard on a client). Everything below is for grown people only, only where the adult game rule is on, and nothing applies to anyone afraid, held up, roped or in a car boot (`Holdup.afraid`, `Drag.ROPED_TO`, through `Kink.captive`). The safeword (End, `/will stop`) undoes all of it at once. Only the partner (villager or dancer) is ever tied, never the player: the 1.72 role swap (`Lead`) was not extended, because every piece here lives in the `Play` session, which has the player in charge.
- **Pure logic, all unit-tested:** `Restraint` (eligibility, the release reasons and their order, how long each thing is borne, the gag's signal, the anchor geometry for furniture), `Edging` (the timer's target, limit, outcome, effects, clock text), `Rough` (verdict for a rough act, the throat's cap and release), `Taste.rough` (the tastes), `Consent.attitudeAt` and the six new plays, `Showtime` (points, payout, bonus, request matching, reputation, who may watch), `Film` (who agrees to be filmed, stance, recordable, price, discovery day, breach cost). Runtime: `Kink` (tying, gear, wax, edging, rough acts, release), `Performing` (the stage), `Filming` (camera, tapes, sale, finding out).
- **New limits (`Consent`, plays 6 to 11):** `BOND` (being tied), `BLIND`, `GAG`, `WAX`, `CLAMP`, `EDGE`. They are asked of the partner exactly as the six old ones are (`Play.attempt`, reached through `Play.allow`): a play under its trust (`Consent.needs`: 50, 40, 45, 45, 50, 55) is not yet; a refused one is declined once and pressed again ends the session and costs trust; tolerated ones count to the session's tolerance. The menu's *Ask* reveals them one by one as before. **Negotiation:** `Consent.attitudeAt` softens a refusal of one of the *soft* plays (blindfold, gag, wax, clamps) to putting up with it, only at trust 90 or more and only for one character in three; the trust falling puts the limit back. Bondage, the clock and rough acts are never softened.
- **Tying (`Kink.bind`).** *Harder play... > Tie to furniture* uses the nearest free cross or stocks within 4 blocks (the `golfgti:st_andrews_cross` and `golfgti:stocks` blocks, whose front faces the room) or, if the session is on a bed and the player carries restraints, the bed frame. The partner stands before the furniture facing it (`Place.FRONT`, the player behind them), arms out and up on the cross (`TIED` = 2), bent forward with the arms held out in the stocks (3), or lying with the arms over the head on the bed (1, the old tie pose). `Intimacy.bind` re-stages the session's scene at the anchor (`Restraint.anchor`: the body 0.55 before the block's centre, the player 0.8 behind it); `Intimacy.unbind` restores hand in hand. Tying bares both, as every standing stage of a session does. Held at the cross or the stocks the partner stays put: orders and acts are refused with a line, but spanking (the stocks pose is bent over), wax, clamps, gag and blindfold work. On the bed, acts may still be chosen, as with the old tie.
- **Gear.** Blindfold, gag and clamps are items (`golfgti:blindfold`, `golfgti:gag`, `golfgti:clamps`) taken from the inventory when put on and given back when taken off or when anything ends the session (creative mode takes none). The state is the synced attachment `Kink.GEAR` (bits) and is *not* saved. Clamps need bare skin. *A gagged partner cannot speak*: `Play.stop` and `Kink.signal` then use the nonverbal signal (three wooden knocks and a stick dropped, `Kink.tap`) in place of the villager's no, and voice cries become muffled grunts. The signal is the partner's stop: it ends the session at once, exactly as any stop does (`Play.partnerStops`, `Restraint.signal`). It is given when a limit is hit, when what is on them has gone on past what they bear (`Restraint.limitTicks`: bondage 150 s, blindfold 150 s, gag 90 s, clamps 60 s, twice as long if they enjoy it), when trust falls under the need of anything still on, and when something they refuse is pressed a second time.
- **Releasing.** Any of: the *Untie* button; the safeword (`Play.safeword` calls `Kink.safeword`); the partner's stop (`Play.stop` ends the scene, `Intimacy.end` calls `Kink.sceneEnded`); a limit hit; trust under the need; any damage to either (`AFTER_DAMAGE`, which also ends the session); the partner afraid or captive; the furniture block gone or the bed tie undone another way; the player more than 8 blocks off; the player logging out (`DISCONNECT`); the end of the session. A one-second sweep drops any rig whose session is gone. None of the state is persisted, so a restart leaves nobody tied, gagged or blindfolded.
- **Wax and clamps (marks).** Wax (`golfgti:wax_candle`, 16 uses, free in creative) on bare skin raises `Kink.WAX` (1 to 5, saved with `waxed_at`) by one, fading a level every 4 minutes (`Consent.markFaded`, run from the existing `Play.watch` pass). It is drawn in `MarkLayer` as drips on the chest, belly, thigh and back, more with more wax; clamps are two silver dots on the chest; the blindfold is a dark band across the eyes and the gag a red strap and ball, all in the same overlay sheet as the collar and the spanking marks, on villagers and dancers (both heads are 8x8x8 at uv 0,0). Reactions follow the partner's attitude: enjoyed gives a gasp, hearts and arousal; put up with gives a grunt and little arousal.
- **Edging with a timer (`Kink.edge`, `Edging`).** In the last seconds before the partner's end (the same window as holding back) *Hold at the edge (timed)* asks the EDGE limit, holds (`Intimacy.hold`) and starts a clock: the target is 40 s if they enjoy it and 20 s if they put up with it, plus 10 s from trust 80. The action bar shows *Edge 0:12 of 0:40* and *you may let go now* once it is up. The partner calls it at 1.5 times the target, at most 55 s (the scene's own wait ends at 60 s). Letting go (*Grant*) at or after the target is a success (arousal +14, or +8 if only tolerated, for both; trust +4 or +2; counts as pleasing the villager in what they remember of the night); before it, a failure (arousal +4, no trust); after the limit, too long (trust -5). The number of holds in a session is `Consent.denials`. Not offered through `Lead`.
- **Rough acts as a taste (`Taste.rough`, `Rough`, `Kink.rough`).** Three acts beside the ten positions: 0 hair, 1 slap, 2 a hand at the throat. Per villager, stable from `Person.bits`: hair is liked by 2 in 10, put up with by 3, refused by 5; slap 2/2/6; throat 1/2/7. Offered as a row of three buttons at the foot of the position menu (*Hair / Slap / Throat*), positions 20 to 22 (`Rough.FIRST_POSITION`), only in an undressed scene with a grown *villager* (dancers say it is not something they do). The client cannot know a taste, so the buttons are always shown and the server declines with a line. `Rough.decide`: a refused act is declined once and asked again it ends the scene (as with the positions, `Will.roughStops`); an act needs the lover level (`Bond.LOVER`) and trust 50, 55 and 75 (the throat); six per scene at most. Effects: arousal (6, or 8 for the throat, if liked, else 1), liking +2 and trust +1 if liked, counted as liked in what is remembered. The throat lasts 1.5 s, hard-capped at 3 s, ends at once on any damage, sneaking or the safeword, is never combined with a gag, ties or another rough act, and no code in it damages anyone. The pose tweak is client-side in `LovePose` from the synced attachment `Kink.ROUGH` (head thrown back for hair and the throat, turned for a slap); sounds are the existing love moans, `Voice` cries and the weak attack sound.
- **The stage (`Performing`, `Showtime`).** On the club's stage floor (a purpur block under the player and a stage curtain within 6 blocks: both clubs' stages and the VIP stage qualify), unarmed and not in a scene: `/stage start`. Not a window: the stall window is a different thing and was not used. Grown, awake, unafraid villagers who are not the shocked ones, within 20 blocks and at most 8, are sent to stand before the stage (`WalkTarget`) and counted as watching if within 11 blocks and in sight (`Onlookers.sees`); that is redone every 5 s. What earns points, sampled every 5 ticks: a spin (300 degrees in 2 s), a hop, two sneak taps in 2 s (a sway), a second of sprinting (a strut), an armour piece off (also by `/stage strip`, which takes one piece per use and, when none is left, bares the skin through the existing undress), the skin bared, and a show of arousal (60 or more while bare; being watched bare raises arousal by 1 per 2 s). A thing repeated within 3 s is worth half. Every 10 s the points become emeralds, `points * min(8, watching) / 4 * (1 + reputation / 200) / 2`, at most 12 at a time, into the inventory with the `Club.TIP` sound. Every 20 to 40 s a patron who tips (the amused always, the indifferent a third of the time) shouts a request (a spin, a hop, a sway, a strut, a garment off, a show); answered within 15 s it pays 8 emeralds raised by the name; unanswered it lapses with a line and costs nothing. Reputation (`golfgti:stage_reputation`, 0 to 100, saved, kept on death) rises by 1 for a set that earned anything and 1 for each request answered. The set ends with `/stage stop`, 6 s away from the stage, death, a scene or session, spectator mode, or logout; whatever `/stage strip` bared is dressed again (armour taken off stays in the inventory). `/stage status` shows the name, the watchers and the earnings.
- **The camera (`Filming`, `Film`).** Craft a camera and use it on a villager: they answer from their own bond, trust and temperament (`Film.ask`). A child never agrees; nor does a stranger or an acquaintance (lover level or more); trust 55 for the amused, 65 for the rest, 80 for the shocked; a no is remembered for two minutes, and asked again sooner it costs trust and is refused. A yes also says what may be done with the tape (`Film.stance`, stable per villager and saved per player on the villager in `golfgti:tape_stance`): *just for us* or *sell it if you like* (the amused say the latter in 4 of 10). The yes covers the next scene within five minutes, with a *REC* line shown while it runs. When that scene ends (`Intimacy.end`, `Filming.sceneEnded`) and it lasted at least 20 s, was undressed, ran to its end, the villager did not stop it, the safeword was not used and the camera is still in the inventory, a *Tape* with the villager's name and the day is given (custom name, lore with the stance, and `custom_data`: partner id, name, day, stance, seconds, and whether they were a partner at the time). Otherwise the footage is gone, with a line. Without a yes nothing is ever recorded: there is no other path to a tape. Keep it, or use it on the club's barman (he is the buyer) for 10 to 40 emeralds by length. Selling one marked *just for us* is a breach: at the sale the day it will be found out is drawn (the next day for certain for a partner, otherwise 7 in 10 within 6 days, else never) and saved on the player (`golfgti:tapes_sold`, entries `villager id;day`). From that day, when the villager is loaded within 48 blocks of the player, they find out: trust -40 (partner -55), liking -30 (-45), a lingering hurt and a bad meeting in the memory (`Will.wronged`), an angry line (three variants), and a partner whose trust would fall under 20, or liking under 15, leaves (`Courtship.leave`). Entries past 30 days are dropped.
- **Controls and recipes.** In a session of play (a villager with the trait, or a dancer, through the existing menus): *Harder play...* at the foot of the Play menu opens a screen with *Tie to furniture / Untie*, *Blindfold / Gag*, *Drip wax / Clamps*, *Hold at the edge (timed) / Let it finish*, coloured by what the partner has said and greyed under the trust needed. Rough acts: the position menu. Stage: `/stage start|strip|stop|status`. Camera: use it on a villager; tape: use it on the club's barman. Crafted: restraints (iron nuggets and leather), blindfold (3 black wool), gag (leather and red wool), clamps (nuggets and an ingot), wax candle (red dye over a candle), camera (iron, glass, redstone), cross (4 dark oak planks and a nugget in an X), stocks (3 planks over two nuggets). All items and both blocks are in the creative tab; the tape has no recipe. Strings are in both lang files at the end.
- **Where things are.** `village/Kink.java` (items, blocks, attachments, all session mechanics), `Restraint`, `Edging`, `Rough`, `Showtime`, `Film`, `Filming`, `Performing`. Hooks: `Play` (actions 11 to 17, `allow`, `attitudeNow`, `partnerStops`, the signal in `stop`, `over`, `Kink.session` every 10 ticks, the wax fade), `Intimacy` (`bind`, `unbind`, `onBed`, `roughPartner`, `undressPlayer`, the rough and furniture checks in `choose`, `Kink.sceneEnded` and `Filming.sceneEnded` in `end`), `Will` (rough tallies, `spoiled`, `wronged`, `pleased`), `Courtship.leave` (now package-private), `Village.init` and the `/stage` command. Client: `KinkScreen`, rows in `PlayScreen` and `PositionScreen`, `MarkLayer` (gear and wax), `LovePose` and `DancerModel` (cross and stocks arms, the rough head). Assets: `tools/gen_kink.py` (in `regen_all.py`, step `kink`) writes the icons, models, blockstates, loot, textures and recipes; `tools/gen_village.py` puts the cross and stocks in the club's VIP bedroom (x 15, z 8 and 9, y -3 in club coordinates, turned west against the east wall; `ClubLayoutTest` checks them and that the room, the door and the bed are still reached). Tests: `RestraintTest`, `EdgingTest`, `RoughTest`, `ShowtimeTest`, `FilmTest`, `KinkConsentTest`, and a new case in `ClubLayoutTest`.
- **Not verified in game.** Everything: how the partner is placed on the cross, the stocks and the bed (the anchor is computed and tested, but their feet, the block collision and whether the arm poses fit the furniture were not seen), the new arm and head poses, the marks, the cloth and the clamps on both models, the models of the two blocks (they pass the angle and range check but were not seen), the wax and clamp sounds, the action-bar clock, the audience walking to and standing before the stage, the spin and hop thresholds, the camera and tape names, the timing of requests, every Russian line, and the height of the play menu with its new button and of the position menu with the rough row on small windows.
- **Known rough edges and cuts.** (1) Only villagers and dancers are tied, never the player, and edging is not offered through `Lead`. (2) Kink exists only inside a session of play, so only the one character in four with the submissive trait can be asked; rough acts are not limited to them but are to villagers at the lover level. (3) The rough buttons are always shown; the server declines. (4) The bed frame is the vanilla bed plus carried restraints; no cuffs are drawn on the bed, only the arms-up pose. (5) The stocks hold the arms forward, not through the board, and the cross arms are a pose, not attached to the beams. (6) Untying leaves the session standing hand in hand at the furniture. (7) The gag signal is a sound and a dropped stick with a line of text, not a visible tap animation. (8) The stage works only on the club's stages (purpur floor and curtain), not a window; moves are read from what the player does (jump, sneak, turn, sprint), so a lag spike may miss one. (9) Audience members walk to the stage but are not otherwise animated; the shocked simply do not watch or tip and are not made to leave. (10) A sold tape's discovery needs the villager loaded within 48 blocks on or after the day (entries wait up to 30 days). (11) Filming is villagers only; scenes with a dancer are not filmed. (12) Permits, clocks, rigs and sets are in memory and reset on restart, which is the safe way for them to fail.

## 1.74.0: the racket, ransom, interrogation and a village that remembers

- **Not verified in game.** Nothing here has been seen or played; the build, the unit tests and `verifyResources` pass. All of it is non-sexual, for grown villagers only (every path checks `isBaby`), and kept apart from the intimacy code: a tied villager is never a partner (next point). The decisions are pure and unit-tested in `dev.golfgti.crime` (tests in `src/test/java/dev/golfgti/crime/`); the other classes in the package apply them to the game.
- **Captives are never partners.** `Captive.held(entity)` is true while the `golfgti:captive` attachment is `BOUND` or `CHAIR` (the pure rule is `Restraint.held`/`mayBePartner`). It is called from `Intimacy.busy` (which every scene start, courtship, couple, orgy, play, will, stall and fight check already uses), from the new `Holdup.cowed` (= afraid or held), which replaced `Holdup.afraid` in Couples, Courtship, DancerEntity, Onlookers, Orgy, Play, Will, FightBack and Indecency, from the holdup aim itself (a captive cannot be held up, so the strip option is out of reach), and from the Relief stream's target filter (a captive cannot be urinated on). Nothing was added to undress, humiliate or use a captive.
- **Items and blocks (all craftable; recipes written by `tools/gen_crime.py`).** Rope (3 string in a column, two ropes), Ransom Note (paper, ink sac), Protection Ledger (book, ink sac, emerald), Warning Placard (paper, stick, ink sac, two), Interrogation Chair (planks and iron, a chair block with four facings). The Buried Cache (`golfgti:stash`) has no item; an interrogation places it. Textures, models, blockstates, the chair loot table and the scar overlay come from `tools/gen_crime.py` (listed in `tools/regen_all.py`, deterministic).
- **Tying and leading (`Captive`).** A rope on an adult villager that is subdued (held up at weapon point, below half health, or asleep) binds it (`BOUND`); next to an Interrogation Chair it is tied to the chair (`CHAIR`, snapped onto the seat, rooted). Hold a rope to lead a bound captive (it follows within 20 blocks); when you are the driver of a vehicle with a free seat, a bound captive within 6 blocks climbs in, and gets out when you do. A rope on a bound captive next to a chair seats it; sneaking with a rope or an empty hand unties it: it flees and holds a grudge. Food in hand feeds it. State is persisted (`captive`, `captor`, `captive_since`, `captive_fed`, `captive_chair`, `captive_origin`) and re-tracked on entity load.
- **Release paths.** Untie; death (starvation or violence, leaving a body as other deaths do); the chair broken or removed; a captive whose owner has not been within 64 blocks for three days (72000 ticks) works itself loose unless a ransom is open; a ransom paid or snatched. Hunger (`Ransom.hunger`): weakened after about 10 minutes without food, hurt after 20, dead after an hour.
- **Interrogation (`Interrogate`, `Resolve`).** Empty hand on a villager in the chair opens a small menu (`InterrogationScreen`, packets `OpenInterrogationPayload`/`InterrogationChoicePayload`): Threaten (needs a weapon or gun in hand; cowards break soonest), Beat (fists or any melee; 2 to 4 harm through the ordinary damage path, so cries, wounds and fear apply), Take a finger (needs a blade), Untie. Each villager has a fixed courage, a break point of 45 to 100 pressure and whether it lies first (two in five do). Outcomes: holds out, lies (gives a false answer, then the truth if pressed again), tells, passes out (30 to 60 seconds of no answers, blows still land), or dies and the information is lost. What is given up depends on the villager: **debt** (emeralds handed over), **stash** (a Buried Cache block placed 6 to 14 blocks off, at the surface or one block under soft ground; a lie gives a spot where nothing is) or **a name** (the nearest villager is marked as holding the take, and robbing it with the holdup menu yields 8 emeralds more; a lie names another). There is no separate safe or code block: the cache is the stash and a code is not modelled.
- **Kidnap and ransom (`Hostage`, `Ransom`, `CrimeState.Case`).** A Ransom Note used on a captive is priced from the captive's worth (twice its wealth); used on a free villager within 48 blocks of where the captive was taken it is delivered as to family, and **where you stand is the handover place**. Stages (persisted, they move by the world clock): delivered, answered, closed. After 1 to 3 minutes the family decides (`Ransom.decide`, from its wealth, the captive's condition, the district's fear of you, your word on earlier ransoms, its courage): pay, haggle for less, refuse (case over), or ambush (told to the player as a payment). The family walks to the place; with the captive within 9 blocks and you within 7, the handover runs (`Ransom.handover`): paid in full, short, snatched (the family takes the captive and runs, only if you carry no weapon), or an ambush (brave villagers come at you, golems target you). A dead captive ends the case, costs the most reputation (word -3, a killing's worth of fear) and gives no ransom. A note goes to a person, not to a door.
- **Protection racket (`Protection`, `Racket`).** The Protection Ledger used on a shopkeeper (mechanic, bartender, car dealer) offers protection; its answer comes from its courage, wealth and the effective fear (`Racket.offer`): pay a weekly sum (2 to 14 emeralds), refuse, or go to the guards. Collection is in person on the due day (days are 24000 ticks of the overworld's clock); `Racket.collect` gives pays, pays sullenly, stalls, closes, flees or resists from the same inputs plus pressure. Pressure comes from what the player does near an enrolled shop: breaking glass (+1), a lit Molotov breaking (+5, hooked in `MolotovEntity`), striking the keeper (+3; shopkeepers cannot be hurt but remember). Enough pressure turns a refusal into payment, or the keeper shuts shop (a persisted day on the shopkeeper; trading is refused), runs (shut for 14 days; the keeper stays in the world, there is no leaving), or shouts for the village (golems target you and the district's mob chance is raised for three days). The ledger in the air lists clients and due days; `/golfgti ledger` does the same. The book is per player, saved with the world.
- **Fear and reputation (`Dread`, `Fear`).** A score from 0 to 100 per player per district (a 128-block square), raised by witnessed acts (beating, wounding, killing, kidnap, arson, windows broken, torture, a body displayed); a witness is an awake grown villager or shopkeeper that can see the player, and unseen acts count for nothing. It fades 3 a day. Levels: wary, feared, dreaded, a terror (a message on the action bar each time it rises). By level villagers keep out of the player's way (walk off; at the top the timid run), the timid will not talk, and from level 3 villager traders give a discount (vanilla gossip). At 70 and over, once a day at most, the brave of the district can come for the player as a mob with improvised tools in hand (`FightBack`, so the player's health never goes below three hearts) and the golems are called. Witnesses call the golems more readily the worse the act and the higher the fear. `/golfgti standing` and the ledger show the standing. No HUD element was added.
- **Lasting injuries (`Scars`, `Injuries`).** A hit that takes a quarter of a villager's health may leave scars, drawn over the skin by `WoundLayer` in a new overlay, on the parts hit (one part if unknown). A broken leg may leave a limp, and a lost leg does; a limp is a slower walk only (no gait animation). Missing fingers are only recorded (a count, set by the finger option); nothing is drawn on the hand. Survivors of a blow of 15% or more remember the player: the timid run on sight and tell others (fear), the brave glare, refuse to trade and join a mob. Scars, limp, fingers and the grudge are persistent attachments.
- **Bodies left as messages (`Message`, `Display`).** A Warning Placard used on the whole body of a person (never a child's) marks it; marked bodies are kept for up to a week instead of the usual ten minutes (`CorpseEntity`) and are counted in the district every five seconds. While one lies there, and for three days after, the district's fear counts 10 per degree higher, the guards are called less, and a village already afraid is likelier to turn. A relative of the dead (one of eight hashed families) who sees it grieves (whimper, flee) or, if brave, goes after whoever placed it. Taking the body away ends the direct effect; the rest lingers three days. A body is not hung or propped: it lies where it was left.
- **Controls.** Rope, ledger, note and placard are used on the villager, shopkeeper or body (right-click); empty hand on a chair captive opens the menu; `/golfgti standing` and `/golfgti ledger`. Strings are in both lang files (new keys at the top), and there is a Crime page in the manual.
- **Not verified in game.** All of it: the tied villager's behaviour (rooting against the brain), seating on the chair, a captive boarding a car (seat order depends on the player already driving), walking to the handover and its timings, how often the mob and avoidance trigger, the discount through gossip, the chair and cache models and textures, the scar overlay on every villager model, the menu in small windows. The action bar messages may overwrite each other.
- **Known rough edges and what is left out.** Captives are adult villagers only (not dancers, streetwalkers or shopkeepers; shopkeepers are racket clients only). No boot (the existing boot holds bodies, not the living): a captive rides a free seat. No finger or limp model. No door placement for notes. The racket's "flees" is a long closure, not a departure. Fear is per 128-block district, not per village. The avoidance and mob timers, the arming of a mob and the interrogation cooldowns are in memory and reset on restart; standing, ledgers, cases and everything kept on the villagers are saved. Fear discounts apply to villager traders only, not to shopkeepers.

## 1.75.0: rounder bodies, finer skin, body types and soft motion

- **What was asked.** Smoother anatomy (a few small rotated cuboids per curve), finer nude skins, bodies that differ from one character to the next, a screen for the player's own body, and a little spring on breasts, buttocks and belly. Everyone drawn is an adult; nothing changes for baby villagers and nude rendering stays impossible for them (`Body.nude(grown, bare)` is the one rule, used by `CitizenModel.show`, `CitizenRenderer.BodyLayer` and `BarePlayerLayer`, with a test).
- **Resolution (what the numbers really are).** The villager and dancer sheets were already 128x128 files that the models read as 64x64 (two pixels to a model unit; `TexturedModelData.of(data, 64, 64)` is unchanged and is why no UV in Java moved). The bare skins are now 256x256, four pixels to the unit: `citizen/*_bare.png`, `citizen/player_man_*.png`, `citizen/player_woman_*.png`, and the dancers' `dancer_*_topless.png` and `dancer_*_nude.png`. The clothed sheets, children's sheets and every other costume stay 128x128 and are byte-identical to 1.74.0, so a clothed figure looks as before. `CitizenSkinsTest` was changed only to expect 256 for `_bare`. Because the model works in units and the sheet is read by fraction, MarkLayer (its own 512x512 sheet in the same 64-unit layout), WoundLayer (64x64 sheets) and the job layer need no change for the finer skins. The head, hair, bun and cane of a bare villager are the 128 sheet's pixels laid four by four.
- **How the skins are made.** `tools/folk_art.py` took `scale(ppu)` (2 for clothed, 4 for bare; `K` is how many fine pixels make one of the old grid, so the pixel-pattern details like fingers and toes keep their shape). `paint_bare` in `tools/gen_citizens.py` paints the body on the fine sheet from the same point-on-the-body functions as before, with the form under the skin shown 1.7 times as plainly, `soften` (a 3x3 blur inside each face rectangle only, so nothing bleeds between faces that are not neighbours on the body), the small parts (cleft, shaft, sac) laid from their coarse painters, and the extra curves. Pubic hair is softer. Dancers: `dancer_art.fine` takes the 2-pixel sheet of the topless or nude costume, lays each pixel as four, softens it face by face and paints the extra curves; the other five costumes are untouched. Body hair is no longer baked into the bare sheets (only the pubic patch is): see below.
- **Extra curves.** `CitizenModel.data()`: per breast a slope above (`top`) and an outer flank (`side`); per cheek an underside (`low`); `lumbar` above the cheeks; `belly` (shown for heavier builds, drawn out by `Body.belly()`); `delt` on each arm (a 0.3 dilated shell: the round of the shoulder); `pec_right`/`pec_left` for men. Their boxes are integer sized, laid in the foot of the sheet and the strip right of the skirt (`tools/folk_art.py` `EXTRAS`); `DancerModel.data()` has `top`, `side` (bust) and `low` (cheeks) in the free strip under the arms and legs (`tools/dancer_art.py` `EXTRAS`). All are children of what they round, so they take its scale and, on the dancers, the existing bounce. They are visible only when `Body.nude`: for dancers the bust curves from the topless costume, the cheek curves in the nude one. `WoundLayer` leaves them out when it draws wound sheets (`CitizenModel.curves()`, `DancerModel.curves()`), since the wound sheets have other things where they lie. About 11 more cuboids on a bare villager, 6 on a dancer. `BodyUvTest` reads the cuboids out of the two model sources and checks that every UV rectangle is in the sheet, that none overlap, that boxes are whole units, and that the curves are painted on the bare sheets and absent from the clothed ones.
- **Body types (`village/Body.java`, pure, `BodyTest`).** From the UUID (a mix of its bits, independent of `Person.bits`, so nothing existing moves): height 0.93 to 1.05 (women 0.01 lower, elders 0.02 lower), build (slim, average, heavy, muscular, with different odds for men, women and elders), bust 0.8 to 1.3 and hips 0.9 to 1.22 for women (men: hips 0.94 to 1.06), body hair level 0 to 3 (women at most 2), age young or mature, elders old (the elder flag of `Person.elder`). It is the same on server and client with nothing to sync: it is derived from the id both have. `CitizenModel.show(..., Body)` applies build as limb and trunk thickness, the waist a little narrower for a woman, the bust and hips, and the curves; `DancerModel.apply` multiplies the dancer's own `Figure` by the same. Height is a render-only scale (`CitizenRenderer.scale`, `DancerRenderer.scale`), so hitboxes and the scene fit are untouched; it is left at 1 for a villager in a scene, whose poses are fitted to the standard figure (so a villager's height changes at the moment a scene starts or ends).
- **Hair and age as sheets of their own.** `tools/gen_citizens.py` writes `citizen/hair_man_1..3.png`, `hair_woman_1..2.png` (white strands on the bare layout; `folk_art.hair_dot`) and `age_man.png`, `age_woman.png` (translucent creases and spots; `folk_art.age_line`). `BodyDetail` draws them over a bare body with the model once more: the hair tinted dark brown going grey with age, the age sheet at 110 alpha for mature and full for old. `CitizenRenderer.BodyLayer` does it for villagers, `BarePlayerLayer` for the player. Dancers get no hair or age sheet (young and mature only, hairless apart from what the skin has).
- **The player's body screen.** F9 (`key.golfgti.body`, `QualityClient`) opens `BodyScreen`: build, skin tone (or the one nearest the player's own skin, as before), body hair and, for a man, size, each button stepping through its choices; the first choice of each is "Usual", which is the body the player had before (`Body.player`: average build, a woman's bust 1.12 and hips 1.06, a man's hair medium, no hair for a woman, tone and size as before). The choice is packed in an int (`Body.Options`), sent as `BodyChoicePayload`, clamped by the server and kept in the persistent, copy-on-death, sync-to-all attachment `BodyChoice.OPTIONS`, so everyone who sees the player undressed sees it and old saves have none. A page `body` in the owner's manual (both languages).
- **Soft motion.** `village/Jiggle.java` (pure, `JiggleTest`): a damped spring in two axes (up, forward) advanced by absolute time in steps of at most a quarter tick, bounded, reset after a gap of ten ticks or a jump back, and unchanged when advanced to a time it already reached (so second render passes change nothing). `SoftBody` (client) keeps one per bust, buttocks and belly per entity, drives them by how the entity's velocity changed at the last tick, by each footfall of a walk and, in a scene, by the second difference of `Pace.beat`, and `CitizenModel.soft` moves the bust, cheek and belly parts by it (heavier busts and hips swing further, a fuller belly more). Idle bodies do not move. The dancers keep their own older `Bounce` springs for bust, cheeks and hair, which carry their extra curves; they got no belly spring.
- **Controls.** F9 for the body screen. Everything else is automatic.
- **Not verified in game (nothing could be run here).** All of it: how the extra cuboids sit against the old boxes (the tilts and offsets were chosen on paper, and z-fighting where a curve is nearly flush is possible), whether builds look right (the limb and trunk scales may clip the hanging arms or poke through hips in some poses), how the hair and age sheets lie on the body, the swing of the springs in a scene (the sign of the thrust drive was not checked against the pose, and the amplitude is a guess), the body screen's layout at small window sizes, and the player's change reaching other clients. The textures were looked at as flat sheets only. Build, unit tests, the asset check and a dedicated server start were run, not a client.
- **Known rough edges and what is left out.** The finer skins have the old head: the face is the 128 sheet's pixels four by four, so the body is sharper than the head. Muscle and fat shading in a bare sheet is that of its look, not of the build chosen for the character (the build shows in the shape, not in the paint). Clothed villagers also take the new heights, builds, bust and hips (the body types are for everyone grown), but none of the curves. The curves are flat skin with a little shading and no navel, nipple or hair of their own, and the marks (`MarkLayer`) are not painted on them. A villager's height pops at the start and end of a scene. Dancers in other costumes (and streetwalkers' street clothes) have no extra curves. Hair on a bare body is a stipple over the skin, and the colour is one dark brown (grey with age) whatever the head's hair.

## 1.75.1: women keep their earlier bodies

The new bodies of 1.75.0 stay on men; every woman (villagers, elders, the woman player, the club dancers) looks as she did at 1.74.0.

- **The switch:** `Body.rounded(female)` (`!female`) is the one decision. Used by `CitizenModel` (curves, build/trunk/limb/belly scaling and hips from `Body` only for men; women use `Body.legacy(look bust, hips)`; her spring uses `Body.AVERAGE_BODY` and never moves the belly), `DancerModel` (no curves, no body-type scaling, no arm/leg limb scale), `CitizenRenderer` (no height scale), `BodyDetail` (no hair/age sheets), and `Body.Options.forSex`/`Body.with` (a woman's build and hair choices are ignored).
- **Skins:** women's bare sheets, `player_woman_*` and all dancer sheets are generated as before (128x128, hair painted in): `tools/folk_art_v1.py` is a frozen copy of the 1.74.0 `folk_art.py`, used by `tools/gen_citizens.py` for women; `tools/dancer_art.py` and `gen_village_blocks.py` are back to 1.74.0. `hair_woman_*` and `age_woman.png` are gone. The textures are byte-identical to 1.74.0.
- **Stays:** the soft-motion spring (bust and buttocks on women, by a fixed amount; dancers keep `Bounce`) and everything men got.
- **Body screen (F9):** while the player is the woman of a scene it shows the skin tone only; otherwise all four rows. A player's role is per scene, so stored build and hair are kept but not used for a woman; there is no server-side wipe. The rule is applied where bodies are drawn, so other clients see the old body too. 1.75.0 saves load unchanged.
- **Tests:** `BodyTest` (the rule and `forSex`; a woman's choices change nothing), `BodyUvTest` and `CitizenSkinsTest` (women's bare sheets are 128 and carry no curve regions; no dancer sheet carries curves).
- **Not seen in game:** no client run; a woman's spring and the screen for a woman player are untested visually.

## 1.76.0: the new items redrawn as 3D models

Every item and block added from 1.69 to 1.75 was a flat 32x32 icon or a plain box. They are now models of boxes, all written by
**one generator, `tools/gen_looks.py`** (helpers in `tools/looks_core.py`, `looks_gear.py`, `looks_misc.py`, `looks_paper.py`, `looks_furn.py`,
`looks_text.py`). Registry ids are unchanged; only names, recipes and looks changed. (1.76.0 drew the play gear as car parts, which was a misreading
of the request; 1.76.1 below redraws it. The structure described here still holds.)

- **How a model is made.** Each item has a 128x128 sheet of named material patches (`Sheet.add`), and `Model.box/bar/loop/trail/link/octa/sphere` cut
  every face's UV from the patch of its material at 4 sheet pixels to a unit (`"=name"` takes the whole patch, for a face painted for itself, e.g. the
  cassette label; `Sheet.alias` names a rectangle inside a patch). The game turns an element by 0, 22.5 or 45 degrees only, so a round band is a regular
  16-gon of boxes (`Model.loop`) and a round column a prism of four boxes (`octa`). Models face +z like a sprite and use the display transforms of generated
  items. `looks_core.preview(name, kind)` and `render` draw a model with a small z-buffer renderer (not the game): that is how every model was looked at.
- **UVs are 0..16.** The game reads a face's `uv` in 0..16 whatever the size of the sheet (`texture_size` is only for editors). The 1.76.0 models wrote pixel
  positions (0..64), which the game would have sampled wrongly; `Model.uv` now divides by `size / 16`, and `LooksModelsTest` checks that every UV is in 0..16.
- **Removed generators.** `gen_kink.py`, `gen_lighter.py` and (1.76.1) `gen_molotov.py` are gone (their steps too); `gen_crime.py` keeps only the scar overlay,
  the chair's item model and loot table, and the cache's blockstate; `gen_items.py` no longer draws the collar and leash. `kink_steel.png` is unused and deleted.

| Item or block | Look and model (1.76.1) | Moves |
|---|---|---|
| Restraints (`restraints`) | two padded oxblood leather cuffs with cream plush lining, stitched strap, steel buckle and D-ring, joined by a steel chain (130 elements) | none |
| Blindfold | padded black satin mask with quilted eye pads, nose gap, gold piping and a satin tie off each side (32) | none |
| Gag | red rubber ball of stacked octagonal slices with breathing holes, black stitched leather strap with a steel buckle (52) | none |
| Clamps | two small steel tweezer clamps with red rubber tips and brass sliders, joined by a fine chain (70) | none |
| Wax candle | red wax candle with drips in a brass chamberstick with a finger ring, three flame frames (83) | flame leans (predicate `flicker`) |
| Camera | handheld camcorder: lens barrel with focus ring and coated glass, flip-out screen, viewfinder, foam microphone, hand strap, red record light (40) | record light blinks while held (`blink`, model `camera_off`); raised to the eye in first person |
| Tape | video cassette with window, reels, spine label and a hand-written label, drawn half out of its card sleeve (20) | none |
| Collar | studded black leather collar with a stitched buckle strap, buckle and an O-ring hanging at the front (56) | none |
| Leash | leather leash with a stitched hand loop, brass sleeves, ring and swivel snap hook (32) | none |
| Rope | coil of three layers of hemp rope with a whipped binding and a loose end (148) | swings and turns in first person while the hand swings |
| Ransom note | letters cut from a magazine on scraps of their own colour, taped and pinned, a folded corner and a curled foot, coffee ring (12) | held out in first person |
| Protection ledger | worn ledger: cloth boards with a stamped frame and label, leather spine with bands, corners, page block, ribbon; second model open with ruled, written pages (13 / 13) | opens for 2.5 s after use (`open`), brought up to read |
| Warning placard | three rough planks painted THIEF / PAY UP with runs, battens, nails, hung on a cord with a knot (20) | none |
| Lighter | brushed steel flip lighter: engraved case, brass base, perforated chimney, flint wheel, lid thrown back on its hinge (19); two lit models with flame | flame for 1.8 s after a flick (`lit`, `flicker`), tilted in hand |
| Molotov | green glass bottle with fuel, label, twine, rag (30); two lit models | `lit`, `flicker` as before |
| St Andrew's cross | heavy timber X of two lapped beams on a plinth with braces, iron bands, crossing plate and bolts, four eye plates each with a chain and a leather cuff (143) | none |
| Stocks | two iron-capped posts on sleepers, two boards with a neck hole and two wrist holes, hinge, hasp and padlock (67) | none |
| Interrogation chair | plank chair bolted to the floor with iron plates, stretchers, slatted back, arm rests with two straps each, leg straps (70) | none |
| Buried cache | turned earth with clods, roots and stones, a half-buried strongbox with iron bands and a lock, a burlap sack, coins and a shovel (43) | none |

Furniture models are drawn facing south and turned half a turn by the blockstates (`block_state` in the generator), so the front still
looks the way the block faces; the cache has no facing. Footprints, selection boxes and `VillageDecorBlock` shapes are unchanged.

- **Worn on the body** (`client/render/MarkLayer`, painted at 8x on the skin overlay): the collar is a stitched leather band with silver studs, a buckle and an
  O-ring at the front; the blindfold padded black satin with gold piping and a knot with two tails at the back; the gag a stitched leather strap with a red
  ball with breathing holes and a steel buckle behind; the clamps two small steel clamps with red tips and a chain between them. Shaded with `band` (leather,
  satin or twill), `disc`, `clamp`, `buckle` and `stitching`. Restraints on wrists are not drawn as a layer.
- **Animation** (`client/render/ItemFx`): model predicates `blink`, `flicker`, `lit`, `open`; first-person poses for the camera, ledger, lit lighter, note and
  rope (added to the existing `HeldItemRendererMixin` chain, after the weapon cases); a tooltip line under the name of the plain items (key
  `<translation key>.tooltip`, at the end of both language files).
- **Recipes** (all in `gen_looks.py`): restraints = leather x2 + chain + iron nugget x2; blindfold = black wool x3 + string, makes 2; gag = leather x2 + red wool +
  iron nugget; clamps = iron nugget x2 + chain, makes 2; candle = red dye + candle + gold nugget; camera = iron ingot x7 + glass + redstone; collar =
  leather x4 + iron nugget; leash = leather x4 + chain; rope = string x3, makes 2; cross = dark oak planks x4 + leather x2 + iron ingot; stocks = dark oak
  planks x3 + iron ingot x2 + iron nugget; chair = planks x3 + leather + iron ingot x2; ledger = book + ink sac + emerald; warning placard =
  oak planks + string + red dye, makes 2. No recipe needs a car item. The plain names are restored in both languages (Restraints, Blindfold, Gag, Clamps,
  Wax Candle, Camera, Tape, Collar, Leash, Rope, Protection Ledger, Warning Placard, Interrogation Chair, St. Andrew's Cross, Stocks).
- **Checks.** `LooksModelsTest` checks that every redrawn model has its sheet, UVs in 0..16, boxes in -16..32, only legal angles, and existing override targets;
  `verifyResources` and `tools/regen_all.py --check` pass.

## 1.76.1: play gear, camera and tapes as real objects

**The correction.** 1.76.0 built the play gear from car parts (seat-belt cuffs, gear-knob gag, jump-lead clamps, hub-cap candle, timing-belt collar, tow-strap
leash, exhaust-pipe cross, dashcam, car cassettes and so on). That was a misreading of "rely on the level of detail of the car-related items": **the car
items are the benchmark for detail, not a theme.** Nothing among these items is made of or styled after car parts any more.

**The benchmark, measured** (from the committed assets): the fleet's item icons are 64x64 sprites of 800-1000 colours (Golf 988, coupe 883, saloon 812) and the Golf's
mesh has 53 named parts on 2048x2048 atlases; the workshop part icons are 32x32 with 14-41 colours; the 3D workshop blocks run from 8 boxes (customs workbench,
on a 128x128 sheet of 4989 colours) through 9 (tool chest, tyre stacks) and 12 (fuel pump) to 43 (oil drum); the weapons are 12-41 elements on 64 or 128 sheets of
300-1000 colours (shotgun 38 elements, 128x128, 830 colours; revolver 25). Every item here now has a 128x128 sheet of 1100-6300 colours, with materials shaded by
several lit and shadowed tones, warm lights and cool shadows, edge wear, stitching, grain, bolts, labels and hand-written text; item models have 12-148
elements (cuffs 130, candle 83, camera 40, Molotov 30, lighter 19, ledger 13, note 12) and furniture 43-143.

**What each looks like now** is in the table above. Names, tooltips and recipes are the plain ones again (names from 343137e; tooltips describe the real object
in a line; recipes start from the 343137e ones with chain, string, leather, gold nugget and planks).

- **Fixed on the way:** the 1.76.0 models wrote face UVs as sheet pixels (0..64) where the game reads 0..16, so they would have drawn the wrong parts of their
  sheets; all UVs are now 0..16 (see 1.76.0). The Molotov (30 elements on a 128 sheet, was 8 on a 32 sheet) and the lighter (19, was 7) are redrawn too.
- **Done:** all 15 items and 4 blocks redrawn; `MarkLayer` overlays match the new items; a rope pose in first person (turn and tug on a swing).
- **Not done:** cuffs are not drawn on the wrists of a tied partner (there is no worn-cuffs state and the arm layout differs per model); the rope pose follows the
  hand swing, which is not confirmed to fire when tying; the camera has no recording state beyond the blink.
- **Not seen in game** (no client could be run; previews are from the small renderer in `looks_core.py`, which is not the game): every model in hand, in the item
  frame and on the ground (the display transforms are untested and some models, such as the cross and the chair, are tall); the 3/4 look of the thin boxes at
  the game's lighting; flame cutouts (transparent pixels are assumed to be discarded); how the worn layers sit on a real villager; the furniture turned by its
  blockstates against where a captive stands. Block models stay inside the old footprints (cross and stocks have shapes of 24 and 22 units).

## 1.77.0: directing villagers

Point at a grown villager and tell them where to stand, sit, lie, kneel or follow, to herd them into houses and the like. `./gradlew build` (with `verifyResources` and the unit tests) and `tools/regen_all.py --check` pass; **nothing was run on a client**.

- **Controls** (both rebindable, category Golf GTI, listed in the key-help overlay F6 and on the new manual page `directing`). `]` (`key.golfgti.direct`): aimed at a villager (24 blocks, in sight) selects them, another one adds (up to 8), sneak on a selected one deselects; with villagers selected and a block aimed at (48 blocks) it sends them there. `[` (`key.golfgti.direct_mode`) cycles the instruction stand, sit, lie, kneel, follow, release; sneak + `[` clears the selection. A mouse-wheel-while-held chooser was not built: a cycle key plus a HUD line is simpler. Follow and release need no block. Release only frees villagers with an order of yours and clears the selection. A HUD line above the hotbar (`DirectClient`) shows the count and instruction; selected villagers get an `END_ROD` spark over the head, client side, for that player only (the server sends `DirectStatePayload`: mode and entity ids). The client sends only `DirectPayload(PRESS|CYCLE|CLEAR)`; the server raycasts from the player's own eye and rotation, so no client position is trusted, and rate-limits to one action per 4 ticks.
- **Obedience** (pure: `Directing.judge`, tested in `DirectingTest`). Never directable: children (explicit `isBaby` in `Direct.select`, in the facts and in `Directing.judge`), the dead, captives (use the rope), the sleeping, villagers at work (a profession in the WORK activity, a customer, a dealer villager), and the busy (a scene, a fight, riding, on a leash). Then, in order: **Bond** (partner, or lover with trust >= 35, or a submissive-trait villager with trust >= 40, >= 55 to lie down): all modes. **Fear**: a weapon in the player's hand with the villager within 20 blocks in sight, or the district standing (`Dread.effective`) >= 58: they comply, unless the defiance roll succeeds: percent = clamp(courage - 40 if armed - min(50, standing/2) - 20, 0, 90). A defier refuses (courage >= 70), or by their id calls for help (`FightBack.summon`, the existing call) or runs (`Trauma.frighten`). A fear order is witnessed as `Fear.Act.COMMAND` (weight 2: it adds district fear but never calls guards). **Favour/payment**: only stand and sit; liking >= 40 does it free, otherwise 2 emeralds from the player's inventory (free in creative); nothing if the memory's hurt >= 30. Lying, kneeling and following are refused to strangers. Else a refusal line (3 variants per kind, both languages, at the top of each lang file under `golfgti.direct.*`).
- **Coercion rule (hard separation).** A villager obeying out of fear is coerced: `Holdup.cowed(entity)` now also returns `Direct.coerced(entity)`, the predicate that `Intimacy`, `Courtship`, `Couples`, `Kink`, `Play`, `Filming`, `Performing`, `Orgy`, `Onlookers`, `Indecency`, `Will`, `DancerEntity` and `FightBack` already use to exclude villagers. It is true while a FEAR order is live and for `Directing.COOL_OFF` = 6000 ticks after it ends (the persistent `golfgti:direct_cool` attachment, set when the order is given to the order's longest life plus the cooling-off, and again when it ends). The pure part is `Directing.coerced(route, now, coolUntil)`, tested for every route. Bond, favour and paid orders are not coerced. There is no undress or sexual instruction among the options.
- **Movement.** Server only: `Direct` (world side) and `Directing` (decisions). The directed are in a small weak map (`LIVE`), filled on `ENTITY_LOAD` from the persistent `golfgti:directed` attachment and emptied on unload; nothing scans all villagers. Walking is the villager's own brain: `WALK_TARGET` is re-asserted every 2 ticks (speed 0.6, 0.75 for fear; real pathfinding, doors opened as villagers do) and `getNavigation().startMovingTo` every 20 ticks when idle. Places: `Directing.spread` lays a group over distinct free cells nearest the target (radius 5; `Direct.floor` finds a floor with room for a body); lying on a bed aimed at uses the nearest beds' middles, else the floor. Arrival (within 1.3 blocks) holds the villager: path and walk target are dropped every tick; sit/lie/kneel snap them to the spot and heading; a standing one pushed more than 2.5 blocks away walks back. Postures are the synced `golfgti:posture` attachment drawn by `CitizenModel` through `FolkPose.posture` (the scenes' joint rig, none of their parts); the hitbox stays standing.
- **Every release path** (`Directing.release`, per tick): hurt; stuck (no 0.75 block progress for 160 ticks while walking); owner away (offline or in another dimension) more than 6000 ticks for a bond, 1200 otherwise; time limit (bond 12000 except following, fear 3600, favour 2400, paid 1200); a fear order when the threat (weapon in view or dread standing) has been gone 200 ticks; a non-bond order when the player has been more than 96 blocks away for 600 ticks; the villager being tied up, in a fight or a scene, or riding. Also the release instruction. Following has no time limit for a bond but ends with the owner. Courtship's follow and the night walk home are suspended while an order is live (`Direct.ordered`).
- **Persistence.** The order (owner, mode, route, since, owner last seen, spot, heading, arrived) is a string attachment and tolerates garbage (`Order.decode` returns null and the attachment is dropped); old saves have none. Selections are in memory only. Time limits run on world time, so a long-unloaded villager's order ends on reload.
- **FightBack.** The chase now uses `getNavigation().startMovingTo(target)` re-found every 10 ticks and no longer stops navigation every tick; when no path exists it still steps straight (`MoveControl.moveTo`) as before. Strike, wind-up, reach and the other rules are unchanged.
- **Code.** `village/Direct.java`, `village/Directing.java`, `net/DirectPayload.java`, `net/DirectStatePayload.java`, `client/DirectClient.java`, the posture in `FolkPose.posture` / `CitizenModel` / `CitizenRenderer`, small hooks in `Holdup` (`cowed`, `reach`, `yield`), `Courtship`, `Will`, `FightBack`, `Fear.Act.COMMAND`; manual page `directing` (en, ru); tests in `src/test/java/dev/golfgti/village/DirectingTest.java`.
- **Not verified in game, and rough edges.** Everything client side: whether the lying, sitting and kneeling rig sits right on the ground and on a bed and faces the right way (the rig was reused unseen; lying across a bed is possible), the spark markers, the HUD line, the key defaults. Server side: whether the brain's other tasks fight the re-asserted walk target (panicking villagers may), whether far targets beyond the villager's path range are reached by repeated partial paths, doors, and how a group sorts itself at a narrow door. Hitboxes stay standing when sitting or lying. Fear shows only as the whimper and the lines. A target behind a closed door is walked towards until it counts as stuck. Directing a villager held up with a weapon drops the holdup without a fright. Only villagers: dancers, bartenders, mechanics and dealers are not directable. The selection is not restored on rejoin.

## 1.78.0: a plate carrier and a ballistic helmet

Modern American-style black body armour: `golfgti:plate_carrier` (chest slot) and `golfgti:ballistic_helmet` (head slot). `./gradlew build` (with `verifyResources` and the unit tests) and `tools/regen_all.py --check` pass; **nothing was run on a client**.

- **Items (`combat/BodyArmor`).** Two `ArmorItem`s of a new armour material `golfgti:tactical`: chest 8 and head 3 armour (diamond's figures), toughness 2, knockback resistance 0.05, durability multiplier 30 (480 and 330 uses), repaired with iron ingots, the leather equip sound. In the creative tab after the brass knuckles. Recipes (`tools/gen_armor.py`): carrier = black wool x3, string, iron ingot x3, leather x2 (`WSW/IWI/LIL`); helmet = iron ingot x5, black wool, string x2 (`III/IWI/S S`). Names and a tooltip line in both languages.
- **Against the guns (`combat/Ballistic`, pure, `BallisticTest`).** `ShotgunItem.strike` passes each pellet's or bullet's harm through `BodyArmor.stop`: on the torso under the carrier 0.2 of buckshot, 0.3 of the revolver's bullet and 0.5 of a slug comes through; on the head under the helmet 0.35, 0.5 and 0.75. Arms and legs are not covered. What was stopped wears the piece worn there (one point per four of harm, at least one). Since the zone's harm is cut before it is counted, the wounds, opened heads and blood that follow from `hits.head` and `hits.torso` are cut with it. The game's own armour reduction still applies on top to the total (the `shot` damage type does not bypass armour), and melee is unchanged: it reads `getArmor()` as before.
- **Models (`tools/looks_armor.py`, `tools/gen_armor.py`, step `armor` of `regen_all.py`).** One model each for the hand, the inventory and the body, on 256x256 sheets at eight pixels to the model unit (twice the other items' four), about 2,400 colours each. The carrier (61 boxes): front and back plate bags with rows of webbing and bar tacks, shoulder straps with mesh pads and adjusters, a loop field with a subdued flag and two tapes, a placard with three magazine pouches under shock cord with pull tabs, a cummerbund with side-release buckles, a zipped dangler pouch, a push-to-talk and its lead, a zipped back panel, a radio with knobs and antenna, a drag handle. The helmet (58 boxes): a high-cut shell in four storeys with cut corners, a brim lip, the nape and the pieces behind the ears, accessory rails, loop panels on crown, sides and back with a flag, a night-vision shroud with its shock cords, a strobe, a counterweight pouch, a headset with ear cups, boom and microphone, and a chin strap with buckles and a chin cup. `looks_core.save_model` takes a `credit` (default unchanged, so the other models are byte-identical). Flat `textures/models/armor/tactical_layer_1/2.png` exist only so the material's layer resolves if something else ever draws it as ordinary armour.
- **Worn (`client/render/BodyArmorRenderer`, Fabric `ArmorRenderer`).** The game's flat armour layer is not used. The item's own baked model is drawn on the wearer's `body` or `head` model part: `part.rotate`, a half turn about x (`scale(1, -1, -1)`: the models face south and stand upright, a model part looks north and hangs down), and a shift of `Ballistic.WORN_BODY` (-6) or `WORN_HEAD` (4) sixteenths, which puts the model cell's (8, 14, 8) on the neck for the vest (torso at x 4..12, y 2..14, z 6..10 of the cell) and (8, 4, 8) on it for the helmet (head at 4..12 each way). So it follows sneaking, swimming, head turns and every pose a biped is put in. As `ArmorFeatureRendererMixin` has it for vanilla armour, nothing is drawn on one undressed for a scene and no helmet on the one whose eyes the camera is in inside a car. `BallisticTest` reads the two model files and checks that they enclose a torso and a head at those offsets.
- **Not verified in game.** Everything on screen: the fit against the player's body and second skin layer (the carrier's sides are 0.35 thick between torso and arms and the arms will pass through them when swung, as they do through a vanilla chestplate's), the straps where the head meets the shoulders, the antenna behind the head, the helmet over a skin's hat layer, the GUI and in-hand transforms, how black-on-black reads at the game's lighting, and the translucent item render layer on a body next to the player's own layers. Mobs given the armour get it on their biped model unscaled: a baby zombie's helmet would sit wrong. Villagers (`CitizenRenderer`) and dancers have no armour layer and cannot wear it.
- **Not done.** No leg or foot pieces; no arm guards (they would need models on the arm parts); NPCs do not wear or react to it; no first-person visor or muffled hearing; the helmet does nothing extra against a blunt blow to the head in `Melee`.

## 1.79.0: the village bank

A bank in every kind of village, with two clerks who never leave it and a safe of emeralds that is opened by picking its lock or by blowing it. `./gradlew build` (with `verifyResources` and the unit tests) and `tools/regen_all.py --check` pass. **Nothing was run on a client.** A dedicated server (`./gradlew runServer`, flat world, commands on its console) was: `place template golfgti:village/plains/bank` put the safe (`state=locked,bank=true,facing=west`), a teller window and the sign where the plan has them; both clerks carried `{"golfgti:bank_staff": 1}` and `2` when read back with `data get`; 25 s later, at midnight, both stood exactly on their posts (10.5, 8.5 and 10.5, 4.5 of the template); a primed TNT before the safe left it `state=blown` with emerald items on the ground.

- **The building (`tools/gen_village.py` `bank`, template `village/<type>/bank`, 17 x 12 x 13 like the dealership, weight 4 in each house pool through `Village.BUILDINGS`).** A porch of four columns under a beam with the lit sign hung before it; a masonry shell with the village's own corner posts and roof (per-type stone, columns, beam and dark floor square in `BANK`); a hall (x 4..8) with a chequered floor, a runner, benches, two writing desks, plants and hanging lamps; the counter at x 9: six `teller_window` blocks under a brass grille, a lamp post at each end and a fence gate at z 6; the clerks' side (x 10..11) with ledger shelves; the strongroom wall at x 12 of polished deepslate with an iron door in an iron-block frame at z 6 and its stone button on the clerks' side at (11, 2, 7); the strongroom itself one block wide (x 13, z 4..8, three high) before a back wall of `deposit_boxes` with the safe at (14, 1, 6) facing west. The strongroom has two blocks of deepslate to either side and above it. `BankLayoutTest` checks, for all five types: one safe, a bank's own, locked, facing the hall; two clerks at the posts the game computes, behind a window, with room to stand; street door, gate, iron door and button where they belong; the hall, both posts and the strongroom reachable on foot from the street; the counter open only at the gate; the strongroom shut in but for its door.
- **Blocks and item (`crime/Bank`, models from `tools/looks_bank.py` / `tools/gen_bank.py`, step `bank` of `regen_all.py`; 256x256 sheets at eight pixels to the unit).** `bank_safe` (`crime/SafeBlock`: `facing`, `state` = locked / open / empty / blown, `bank`): green enamel with gilt lining and rivets, maker's plate, combination dial, three-spoked handle, hinges, feet; open, the door stands out square with its boltwork showing, baize-lined inside with two shelves, a tray of loose stones, stacks and three blocks of emerald; emptied; blown, sooted, the door thrown down in front and a shelf hanging (37 to 60 boxes). `teller_window` (walnut wainscot, marble top, brass posts, rails and seven rods, a hatch tray, a TELLER plate, a lamp, and on the clerk's side a ledger, inkwell and pen, stamp and bill spike; two blocks high, collision to 30/16). `deposit_boxes` (twelve numbered doors, each its own painted face and a brass pull). `bank_sign` (three blocks wide like the dealership's: BANK in gilt capitals on green enamel in a brass frame, three shaded lamps; light 10). `lockpick` (item, stack 16: a hook, a half-diamond, a rake and a tension wrench on a ring; three from two iron nuggets and a stick). All four blocks have items in the creative tab, loot tables that drop themselves, and are in the pickaxe (the counter: axe) tags. Names and tooltips in both languages.
- **The clerks (`Bank.keep`, `Bank.staff`).** Two nitwit villagers of the village's type, in the template with the Fabric attachment `golfgti:bank_staff` (1 or 2) written into their NBT under `fabric:attachments`. On `ENTITY_LOAD` such a villager is tracked (a weak map); every other tick it is kept at its post: the bank's safe is looked for within 12 blocks (once, again every 10 s while none is found) and the post is `Lockwork.post(slot)`: four blocks before the safe and two to one side, facing as the safe does. Away from it, the walk target is re-asserted and navigation restarted when idle; after 30 s without arriving the clerk is simply put there (the gate in the counter is a fence gate, which villagers do not open, so one who fled comes back this way). At it, the path is dropped and the body turned to the hall. A sleeping clerk is woken: the bank is staffed at night too. A clerk is left alone while panicking, held up, tied, coerced, in a scene, directed (`Direct.ordered`) or riding. The safe's random tick (`SafeBlock.randomTick`, only for `bank=true`) counts the clerks within 24 blocks and, one tick in six (some minutes), brings a new one for an empty post; this is also what staffs a bank should the template's attachments ever not load.
- **Picking (`crime/Lockwork`, pure, `LockworkTest`; `Bank.use`, `Bank.press`; `client/LockScreen`).** Using a locked safe with lock picks in either hand opens the lock screen (`OpenLockPayload`): six pins seen from the side. The lock has a binding order (a permutation from a random seed, kept for the player and that safe for five minutes of game time after the last use); pressing the pin that binds next sets it (`LockTryPayload` -> `Lockwork.press` -> `LockStatePayload`), any other drops them all and in 34 cases of 100 snaps a pick (never in creative). The sixth pin opens the safe (`state=open`). The server holds the lock and checks every press: the session and its safe, the safe still locked, lock picks in hand, within 6 blocks, three ticks since the last. At most fifteen wrong pins open any lock for one who remembers (tested).
- **Blowing (`SafeBlock.onExploded`, `Bank.blown`).** Blast resistance 6.5 (hardness 30): dynamite (power 3.6), TNT and usually a creeper beside the safe reach it. The block is never removed: a locked or open safe becomes `blown` and what the blast left, 60% (`Lockwork.SURVIVES`), is dropped in front of it. An emptied or blown safe is unchanged.
- **The loot.** Emeralds only: 40 to 72 from a safe opened (use the open safe: into the inventory, the rest dropped), 24 to 43 from one blown. The safe is then `empty`; a bank's own locks and fills again on a random tick, one in 50 (about three game days), and a blown one is mended one in 120 (about a week). A safe placed by a player is `empty`, `bank=false`, and never fills.
- **The alarm (`Bank.alarm`).** Raised when a villager (grown, awake, not tied, held up or coerced) within 14 blocks has the player in sight as the picks go in, at each pin, or as the safe is emptied; and by any blast that opens the safe, seen or not. The bell rings at the safe for 30 s; every villager within 24 blocks who is free to runs (`Trauma.frighten`); the golems within 80 blocks come for the player (`Dread.guards`); and the district's fear of the player rises by the new act `Fear.Act.ROBBERY` (weight 6). So the quiet ways are to hold the clerks up, tie them, lead them off or kill them first; a weapon only holds one at a time.
- **Not verified in game.** All of it: the building in a generated village (how often it gets a plot, how it sits on slopes, the porch against the street), the block models at the game's lighting, the two-high counter's collision and culling against its neighbours, the open safe's door reaching into the next block, the sign against the beam; how the clerks look while held (they may shuffle between assertions), their flight at the alarm, their return through the street door and the teleport after 30 s; dynamite and a creeper against the safe (TNT was tried on a server); lock picking end to end, which needs a client; the lock screen's layout at small GUI scales; the sounds (all vanilla: chain, tripwire click, iron trapdoor, item break, iron door, bell, anvil).
- **Rough edges and what is left out.** The clerks do no banking: there is nothing to deposit or withdraw, and they have no trades. They are ordinary villagers to every other system (they can be held up and robbed of their purse, courted, directed, tied), only walked back to their posts afterwards. The iron door is opened by its button, which anyone may press: it is a door, not a second lock. Nothing stops a player from mining the safe (hardness 30); it drops as an empty one. The alarm state and the picking sessions are in memory and reset on restart. A bank in a village generated before 1.79.0 does not appear. No manual page was added.
- **Fixed on the way.** The server log showed three recipes of 1.76.1 failing to load ("Invalid pattern: each row must be the same width"): clamps, collar and leash had rows of unequal length in `tools/gen_looks.py`. The short rows are padded with a space; the three could not be crafted before.

## 1.80.0: the bank's guards and the village constables

Two guards in every bank who keep players out of the strongroom, and two constables to a village who keep order. Both are `crime/LawmanEntity` (entity types `golfgti:bank_guard` and `golfgti:police_officer`, spawn eggs in the creative tab). `./gradlew build` (with `verifyResources` and the unit tests) and `tools/regen_all.py --check` pass. **Nothing was run on a client**; the behaviour was tried on a dedicated server against a stand-in player (see "What was run").

- **Heat (`crime/Law`, rules in `crime/Statute`, pure, `StatuteTest`).** Each player has a heat of 0 to 100 in the persistent attachment `golfgti:heat` (not copied on death: the dead have paid). Levels: 1 a suspect (1 to 19), 2 wanted (20 to 59), 3 dangerous (60 and over); each rise is told on the action bar. It rises by what the law *perceives*: a crime against the village (`Dread.witnessed` now also calls `Law.witnessed`: command 6, vandalism 8, display 12, beating 16, wounding 32, torture 40, robbery 45, kidnap 50, arson 60, killing 70) only if one of the law notices the player at that moment; and offences against the law itself: defiance of an order 22, the strongroom 30, a gun pointed at a lawman who does not give in 60, a shot fired within his hearing 15 (`ShotgunItem.fire` calls `Law.gunfire`; unseen and further off than 14 blocks it only brings them to look), striking one 45, shooting one 75, killing one 100. A bank's alarm (`Bank.alarm`) charges the robber 45 if the bank knows who it is, and otherwise sends the law within 48 blocks to the safe. While none of the law has had the player in sight for five seconds the heat falls: 2 a second for a suspect, 1 for one wanted, 1 every other second for one dangerous (a killer is looked for for over two minutes). This is apart from the district's fear (`Dread`): that is what the villagers think, this is who is after you.
- **What a lawman perceives (`Statute.perceives`, `LawmanEntity.notices`).** In sight and within 65 degrees of where his head is turned, to 22 blocks; or within 3.5 blocks whatever way he faces. Sneaking halves both, the dark (light under 6) takes a third off his sight. So he can be got behind, and a hall guard's round has gaps. One he is already after he sees all round, but still only in line of sight. Creative and spectator players are ignored altogether.
- **What he does (`Statute.force`).** By the player's heat, what they hold (`Law.arms`: the mod's guns, bows and crossbows are a gun; the mod's hand weapons, swords and tridents a blade; Molotov, dynamite and TNT an explosive) and, for a guard, the part of his bank they are in (`Statute.zone`, counted in steps from the safe: strongroom, staff side, hall): nothing; **watch** (a suspect: the head follows, a constable trails a few steps behind for 15 s); **order** (behind the counter, or a weapon in hand: in the hall for a guard, anywhere for a constable): palm out, a line of speech, and 6 s to comply (4 s under a gun, half that for one told within the last minute); complying is thanked, not complying is defiance; **baton** (wanted, or in the strongroom): he runs the player down (a little faster than a walk, slower than a sprint), winds up 7 ticks and strikes for 2.6 to 3.9, under what opens a wound, with its own damage type `golfgti:baton` that the difficulty does not scale, and never below three hearts; **firearm** (dangerous, or wanted with a gun or explosive out): he draws the revolver (it is in his hand as the real item), gives 0.8 to 1.7 s to drop it and then fires every 1.2 to 2 s: `Statute.hitChance` (78% less 3.2 a block, less at a runner, in the dark, when he is badly hurt; 12 to 80), a hit lands on head, torso, arm or leg (8/58/17/17) for 7 times the zone's weight through `BodyArmor.stop`, so the plate carrier and helmet of 1.78.0 count. Shots are lethal.
- **The strongroom (`LawmanEntity.confront`, `round`, `tendDoor`, `unbar`).** The first guard stands beside the iron door, now on one side and now on the other; the second walks four places in the hall (`Statute.round`). Any guard near shuts the strongroom door within a second of finding it open with nobody inside. A player behind the counter is ordered out; the guard goes to stand square before the door and shoves back whoever comes within reach of it (0.9 of knockback toward the hall, every 0.8 s); still there when the order runs out, they are wanted. In the strongroom they are wanted at once: the guards open the door and come in after them.
- **Giving up and arrest (`LawmanEntity.follow`, `Law.arrest`).** Sneaking with empty hands within 10 blocks stops the blows and the shooting; held for 1.5 s with the lawman within 4 blocks it is an arrest, as is being beaten down to three hearts, or using (right-clicking) a lawman while wanted and empty-handed. The fine is 3 emeralds plus two fifths of the heat (11 at the least for one wanted, 43 at most), taken from the inventory; what cannot be paid leaves a little heat (never enough to be hunted). One arrested in a bank's back rooms is put out into the hall. Everyone after them stands down.
- **Losing them (`follow`, `search`).** Out of his perception for 2.5 s, he goes to where he last saw them and looks about, trying a little further on, for 20 s; then says so and goes back to his round. A guard does not follow more than 28 blocks from his post: that is the constables' work.
- **Hands up (`Statute.yields`, `LawmanEntity.handsUp`).** A gun pointed at a lawman who has not drawn, within 9 blocks and in sight: if another of the law is by who can see the player, or his own gun is out, he draws (and that is 60 heat). Otherwise he gives in if his courage (0 to 99 from his id, always the same) is under 70 for a guard or 35 for a constable: hands up, rooted, a line. He stays so while covered. Uncovered, his nerve comes back in 3.5 s (a little over a second if the gun is put away or the player goes off): then the radio, the bank's alarm if he is its guard, 60 heat, and he comes after them. Struck or shot with his hands up he does not put them up again. So one guard can be held at gunpoint, not two at once, and not while picking a lock.
- **The constables (`Law.muster`, `LawmanEntity.beat`, `vermin`).** Every 15 s, a village (a bell within 64 blocks of a player) with fewer than two gets one, on the ground about the bell, by day and by night. His beat: to one of the villagers or somewhere about, a pause of 4 to 14 s to look round, and on, never more than 40 blocks from the bell. He wishes a player a good day (once in five minutes), orders weapons put away, trails suspects, comes to shots, alarms and calls within 48 blocks, and shoots monsters he can see within 14 blocks, backing off from one that gets close. Used (right-clicked), he says how things stand.
- **Guards replaced (`Law.staffBank`).** From the safe's random tick, as the clerks are: a post with no guard within 32 blocks gets a new one, one tick in ten.
- **Model, skins, speech (`client/render/LawmanModel`, `LawmanRenderer`, `tools/gen_law.py`, step `law`).** A biped with a peaked cap, duty belt, holster, shoulder radio, a baton (hung at the hip or in the hand) and, for the guard, a stab vest reading BANK. Seven stances, synced as one tracked integer and blended over about six ticks on the client: at ease (thumbs in the belt, weight shifting, a look along the street now and then), a hand on the holster, palm out, baton up (the blow follows the hand swing), the sidearm in both hands along his line of sight, hands above his head (not steady), a hand to the radio. Two faces of each kind by id, as 128 x 128 sheets (the 64-unit layout at two pixels to the unit): badge, name plate, collar pins, pockets, tie, shoulder patches, trouser stripe, laced boots. 15 kinds of line with three variants each in both languages, said in chat as `<Bank Guard> ...`. They cry out when hurt (`Voice.speaks`).
- **Changed on the way.** The counter's gate is now a door of the village's wood (clerks and guards open it; the grille continues over it) and the strongroom has a button inside as well, so that nobody is shut in. `VillageDecorBlock.canPathfindThrough` is false: the game took every piece of the mod's furniture that is not a full cube for open ground and walked people into it (seen: a guard pressed against the teller's counter). `Bank.noticed` counts the law's eyes as well as the villagers'. `Melee.Zone.harm` is public.
- **What was run.** A dedicated server on a flat world, with `place template golfgti:village/plains/bank`. Without a player: both guards at their posts with their slots; after 22 s each at the next place of his round; the strongroom door, set open by command, shut again within 3 s; a summoned constable walked his beat and a summoned zombie 7 blocks from him was dead within 30 s; TNT at the safe brought the hall guard toward it. With a stand-in player (a local test harness on Fabric's `FakePlayer`, not in the repository): standing in the hall brought a greeting and nothing else; behind the counter, the order, three shoves that threw them back through the counter's door, and no heat; held behind the counter, "You are wanted" after 6 s, both guards on them, an arrest, 11 emeralds taken, the player put in the hall and both guards back on their rounds; in the strongroom, wanted at once, the iron door opened, both guards in, an arrest within 5 s, 15 emeralds, the door shut again afterwards; a revolver held in the hall: the order, then wanted, "Drop the weapon!", the guard's revolver in his hand and the stand-in shot dead within 10 s.
- **Not verified.** Everything on screen: the model's additions against the body, the stances and their blends, the revolver in the hand, the skins in the game's light. Against a real player: the shove and the blows as felt (knockback on a real client), hands up and its nerve, losing them and the search, giving up by sneaking, the constables' muster about a real bell and their beat among houses, trailing, the order to put a weapon away in the street, gunfire heard. How `Trauma`'s pain (kneeling, fleeing when badly hurt) sits with his own behaviour was not looked at: a badly hurt lawman may run. What a dead one leaves (the mod's corpses are for villagers) was not looked at.
- **Rough edges and what is left out.** No jail: an arrest is a fine. Nothing is confiscated, the bank's emeralds included. The law does not know a player again by face once the heat is gone. Lawmen do not drive the police car, take cover, or carry lights at night. They do not arrest villagers or step into `FightBack` brawls. A lawman cannot be tied, held up through the villagers' menu, directed or courted: he is not a villager. The heat is not shown on the HUD (only the action-bar lines). His state (whom he is after, orders given) is in memory and a restart puts him back on his round; the heat itself is saved. Constables are only mustered near a village bell, so a bank placed by command has none.

## 1.80.1: villagers get through the doors again

- **What was wrong.** No villager could go in or out of the dealership, the bank or the Vanilla Unicorn (nor through the bank's counter door or several doors of the club's cellar). A villager stands 1.95 high. Every one of those doors had a carpet laid up to it, a carpet lifts whoever is on it by a sixteenth, and 2.0125 does not go under a lintel two blocks above the floor: the villager stopped against the block over the door. Taking up the carpet or breaking that block let them through, which is how it was found. A player (1.8) and the mod's own people (1.9) never noticed.
- **Reproduced** on a dedicated server: two corridors with a lintel two blocks up, a villager pushed along each. From a carpet it stopped with its front at the lintel (x 5.70); from bare floor it went through (x 8.86).
- **Fixed twice over.** `tools/gen_village.py` `Plan.thresholds`, run for every template as it is written, takes up any carpet beside a door (the eight cells round it) and any under a ceiling two blocks up; a carpet on a post, a table top, stays. That took fourteen carpets out of the bank, the dealership and the club and its cellar in each kind of village; `VillageDoorsTest` holds every template to it. And for buildings already standing in a world, and carpets players lay themselves, `mixin/VillagerEntityMixin` makes a villager 1.9 high (the bed pose is untouched), which goes under the lintel from a carpet. After it the same villager on the same carpet went through (x 9.45), and a placed dealership had no carpet in the cell inside its door and its carpet from the next one on.
- **Not looked at.** The 0.05 less of a villager against the scene fits and the hold-up's aim (both work in a villager's own measures, not its box). Zombie villagers and wandering traders are as the game has them.

## 1.81.0: a club with people in it, faces that move, more sound

- **Patrons (`village/PatronEntity`, `client/render/PatronModel`, `PatronRenderer`).** Six looks (four men, two women; `tools/skin_chars.py` `PATRONS`). The barman keeps three in the house by day and five by night (`PatronEntity.keep`, called from `BartenderEntity`), bringing each in near a dancer on the pole, never within five blocks of a player, and sending the surplus away only when no player is within sixteen. A patron takes a place three to five blocks from the dancer he watches and from time to time cheers, claps, walks up and tips her (she thanks him) or goes to the bar for a drink. A player's tip rouses the room (`PatronEntity.rouse`). They cannot be hurt, as the shopkeepers cannot, and have a spawn egg.
- **Faces (`client/render/FaceLayer`, `tools/gen_faces.py`).** A layer over the head for citizens, lawmen, shopkeepers, dancers and patrons, from sheets at `textures/face/` beside each skin (`_lids`, `_smile`, `_open`): blinking, eyes shut asleep, dead or hurt, a smile or an open mouth for dancers and patrons as they react. A skin without sheets is drawn as before.
- **Dance.** The eight pole routines come in a different order for each dancer and each round (`DancerModel.routineAt`); a round is as long as it was and turns as far.
- **Sound (`tools/gen_sounds.py`).** The club's music is a longer loop of four sets, with its muffled twin; cheers, whistles and applause for the crowd; more breaths and voices for the scenes.
- **What was run.** `./gradlew build` with its tests; every sound in `sounds.json` has its file, both languages have the same keys.
- **Not verified.** Everything on a client: the face sheets against each head, the patrons' model and their gestures, the timing of cheers with the music, how the new loop sounds in the room. On a server: patrons finding their places in the built club, and their number over a long night.

## 1.82.0: foreplay, toys, who leads, talk, and a woman alone at home

- **Foreplay (`village/Foreplay`, `Intimacy.extra`, `Intimacy.warmEnough`).** Three more positions at the menu (`Foreplay.KISS`, `CARESS`, `MASSAGE`, 30 to 32): a kiss, undressing each other (the kiss, both bare), a massage (he kneels by them as they lie). A scene counts the ticks of it (`Scene.warmth`; a kiss or hands held in any scene count too). Each villager is eager, warm or slow by its own bits and wants 0, 200 or 400 ticks before an act of mouth or body (positions 0 to 5): asked sooner it says so once and the act is not begun; asked again it is, and the villager likes the player less. One who has had enough is pleased. Dancers want none.
- **Toys (`village/Toys`, `Toybox`, `tools/looks_toys.py`).** Four items with models and recipes: vibrator, wand, plug, strap-on. At the menu: a toy on them as an act of its own (the hand act, with the toy), a toy beside whatever act is on, a plug in or out. A villager takes each by its own taste (`Toybox.taste`) and may refuse; a dancer takes what is brought. Used from the hand outside a scene, a toy is a while alone where the player stands. A toy in use hums (`toy_buzz`) and warms the player a little faster.
- **Who leads (`Toybox.REVERSE`, `Scene.reverse`, `Scene.swapped`).** With a villager, the player may ask them to lead: the next act of mouth, from behind, astride or lying under has the two in each other's places (`Intimacy.first`, `second`: the bodies change, the stage does not). A woman needs a strap-on from the player's inventory and wears it (`Toys.WORN`, drawn by `CitizenRenderer.StrapLayer` as the item at her hips); a man needs none. One in three or so would rather not. Not with dancers.
- **Talk (`village/Talk`, `Intimacy.talk`).** Every nine seconds of a scene with a player the other says a line in chat, by the moment: foreplay, an act they like or do not mind, a toy, leading, rushed, close to the end, and once as they lie together after. Three lines to a mood, in both languages. Nothing through a gag.
- **Alone at home (`village/Solitude`, `Peeking`, `Intimacy.beginAlone`).** A grown woman of the village within five blocks of her home, under a roof, awake, with no villager or player within six blocks, may (one near a player at a time, each about once a day) lie on her bed with a toy for half a minute. A player within fourteen blocks who looks at her through glass or an open door is warmed by it and told to stay low; each second she may notice (2 in 100 crouched and far, 35 upright and near). A lover or partner she lets go on; anyone else ends it, costs liking and trust, and she does not do it again for three days. Another villager coming in ends it too.
- **What was run.** `./gradlew build` with `ForeplayTest` (natures, answers, tastes, the positions not overlapping, the odds of being noticed, the moods, every line in both languages); a dedicated server started with the mod and loaded its recipes.
- **Not verified.** Everything on a client: the three rows added to the menu, the massage and the alone poses on a bed, bodies in each other's places and how well the fits made for the usual places hold, the strap-on at the hips, the toy in a villager's hand, the hum. On a server with a player: a woman beginning at home, being watched, being caught.
- **Left out.** The strap-on and the plug are not drawn on dancers or players; a plug is not drawn at all. Players are still always the man. A player alone with a toy is not taken for indecency by onlookers.

## 1.83.0: six more guns, and a gun shop

- **The guns (`combat/Firearm`, `FirearmItem`, `tools/gen_guns.py`).** A 9 mm pistol (15 rounds, one a pull), a 9 mm submachine gun (30, automatic, ten a second), a 5.56 carbine (30, automatic), a 7.62 assault rifle (30, automatic), a .308 bolt-action sniper rifle (5, loaded singly, a telescope) and a sawn-off double 12-bore (2 shells, loaded singly). `FirearmItem` extends `ShotgunItem`, so everything that asks whether a gun is in the hand (the law, hold-ups, hostages, courtship) takes them for one, and their bullets fly, drop, wound and are stopped by armour through the same `ShotgunItem.fire`. Five cartridges are added to `Shotgun.Shell` (`NINE`, `FIVE_FIVE_SIX`, `SEVEN_SIX_TWO`, `THREE_OH_EIGHT`, `SAWN`) with their own speed, carry, harm and spread, and `Ballistic.through` says what a plate and a helmet do to each. Rounds left are kept on the stack (`GunRounds`); the load key changes the magazine from what is carried, or thumbs one round into the rifle and the sawn-off (which takes the 12-bore buckshot shell).
- **Automatic fire and bursts.** The client goes on sending the trigger while it is held and the gun is an automatic with rounds in it (`Gunplay.tick`); the server keeps the interval. Each shot of a burst wanders more than the last, up to five (`Firearm.burst`, `bloom`; passed to `fire` as `loose`), and the view is thrown up by each kind's own `rise`.
- **The telescope (`Gunplay.scoped`, `zoom`, `scope`, `mixin/ScopeFovMixin`).** In first person with the rifle at the eye the field of view narrows to 0.16, the game's spyglass ring is drawn with cross-hairs over it, and the gun is dropped out of sight. The bolt is heard six ticks after a shot (`FirearmItem.inventoryTick`).
- **Models.** Each gun is built of boxes on the pump gun's lines (bore, sights and grip where its are, so it sits in the same hands) with a 256 sheet of its own: slide serrations, rail, checkered grips, vented handguard, stamped receiver with its rib and rivets, wooden furniture, a coated lens. Each has a model with the action back and the flash (`golfgti:flash`); the pistol one with the slide held open on an empty magazine (`golfgti:empty`); the rifle one with the bolt drawn, the sawn-off one broken open on its hinge with the brass showing (`golfgti:open`). Four round icons. Seven sounds from `tools/gen_sounds.py` (`gun_report` for the five reports, `gun_mag`, `rifle_bolt`). Recipes for all.
- **The gun shop (`village/GunShop`, `GunsmithEntity`, `tools/gen_village.py` `gun_shop`).** A fifth building in every kind of village (`Village.BUILDINGS`): a barred front under a lit sign, a sales room with glass cases of pistols along the counter and racks of long guns over shelves of ammunition, the gunsmith behind the counter, and through a door a three-lane range with paper targets before a stone backstop. Five new blocks, each a model of its own (`gun_shop_sign`, `gun_rack`, `gun_display_case`, `ammo_shelf`, `range_target`). The gunsmith is a shopkeeper like the mechanic (same model, his own skin) and sells for emeralds, without running out: all eight guns from 16 to 64, every kind of ammunition, the plate carrier and helmet, the machete and the knuckles (`GunShop.stock`).
- **What was run.** `./gradlew build` with `FirearmTest` (the cartridges' letters and order, bursts, magazines, the bolt, every gun's models, sheet, recipe and name, every village's gun shop with its fittings, door and one gunsmith). On a dedicated server: the five house pools took the gun shop; `place template golfgti:village/plains/gun_shop` put the building up with its sign and racks and a gunsmith at the counter, whose list had the sniper rifle and thirty 9 mm rounds for three emeralds. Every model and fitting looked at in the previewer of `looks_core`.
- **Not verified.** Everything on a client: the guns in the first-person hand and against the sights, the hands on them (the long guns take the pump gun's two holds, the pistol and the sawn-off the revolver's), automatic fire as felt, the kick, the telescope and its ring, the open and empty models changing, the sounds; the shop as walked through, the glass of the cases, the gunsmith's skin. Firing at anything.
- **Left out.** Lawmen and guards still carry the revolver. No shell is thrown out by the new guns, no suppressor, no attachments, no licence or refusal by the gunsmith to a wanted player, and nobody minds shooting on the range more than anywhere else: gunfire there is gunfire to the law. The sawn-off has no slug.
