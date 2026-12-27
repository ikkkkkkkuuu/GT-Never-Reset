# Superconducting Electromagnetism Factory

The structure comes from GTL-Enhancedcore 6.9.3 by hongshaotimo (红烧提莫) and contributors, revision `8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff`. The converted layout is distributed under the GNU Lesser General Public License, version 3. The [packaged license](../gtl-enhanced-wood-chemical-plant/LICENSE.txt) matches the [upstream license](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/LICENSE).

- [Hollow layout](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/gtl/superconducting_electromagnetism.pattern.gz)
- [Block bindings, controller position and hatch rules](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/gtl/upgrades_20260927.json)
- [Hollowing and checksums](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/manifest.json)

On 2026-12-27 GT-Never-Reset converted the 135 × 141 × 107 layout to `assets/gtneverreset/multiblock/superconducting_electromagnetism.mbs`. The conversion reverses the vertical and depth axes for StructureLib, changes the controller from `@` to `~` at offset (91, 106, 6) and maps the 24 hatch positions from `#` to `X`. All 79,428 occupied positions are preserved. Spaces remain unconstrained.

The uncompressed pattern has SHA-256 `ff2a57e61b3e0e9740625107fa26d92e0b0fdaf962ad1070d16bdbcb0db04600`. The MBS1 file has SHA-256 `e3b4ab6d873d6770f653420f4440593443b1452dd3388057f550d7283209a27b`.

GTLCore 1.2.3.4 (`gtlcore-1.2.3.4.jar`, SHA-256 `2ec9eda8cb0b54637c0a68d485cb1d3173bfe68358ddf74f5315cb16cadf62dd`) supplied the controller and Lafium casing recipe references in `C2AssemblyLineRecipes` and `C2AssemblerRecipes`. GT-Never-Reset uses GTNH materials, four GregTech recipe maps, shared recipe threads and voltage bonuses. Naquadah alloy coils and shielded accelerator casings replace the molybdenum disilicide coils and accelerated pipelines.
