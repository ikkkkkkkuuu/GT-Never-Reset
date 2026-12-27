# Mega Distillery

The layout and block bindings come from GTL-Enhancedcore 6.9.3 by hongshaotimo (红烧提莫) and contributors, revision `8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff`.

- [Hollow layout](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/gtl/mega_distillery.pattern.gz)
- [Controller position, blocks and hatch locations](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/gtl/manifest.json)
- [Removed interior cells and pattern checksums](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/manifest.json)

On 2026-12-27 GT-Never-Reset converted the 87 × 140 × 62 hollow layout to `assets/gtneverreset/multiblock/mega_distillery.mbs`. The conversion reverses the vertical and depth axes for StructureLib and changes the controller from `@` to `~` at offset `(43, 124, 4)`. All 74,798 occupied cells are preserved, including the 970 coil positions and 24 hatch positions around the controller. Spaces remain unconstrained. GT-Never-Reset uses aquatic casings for the watertight casing positions and tiered heating coils in place of fixed tritanium coils.

The uncompressed pattern has SHA-256 `1d9f9d87d00a64e09a3d3ce57cef1b69afb1810444408b55186547e01bda749a`. The MBS1 resource has SHA-256 `1198c9008d0bffa00b2e7effb6da2c7bf02a3b8234dea90d7966e165556fd485`.

[GTLCore](https://github.com/GNSW/GTLCore) 1.2.3.4 by POWSDSSAG, EasterFG, Maple and contributors provided the machine definition (`MultiBlockMachineA`) and controller recipe (`C2AssemblyLineRecipes`). The reference artifact `gtlcore-1.2.3.4.jar` has SHA-256 `2ec9eda8cb0b54637c0a68d485cb1d3173bfe68358ddf74f5315cb16cadf62dd`. GT-Never-Reset replaces the 16 evaporation plants in the controller recipe with 16 industrial fluid heaters, uses UHV sensors and circuits, and applies its own thread scheduling, parameter modules and coil bonuses.

The controller uses the two native GTNH distillation maps. It does not add an evaporation map or change processing recipes.

The adapted layout and recipe data are distributed under the GNU Lesser General Public License, version 3. The [packaged license](../gtl-enhanced-wood-chemical-plant/LICENSE.txt) matches the [GTL-Enhancedcore license](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/LICENSE). The [GNU GPL version 3](../terminal-sorting/LICENSE-GPL-3.0.txt) is also included.
