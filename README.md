# Northern Biomes

A Forge 1.20.1 expansion of the northern wilderness by AggelosDaldon.

## Features — 0.7.1
- **Nordic Taiga**: open inland conifer forests, tall smaller spruce trees, darker Nordic Grass, native vegetables, loam and needle-soil clearings.
- **Grand Nordic Taiga**: the same woodland atmosphere with original 38–52-block giant Nordic spruce trees.
- **Frosted Nordic Taiga** and **Grand Frosted Nordic Taiga**: permanent snowy climates, snow-block forest floors, periodic natural snow drifts, frozen ponds, polar bears and snow foxes; matching smaller and giant spruce silhouettes.
- A complete weathered-brown Nordic spruce wood family, with matching boats and signs. Single saplings grow smaller trees; four saplings in a square grow a giant.
- Vanilla wildlife only; the custom reindeer and sled systems have been removed.
- Changes only standard biome climate placement through TerraBlender, not terrain noise. Existing chunks are not regenerated.

## Install
Install Forge for Minecraft 1.20.1, TerraBlender Forge 1.20.1 (3.0.1.10 or later compatible version), and this mod on both the client and the dedicated server. Java 17 is recommended.

Create a new world, or explore newly generated chunks in an existing world. Use `/locate biome northern_biomes:nordic_taiga` to find it, or use the IDs `grand_nordic_taiga`, `frosted_nordic_taiga` and `grand_frosted_nordic_taiga`. For a tree test, use `/place feature northern_biomes:nordic_spruce_tree` on a clear dirt/grass area.

The two ordinary Nordic Taigas are cold but not permanently frozen (temperature 0.23); the Frosted biomes snow naturally in vanilla weather (temperatures -0.35 and -0.55). Terrain uses vanilla or the installed terrain generator, not forced flattening.

## Build
`./gradlew build` (Java 17). Output: `build/libs/northern_biomes-0.7.1.jar`.

## v0.2.0 — Living Nordic Taiga
- Redesigned original conifer generation: tall irregular mature trees with drooping, branched foliage and mixed silhouettes; one sapling grows a compact spruce; four saplings grow a giant.
- Deep brown Nordic Spruce timber, three subtle needle shades, new forest grass and low evergreen shrubs.
- Reindeer: scattered natural herds of 3–6 on the Nordic Taiga floor, brown and gray winter coats, articulated legs and branching antlers, grazing, breeding with sweet berries or wheat, and a spawn egg.
- Existing block and biome registry names are preserved. The new natural generation applies to newly generated chunks; existing trees retain their block layouts, but the updated textures apply to all existing Nordic Spruce blocks.

## v0.3.0 — Tall Nordic Spruce & tameable reindeer
- Taller, slimmer spruce silhouettes, separated branch whorls and less dense foliage; one sapling grows a tall compact tree.
- Original vanilla-inspired bark, growth rings, stripped wood, needle textures, and darker forest grass. Natural shrubs are now made of real persistent Nordic spruce leaves. The old shrub registry ID remains for compatibility.
- Reindeer now use a simplified articulated model, five coat colours and three antler shapes. Collect Nordic Grass with shears, offer it to a wild reindeer to tame it. Tamed reindeer follow the owner; empty-hand right-click toggles sitting. Nordic Grass heals an injured pet. Existing reindeer remain wild until tamed.
- Existing trees and shrubs keep their placed blocks; new structures generate only in newly generated chunks.

## v0.4.0 — Two Nordic forests
- Nordic Taiga now generates only the compact, single-trunk Nordic spruce (roughly 14–20 blocks total height). Grand Nordic Taiga generates only the giant spruce (roughly 40–54 blocks total height). Both use the same wood, undergrowth and reindeer populations; locate with /locate biome northern_biomes:grand_nordic_taiga.
- Planks, stripped timber and spruce leaves now reference the game's installed spruce textures, tinted with the mod's own palette; the original Nordic log bark and cut end are unchanged. No vanilla texture copies are included.
- Reindeer: upright neck, pale throat, dark muzzle, wide stepped antlers, five coats, spotted fawns, antlerless doe visual variants and red collars when tamed. Ownership, breeding, grazing and commands are unchanged.
- Both biomes are included in forest, taiga, cold and coniferous biome tags. Existing chunks and trees are not replaced.

### 0.5.0 — Cooler Nordic forest floor and optional Alpine Whispers integration

