# GTL Enhanced PCB Factory structure

The PCB Factory layout comes from hongshaotimo (红烧提莫) and contributors to GregTech Leisure Enhanced's GTL-Enhancedcore 6.9.3, revision `8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff`. The structure is distributed under the GNU Lesser General Public License version 3. The [packaged license](../gtl-enhanced-wood-chemical-plant/LICENSE.txt) is identical to the [upstream license](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/LICENSE).

- [Default structure](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/gtl/pcb_factory.pattern.gz)
- [Block and hatch bindings](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/gtl/upgrades_20261013.json)
- [Hidden cell removals and pattern checksums](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/manifest.json)

GT-Never-Reset converted the 77 × 34 × 45 layout to `assets/gtneverreset/multiblock/gtl_pcb_factory.mbs` on 2026-12-26. The conversion reverses rows and aisles for StructureLib's down and back directions and maps the controller from `@` to `~` at (69, 22, 4). All 17,479 occupied positions, including the 24 hatch slots around the controller, and all unconstrained spaces are preserved. The controller binds the symbols to blocks and hatches available in GT New Horizons.

The uncompressed source pattern has SHA-256 `08939b58ee88c5aef4526313cec03920964f728a9c72b435079b3c0491dff20c`. The MBS1 resource has SHA-256 `deba32a7e2ac55d868ae3b409224d2218d1dfc0426e556b1cc698392cd79d965`.

## Gameplay references

The assembly line inputs, nanite discounts and overclock behavior were checked against `C2AssemblyLineRecipes` and `PCBFactoryMachine` in GTLCore 1.2.3.4 (JAR SHA-256 `2ec9eda8cb0b54637c0a68d485cb1d3173bfe68358ddf74f5315cb16cadf62dd`). The enhanced pack's [mutable controller](https://github.com/Dragonators/GTLAdditions/blob/d609682ab2f173301283c8c7c3fd0660b3e06df7/src/main/java/com/gtladd/gtladditions/common/machine/multiblock/controller/mutable/MutablePCBFactoryMachine.kt) and [thread multiplier table](https://github.com/Dragonators/GTLAdditions/blob/d609682ab2f173301283c8c7c3fd0660b3e06df7/src/main/java/com/gtladd/gtladditions/utils/ThreadMultiplierStrategy.kt) were consulted for comparison.

GT-Never-Reset implements processing with its own independent recipe threads, parameter modules and the GT5U PCB recipe map. Transcendent Metal takes the place of Vibranium in the controller slot. The assembly line uses Neutronium nanites in place of Iridium and includes the GT5U PCB Factory, Bio Chamber and Cooling Tower. The original hermetic casing positions can be upgraded together to radiation-proof photolithographic framework casings to unlock tier III recipes.
