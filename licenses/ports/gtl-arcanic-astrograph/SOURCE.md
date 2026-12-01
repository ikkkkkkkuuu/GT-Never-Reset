# GTLAdditions Arcanic Astrograph structure

The Arcanic Astrograph geometry comes from GTLAdditions revision `4cc5e714200c9563d93308080728c13277bf04eb` under LGPL v3. Copies of the LGPL and GPL are included in this directory. [GTLAdditions source](https://github.com/Dragonators/GTLAdditions/tree/4cc5e714200c9563d93308080728c13277bf04eb)

The machine uses the Eye of Harmony factory pattern. The shipped `eye_of_harmony.bin` matches the JSON at every coordinate. [Machine definition](https://github.com/Dragonators/GTLAdditions/blob/4cc5e714200c9563d93308080728c13277bf04eb/src/main/java/com/gtladd/gtladditions/common/machine/multiblock/MultiBlockMachine.kt#L650) [Pattern source](https://github.com/Dragonators/GTLAdditions/blob/4cc5e714200c9563d93308080728c13277bf04eb/scripts/structure_sources/multiblock/eye_of_harmony.json)

The GTNR resource `src/main/resources/assets/gtneverreset/multiblock/arcanic_astrograph.mbs` preserves the 33 × 33 × 33 pattern and all characters, including spaces. The MBS1 array uses a row index from top to bottom and a depth index from front to back. The conversion is `target[y][z] = aisles[32 - z][32 - y]` to change GTCEu LEFT/UP/FRONT into StructureLib LEFT/DOWN/BACK. The controller sits at offset `(16, 16, 0)`. All 36 `B` positions lie on the controller face.

GTNR maps the retained geometry to the native GTNH Eye of Harmony blocks.

| Pattern character | GTNH block |
| --- | --- |
| `A` | Reinforced Spatial Structure Casing |
| `B` | Infinite Spacetime Energy Boundary Casing or a supported hatch or bus |
| `D` | Reinforced Temporal Structure Casing |
| `E` | Gallifreyan Time Dilation Field Generator |
| `F` | Spacetime Compression Field Generator, with one tier across all positions |
| `G` | Gallifreyan Stabilisation Field Generator |

The spacetime compression field tier gates recipe eligibility. The highest time dilation and stabilisation field generators are required to form the structure.

MBS1 SHA-256 `1807e1087dfe44133c1c987f9e8c4b0c25ffbacd3a39f161c403f4bf1dfd7854`.