- Nordic Loam and Needle-covered Soil replace vanilla podzol/coarse dirt patches in newly generated Nordic and Grand Nordic Taigas. Both have original 16×16 textures, dirt tags, shovel mining and loot.
- Both biomes use cooler, muted blue-green grass color overrides.
- With the separately installed compatible Alpine Whispers Forge port, its original reindeer spawns in our biomes instead of our standalone reindeer. Its own model, sound, riding, attack and animation code remains in the external mod. A client-only optional hook generates five different coat palettes from the installed texture, assigned deterministically by UUID. Without Alpine Whispers, Northern Biomes continues to use its original reindeer.
- Alpine Whispers reindeer model, original artwork, animation, audio and behavior: satisfy / Alpine Whispers. Authorized integration; no Alpine Whispers files are distributed in Northern Biomes.
- For Alpine deer, Nordic Grass also tames and heals. Owner shift-right-click with an empty hand toggles follow/stay (standing, retaining Alpine Whispers' original animations); ordinary interactions preserve the upstream mounting and riding behavior. The original Northern Biomes deer continues to sit as before.

### 0.6.0 — Northern travel & harvest

- Nordic Taiga and Grand Nordic Taiga now substitute vanilla taiga climate slots through TerraBlender, without replacing terrain noise settings (designed to coexist with Tectonic). Reduced floor patches and muted grass colors.
- Original Nordic spruce weathered-brown plank, stripped wood, door and trapdoor textures are real texture resources, not just client-side tints. Vanilla-style registry names and standard log/planks/wood tags support Moonlight/Every Compat discovery. See https://github.com/misode/mcmeta for version-specific vanilla model metadata; no vanilla textures copied into this mod.
- With a compatible Alpine Whispers port installed, the reindeer egg selects its entity. Existing standalone deer are converted on their server tick unless ridden or hitched; name, age, owner, taming, health ratio, effects, tags and leash transfer. Entity UUID and original antler/coat index change; back up worlds before updating. Without Alpine Whispers, the standalone deer remains available. Original Alpine model/animation/sounds remain in the separately installed upstream mod; credits to satisfy.
- Craft two sled models. Lead an adult reindeer, right-click the sled (lead or empty hand) to hitch; empty hand to ride; W/S moves, A/D turns; snow runners are faster on snow/ice and wheels faster on dry ground. Sneak-right-click with a lead to detach. Attach a carpet (blanket), dye it, add a chest and shift-right-click empty hand for the 27-slot inventory. Sneak-use shears removes blanket; sneak-use axe removes an empty chest. Attach a lantern, then click the lantern itself to turn its light on/off; sneak-click lantern to remove. Light blocks are short-lived and only placed in empty space. 
- Wild Nordic potato, carrot and onion crops, plantable seeds, improved food stats, smelting/smoking/campfire recipes. Craft a raw crop into two seeds; mature harvest also yields seeds.

### 0.6.1 — Standalone Nordic reindeer
- New original Nordic caribou model, fur atlas, quieter coat variations and separately articulated head, ears, neck, hocks and swept antlers. Existing Northern Biomes deer retain their registry ID, UUID, coat index, age and ownership.
- Removed all external reindeer integration, mixins, optional dependencies and biome substitution. Both biomes, their initial herds, and the creative egg always use Northern Biomes' own reindeer. The original Northern Biomes audio remains bundled; no third-party model, texture or sound files are included.
- Nordic Grass taming/healing, sitting, following, grazing, breeding and both sleds remain supported. Deer grazing and herd movement stop while leashed.
- If a previous world contains animals from a different installed mod, they remain that mod's entities. Back up the world before uninstalling any mod.
- Requires Forge 1.20.1 and TerraBlender, not Alpine Whispers or Architectury.

### 0.7.0 — Frosted forests
- Northern Biomes is again a biome-focused mod. Removed the custom reindeer, spawn eggs, animal sounds, sleds, sled items, temporary lantern-light block and related recipes. The Nordic spruce wood family, boats and vegetables remain.
- The four Nordic forests have vanilla wildlife only: cows, pigs, sheep, chickens, foxes, wolves and rabbits, alongside the usual hostile and ambient mobs.
- **Frosted Nordic Taiga** and **Grand Frosted Nordic Taiga** use the same smaller or giant Nordic Spruce trees respectively, snow-block ground over the existing subsoil, occasional low snow drifts and irregular little frozen ponds. The biomes are cold enough for snow precipitation, with polar bears and snow foxes. Frosted ground animal spawn predicates are extended only inside these two biomes.
- The new biomes substitute cold climate slots through TerraBlender, not terrain noise; the small ponds and snow floor are decoration features. Wild vegetables remain in the two temperate Nordic forests. Nordic Grass sprites are darker.
- Important: back up existing worlds first. Old custom animals, sleds and their items/inventories are removed, not migrated. Existing generated chunks keep their terrain; explore new chunks for new biomes. Nordic spruce IDs and the existing Nordic biome IDs are unchanged.

### 0.7.1 — Frosted generation tuning
- Smaller frozen ponds can generate on gentle one- or two-block undulations, and polar bears have a slightly larger spawn weight.

## 0.8.0 — Beyond the Taiga

Five original northern landscapes join the four existing forests:
- **Nordic Meadow**: grass and wildflower clearings, native wild crops, very occasional Nordic Spruce, and vanilla grazing animals.
- **Nordic Tundra**: open pale-green ground, sparse scrub, scattered stones, foxes and rabbits.
- **Frozen Nordic Tundra**: snowy open tundra, scattered drifts and ponds, sparse hardy vegetation, polar bears and snow foxes.
- **Glacial Lakes**: existing cold waterways with ice/packed ice/blue ice surfaces, plus shallow 15–25 block solid-frozen basins where terrain is suitable. Lake basins are terrain-dependent.
- **Deep Frozen Taiga**: leafless 12–18 block Nordic Spruce trunks with irregular branches, snow and ice crust, ice-blue fog/sky, ambient snowflake particles even in clear weather, sparse arctic wildlife and strays.

Two TerraBlender climate palettes preserve the original forest types while allowing the new landscapes to occur naturally. No replacement of world noise settings or custom entity dependencies. These changes apply to newly generated chunks; changing the biome palette can change transitions at existing chunk boundaries.

## 0.9.0 — Wider northern landscapes

Broad temperature/humidity bands and greater northern region weighting group the nine biomes into larger neighboring landscapes; the underlying terrain generator, oceans, caves and major river climate slots remain unchanged. Deep Frozen Taiga favors low-relief high-erosion climate points, smooths small bumps on natural ground, and has roughly one bare-tree attempt per four chunks (previously three per chunk). The meadow occupies wider climate bands. Tundra variants have low persistent Nordic Spruce leaf bushes. Mossy boulder placement attempts reduced by 90%.

Circular lakes with real water and a gently blended shore generate in mild and frosted Nordic land biomes (except Deep Frozen Taiga), more often in Glacial Lakes. Frozen lakes have an ice lid; unfrozen lakes have open water. Nordic Spruce trees grow around their perimeter. Lakes seek suitable ground and avoid structures, steep terrain, and existing water bodies.

Optional larger TerraBlender regions: set `overworld_region_size = 5` (range 2–6) in `config/terrablender.toml` before creating a world. This is a global TerraBlender setting and the mod deliberately does not overwrite it. Biome size, adjacency and terrain slopes remain seed/generator dependent; back up existing worlds before updating.

## 0.10.0 — Glacier Lake & Nordic Mountains

- Glacier Lake retains its original registry ID for save compatibility. It no longer receives the small pond feature. A shared, seed-aligned terrain plan carves one broad circular lake (77 blocks in diameter, up to 8 blocks deep, actual water under ice) per suitable 224×224 area, rather than many ponds. The shore blends into the surrounding landscape and supports Nordic Spruce. Unfrozen and smaller frosted ponds elsewhere remain.
- Snowy Plains is now explicitly preserved as a broad connector in cold dry/high-erosion climate slots. This encourages cold biomes to border Snowy Plains while retaining rivers, oceans, and the active generator. Exact adjacency is not guaranteed by climate placement.
- Nordic Mountains uses cold highland climate slots and generates rounded snow-capped landforms with a gradual stepped interior grade (28–38 blocks of rise over 45 horizontal blocks, blended into existing terrain at the margins). Goats, wolves, rabbits and sheep inhabit the slopes.
- Large landforms are deterministic across chunks; the base terrain generator remains in control outside selected landform footprints. Natural steep terrain or interrupted terrain/structure boundaries can still affect entrances. Generation is seed dependent and requires suitable climate and terrain. Existing generated chunks are not reshaped.

## 0.11.0 — Alpine terraces & Chestnut

- Deep Frozen Taiga has much rarer, smaller surface ice patches. Frozen Nordic Tundra uses widely spaced, terrain-recessed ponds instead of raised circular banks.
- Glacier Lake now has a roughly 131-block diameter, deeper water, mixed sediment and submerged seagrass; salmon populate and naturally spawn in the glacier biome.
- Nordic Mountains features asymmetric foothills, 217-block nominal mountain footprints, substantial elevation gain, two broad forest terraces, snow and rocky/icy higher slopes. Existing surrounding terrain is retained and blended.
- Nordic Grass gains a frosted appearance on snow blocks. Chestnut has its own deciduous silhouette, saplings, logs, foliage, full building wood family, signs, boats and recipes. Natural Nordic tree placements occasionally select chestnut (~1 in 11 attempts); the Deep Frozen Taiga remains bare.
- Worldgen changes affect new chunks only; terrain depends on the active generator and seed.

## 0.12.0 — Alpine ranges

- Nordic Mountains now uses much larger (~421-block nominal footprint), asymmetric warped terrain with three broad terraces, rocky shoulders, varied snow/ice/stone, and dense but patchy spruce stands. Wolves spawn in packs on suitable shelves and appear more frequently in the natural spawn table.
- Frozen Nordic Tundra no longer generates the mod's small ringed ponds, including placements originating just outside the biome. Small frozen ponds elsewhere no longer receive planted tree rings; the large Glacier Lake keeps its forested shores.
- Grand forests occasionally replace a giant spruce with an intermediate 25–32-block conifer; normal taigas have shorter, rarer chestnuts. Chestnut logs/leaves use recolored built-in textures at runtime, preserving the vanilla pixel-art style.
- All existing registry IDs remain intact. Terrain changes require new chunks and depend on the world generator.

## 0.13.0 — Nordic alpine massifs

- Much wider (~701-block nominal diameter) asymmetric alpine massifs with multiple elongated ridgelines, a broad, progressively ascending spiral terrace, dense spruce groves and open clearings. Natural-looking snow blocks and layers sit over a dirt horizon, with occasional mixed-stone outcrops. Suitable lower slopes can contain a small submerged alpine lake integrated into the shelf. Terrain remains seed-dependent, including the final size, lake suitability and uninterrupted walking routes.
- Retired the old small circular pond generator across every biome (its registry ID remains for compatibility). Glacier Lake retains its larger dedicated basin. Existing terrain does not change.
- Increased cold region weighting, mapped cold shores and oceans to snowy/frozen counterparts, and widened temperate Nordic transition bands to help northern landscapes cluster together. TerraBlender, other mods and the seed still control the final adjacency.
- All ten Nordic biomes support ordinary land wildlife including cows, pigs, chickens, sheep, rabbits, foxes, wolves, horses, donkeys, llamas and goats; polar bears are included in snowy Nordic biomes. Vanilla spawn caps and normal spawning checks remain in effect.

## 0.14.0 — Alpine waters (experimental)

- Wider asymmetric mountains (841-block nominal diameter) with broader climbing benches, a continuous underground stone core tied into natural terrain, and explicit post-shaping heightmap refresh.
- Glacier Lakes have warped irregular shores, are cut down into dry terrain and reject existing river/ocean overlap; the mountain tarn also has an irregular shore. Shore trees are planted after terrain, in scattered groups. Unsupported surface vegetation is cleaned after decoration.
- Experimental alpine meltwater channels run downhill from a higher shelf into suitable mountain tarns, with contained rock banks and natural water sources and drops. Their appearance depends on the seed and freezing conditions.
- New chunks only. Back up existing worlds; this terrain revision changes lake and mountain footprints.

## 0.15.0 — summit and watershed
- Wider mountain footprints (941 blocks nominal), broader ascending shelves and a spacious, gently rolling alpine tarn bench with forest glades.
- Frozen Nordic Spruce: dense original snow-white needle textures, collectible leaves and growable saplings with shared Nordic Spruce timber. Naturally planted on the upper parts of custom massifs only.
- Upper exposed faces feature ice, packed ice and occasional blue ice instead of mixed granite/diorite rock.
- Experimental continuous alpine channel: wider frozen watercourse, liquid cascades, originating near the summit, passing the tarn, and ending at a nearby suitable native river if found or a lower meltwater pool otherwise.
- Six grass silhouettes with white frost textures, and an inland climate band to reduce Nordic forest/coastal adjacency (TerraBlender region boundaries and third-party generators can still differ).
- Changes appear in newly generated chunks; test with a new world and back up existing saves.

## 0.16.0 — northern lowlands (source changes; pending build and playtest)
- Natural llama spawning is excluded from all Northern Biomes, and horses are exclusive to the original Nordic Meadow among the mod's biomes. Existing animals, player-created animals and vanilla biome spawn tables are untouched.
- The ordinary Nordic Taiga has a broader humidity band, with the wettest band retained for Grand forests. Exact region size and placement are seed- and TerraBlender-dependent.
- Glacier Lake and the new **Nordic Lake** share an inland terrain planner that searches a whole planning cell, including climate patches near its edges, with fallback basin sizes and improved compatibility with existing inland waterways. Nordic Lake has open water, sediment, submerged seagrass, salmon and scattered shore trees; Glacier Lake retains its ice surface. One planned lake of each type per eligible cell, with overlapping plans suppressed. Individual biome patches may still be too narrow, steep, or obstructed to contain a basin.
- The new **Frosted Nordic Meadow** is a snowy open meadow with sparse trees and frost-covered Nordic Grass.
- Deep Frozen Taiga uses regional, smoothly blended lowland heights, fewer icy patches and no generated snow drifts. Natural rivers and deep water remain.
- Terrain and placement changes affect newly generated chunks. Back up existing worlds and test the new generation before release.

### Additional mountain corrections (0.16.0, pending build)
- Write the actual generated alpine surface biome into each new chunk's biome palette while keeping the noise source and underground palette below the corrected layer. This prevents phantom vanilla surface biomes and Deep Frozen Taiga on the custom massif. Actual lake basins get the appropriate lake biome; dry lake climate cells become their corresponding forest on the generated surface. The vanilla locate command still searches the underlying noise biome source, so its result is not necessarily a generated basin center.
- Scan physical section contents before shaping rather than depending on potentially stale heightmaps. Buried modded geology no longer vetoes full-column shaping; protect block entities and unbreakable blocks, plus a conservative final isolated-column repair.
- Retire the separate Frozen Nordic Spruce species. Legacy IDs remain hidden as ordinary-looking compatibility blocks with ordinary drops and sapling growth, preventing missing block IDs in existing saves. All new alpine groves use the little Nordic Spruce and intermediate Grand spruce with a world-aligned 10-block spacing grid, a canopy overlap check, and lighter summit forests. Snow caps are applied to exposed alpine needles.
- No build or runtime test has been performed yet; verify on newly generated chunks, especially with Tectonic installed.

## 0.17.0 — Alpine trails and glacial caves
- Retain the 941-block nominal mountain diameter. Widen the existing spiral shelves and plan up to seven branching, gently graded natural trails to irregular 28–42-block-wide building clearings; select only suitable locations and blend the edges into the mountain.
- More intermediate Nordic spruce on lower and middle shelves, while keeping canopy spacing and clear trail/clearing interiors. Rare snow-covered fallen spruce logs.
- Protect existing surface structure footprints and nearby terrain from landform reshaping, with a blended buffer to reduce floating vanilla villages and other structures.
- Plan one or two small, horizontal glacial caves per mountain where stable side-wall entrances are available. Ice-lined chambers contain a new tapered, stackable Ice Icicle block.
- Large, connected iron and coal ore lenses, with additional smaller gold, diamond and emerald deposits, within the massif's rock. Preserve existing cave air and structure footprints.
- New chunks only; back up worlds before testing. Mountain detail generation depends on the seed, actual terrain, and structure constraints.

## 0.17.1 — World generation performance hotfix
- Rank mountain centers by climate first, then bound native height scans (at most ten centers and three eight-point rim checks per planning cell); accept the first suitable high-priority candidate instead of exhaustively refining scores.
- Resolve mountain overlap before generating expensive watershed, trail, clearing and ice cave details. Cache exact base heights and retain nearby plans while evicting distant ones.
- Reduce redundant lake and river terrain probes; use existing block states for local frozen-water depth. Optimize the solid stone and air paths in the massif builder.
- No changes to the nominal 941-block mountain diameter, mountain shape profile, trail/cave algorithms, spruce or ore settings. Selection changes can move landforms or reduce the number of viable ones in a seed; test on a new world. Not a guarantee of modpack-specific tick performance.

## 0.17.12 | Mountain trails and timber
- Tapered pad boundaries, blended road shoulders, downhill grade cap, mixed snow and subtle tracked snow, alpine crop patches.
- Timber Saw uses two iron ingots above a stick on the right. Craft it with a log for a round log, a stripped log for a stripped round log, or a round log for Fine Wood. The saw returns after crafting.
- Nordic Spruce and Chestnut doors and hatches use spruce sprites from the active pack. Fine Wood uses recolored Cozy Timber grain. Round models use stepped corners and the native log textures. All timber works independently of BetterLogs and Cozy Timber.
- Removed both families of signs, boats and chest boats. Back up before upgrading. No migration for retired registry entries.
- Optional wildlife via the loaded entity registry. Mob caps, existing spawn controls and other mods still apply. Vanilla hostile spawns filtered in Nordic Mountains. Added fallback 6x8 Fusion sheets for Every Compat Rechiseled plank brick patterns.
