# ERYDON Themelios for Fabric 26.4.1

![ERYDON Themelios animated logo](docs/branding/themelios-logo.gif)

ERYDON Themelios provides ERYDON's compact catalogue of basic architectural shapes
for Minecraft 26.4.1.

Use compat3 builds of all installed family mods. If you use a Collection
resource pack, choose its compat3 release too.
Themelios reads connected texture rules only from
`assets/minecraft/synapheia/themelios/`. For custom packs move just the
`.properties` files from `assets/minecraft/optifine/ctm/themelios/`, keeping
their relative paths. Keep images and atlas entries at their existing paths.
Reload with F3+T after changing packs.

The inventory and Axiom item palette centre each shape across stone finishes.
Thin slices stand upright and cornices show the moulding.

In Creative, aim at stonework and press **J** to preview its available settings.
Adjust thickness, face or orientation and choose **Apply**. Waterlogging stays
on the debug stick. Use the matching piece on the exposed face to thicken a
layer. Sneak to place a separate piece.

Version 1.8.0 uses native 16x textures. The unified ERYDON Collection 32x and
64x resource packs support ERYDON Themelios, ERYDON, and Daedalon together.
Connected textures are rendered by the built-in Synapheia engine; Continuity
is neither required nor bundled.

For Minecraft 26.4.1, use Java 25, Fabric Loader 0.20.1 or newer and Fabric API
0.170.1+26.4.1. Optional item browser integrations cover REI and JEI. This
target omits EMI because it has no release for 26.4.1.

Synapheia now streams quads through Fabric's renderer, caches rule lookups
per reload and skips clipping when geometry fits inside a single tile.
Solid stone shapes omit completely covered faces. For resource packs that
change those shapes, set `-Derydon.perf.stoneFaceCulling=false`.

Search for `tile` or `grout` to find all 648 tiled blocks. The catalogue
includes 12 shapes in 27 stones, each in standard and aged finishes.

**Changed in 1.7.1**

Mod Menu now shows the full ERYDON Themelios logo. Open the settings to see
the animated plaque. If there is too little room or the artwork is missing,
the header shows the mod name as text.

This repository is source-available under Oliver's restricted licence. It is
not open-source software; see `LICENSE`. Source build-tool licences and
attributions are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
Publishing this source does not change those licence terms.

Source and issue tracking are available at
[erydon-mod/themelios](https://github.com/erydon-mod/themelios).
This branch targets Minecraft 26.4.1. For older versions, choose
[Minecraft 1.20.1 (`main`)](https://github.com/erydon-mod/themelios/tree/main) or
[Minecraft 1.21.1 (`codex/fabric-1.21.1`)](https://github.com/erydon-mod/themelios/tree/codex/fabric-1.21.1)
for the matching source.

## Development checks

See [Stone meshes](docs/STONE_MESHES.md) for coverage, resource-pack behaviour
and the geometry checks.

Use Java 25 and Python 3 to run source validation without packaging a JAR:

```text
python -m pip install Pillow
bash ./gradlew --no-daemon check
bash ./gradlew --no-daemon runGameTest
```

The catalogue, search terms and help text support English, German, Spanish,
French and Japanese.

`check` verifies the catalogue, translations, loot resources, ID aliases,
inventory previews and texture packaging. Plain and patterned previews match
their native connected-texture artwork; composed metal-inlay previews retain
their dedicated artwork. `runGameTest` tests real server loot in an isolated
`build/gametest` world, including stacked quantities and a data-pack override;
it writes `build/reports/gametest/loot.xml`. The test mod is separate from
production sources and does not open player saves.

On Windows PowerShell, use `.\gradlew.bat` instead of `bash ./gradlew`.
GitHub Actions runs these same source and server checks without packaging a JAR.
To build the release JAR after validation, run:

```text
bash ./gradlew --no-daemon jar
```

The output is
`build/libs/themelios-fabric-mc26.4.1-compat3-1.8.0.jar`.
