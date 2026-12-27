# Integrated Assembler

The GregTech Odyssey contributors publish [GTOCore](https://github.com/GregTech-Odyssey/GTOCore/tree/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a) under LGPL v3. GTNR used revision `3121e23241e7f6ccd2e6a8dbd5655962de63ed9a` for the structures and recipe below. This directory contains the upstream LGPL and the GPL v3 text it incorporates.

## Current structure

On 2026-12-26 GTNR adapted the [Nyarlathotep's Tentacle pattern](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/resources/pattern/nyarlathoteps_tentacle.mbs) and its [block definitions](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/common/data/machines/MultiBlockD.java#L420-L467) to GTNH blocks. The workshop retains its unordered assembly line and precise assembler modes.

The source axes are LEFT, UP and FRONT. GTNR stores the rows as `target[y][z][x] = aisles[48 - z][47 - y][x]` for StructureLib's `transpose`. The 165 × 48 × 49 structure retains all 29,045 occupied positions and 359,035 spaces. Offsets start at zero.

- The controller at `(82, 23, 0)` changes from `a` to `~`. The 62 `A` positions accept workshop hatches.
- The upstream file has 34 `~` positions at the ends. Its block definitions assign a restraint device to `+`, which does not occur in the file, and do not assign a block to `~`. GTNR uses `b` for restraint devices at those positions.
- GTNR replaces 12 `[` positions with tiered electronic unit casings (`c`). They sit two and three blocks from `(82, 23, 24)` along all six cardinal directions.

The converted file `assets/gtneverreset/multiblock/integrated_assembler.mbs` has SHA-256 `4fdb8bf835b01a27f9de23bdf88ef1fe544130e93e061869a6b98c073b22b7c8`.

## Original workshop and controller recipe

On 2026-12-24 GTNR adapted the [Integrated Assembler pattern](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/resources/pattern/integrated_assembler.mbs) and its [block definitions](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/common/data/machines/MultiBlockA.java#L2007-L2042). The [controller recipe](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/data/recipe/classified/AssemblyLine.java#L3727-L3752) provided the reference for GTNR's crafting requirements.

The original 48 × 13 × 19 conversion used `target[y][z][x] = aisles[47 - x][12 - y][18 - z]` and a controller offset of `(8, 10, 0)`. Its SHA-256 is `9c6e0841ea0148a8348a369295f0061ac17a96ae315643013223967eda11a06c`.
