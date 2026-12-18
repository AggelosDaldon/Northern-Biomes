# Northern Biomes

A Forge 1.20.1 expansion of the northern wilderness by AggelosDaldon.

## v0.1.0
- Nordic Taiga: cool, open inland conifer forests with gentle terrain, grassy clearings, podzol and coarse dirt patches.
- Nordic Spruce: original 20–35-block giant trees with irregular branching, 2×2 or 3×3 trunks and a complete wood family. A single sapling grows a smaller tree; four saplings in a square grow a giant.
- Original 16×16 warm brown timber and deep evergreen foliage textures.
- Compatible with ordinary vanilla world generation through TerraBlender, not a replacement world preset. Existing chunks are not regenerated.

## Install
Install Forge for Minecraft 1.20.1, TerraBlender Forge 1.20.1 (3.0.1.10 or later compatible version), and this mod on both the client and the dedicated server. Java 17 is recommended.

Create a new world, or explore newly generated chunks in an existing world. Use `/locate biome northern_biomes:nordic_taiga` to find it. For a tree test, use `/place feature northern_biomes:nordic_spruce_tree` on a clear dirt/grass area.

Nordic Taiga is cold but not permanently frozen (temperature 0.23); seasonal snow depends on any installed season/weather mods. Terrain is biased toward flatter vanilla noise parameters, not forcibly flattened.

## Build
`./gradlew build` (Java 17). Output: `build/libs/northern_biomes-0.1.0.jar`.
