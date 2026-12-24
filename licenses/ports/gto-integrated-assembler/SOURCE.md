# Integrated Assembler

GTNR adapted the [GTOCore Integrated Assembler pattern](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/resources/pattern/integrated_assembler.mbs) by the GregTech Odyssey contributors on 2026-12-24. The source revision is `3121e23241e7f6ccd2e6a8dbd5655962de63ed9a`. The pattern is distributed under LGPL v3. This directory contains the upstream LGPL and the GPL v3 text it incorporates.

The [machine definition](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/common/data/machines/MultiBlockA.java#L2007-L2042) defines the block symbols. GTNR uses GTNH blocks and processes unordered assembly line inputs. The [controller recipe](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/data/recipe/classified/AssemblyLine.java#L3727-L3752) provided the reference for its crafting requirements.

GTNR converted the source axes FRONT, UP and RIGHT into MBS1 rows for StructureLib's `transpose`. The conversion `target[y][z][x] = aisles[47 - x][12 - y][18 - z]` preserves all 48 × 13 × 19 positions, including the 7,152 spaces. The controller sits at offset `(8, 10, 0)`. The 55 replaceable `B` positions are grouped on the front and back faces.

The converted file `assets/gtneverreset/multiblock/integrated_assembler.mbs` has SHA-256 `9c6e0841ea0148a8348a369295f0061ac17a96ae315643013223967eda11a06c`.
