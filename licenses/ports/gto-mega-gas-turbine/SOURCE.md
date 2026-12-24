# Mega Gas Turbine

GTNR adapted the two structure patterns from [GTOCore](https://github.com/GregTech-Odyssey/GTOCore/tree/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a), revision `3121e23241e7f6ccd2e6a8dbd5655962de63ed9a`, on 2026-12-24. The patterns are distributed under LGPL v3. This directory includes the upstream LGPL text and the GPL v3 text it incorporates.

| GTNR resource in `assets/gtneverreset/multiblock/` | GTOCore source | Controller offset |
| --- | --- | --- |
| `mega_gas_turbine.mbs` | [MachineRegisterUtils.registerMegaTurbine](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/utils/register/MachineRegisterUtils.java#L488-L566) | `(5, 5, 0)` |
| `mega_gas_turbine_upgrade.mbs` | [GeneratorMultiblock.GAS_MEGA_TURBINE](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/common/data/machines/GeneratorMultiblock.java#L303-L364) | `(6, 5, 1)` |

GTNR converted the GTCEu aisles into MBS1 rows with `target[y][z] = aisles[depth - 1 - z][height - 1 - y]` for StructureLib's `transpose`. The conversion preserves all spaces, replaces the controller markers `D` and `K` with `~`, and maps the upgrade's `A`–`J` to `a`–`j` so each symbol has one meaning in the shared definition. The two pieces overlap only at the controller.

The Minecraft 1.7.10 implementation uses GregTech and StructureLib. The references for operation, rotor placement and assembly are [TurbineMachine](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/common/machine/multiblock/generator/TurbineMachine.java), [GTOPredicates.RotorBlock](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/api/pattern/GTOPredicates.java#L159-L237) and [Assembler](https://github.com/GregTech-Odyssey/GTOCore/blob/3121e23241e7f6ccd2e6a8dbd5655962de63ed9a/src/main/java/com/gtocore/data/recipe/classified/Assembler.java#L741-L752).
