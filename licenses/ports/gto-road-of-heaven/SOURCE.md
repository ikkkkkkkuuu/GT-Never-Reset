# Road of Heaven

GTNR adapted the [Road of Heaven structure](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/resources/pattern/road_of_heaven.mbs) by the GregTech Odyssey contributors on 2026-12-26. The source revision is 3121e23241e7f6ccd2e6a8dbd5655962de63ed9a, licensed under LGPL v3. The LGPL and the GPL it incorporates are included here. The original file has SHA-256 829e57b489ecdd7205e070c0fb9259a13930747aef7f2f595b7a5c94b51684a1.

The [machine definition](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/common/data/machines/MultiBlockB.java#L690-L758) identifies the symbols. The [assembly line recipe](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/data/recipe/classified/AssemblyLineA.java#L361-L386) provided the reference for the controller. GTNR substitutes GTNH materials and uses the GTNH Space Elevator controller implementation and its module interface.

The conversion maps the original LEFT, UP, FRONT axes to MBS1 via target[y][z][x] = aisles[240 - z][184 - y][x] before StructureLib transposes it. The resulting shape spans 241 × 185 × 241. The controller at (120, 183, 0) changes from v to ~. A GTNH Space Elevator Cable replaces one internal support at (120, 183, 120). Each of the 64 k slots uses a 1 × 5 × 2 GTNH module footprint, with its back over the adjacent R base. The 576 replaceable x positions cover 64 Q, 64 R and 448 spaces. Former w slots accept a base casing. All other characters and spaces are preserved.

The converted file assets/gtneverreset/multiblock/road_of_heaven.mbs has SHA-256 dfb7afe04ebe151717c1ae93afccb4a0416a9c79d7e6dd1e10e68dbeaa01458b.
