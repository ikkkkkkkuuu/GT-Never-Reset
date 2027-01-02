# Super Blast Smelter

The layout and material bindings come from GTL-Enhancedcore 6.9.3 by hongshaotimo (红烧提莫) and contributors, revision `8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff`.

- [Hollow layout](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/gtl/super_blast_smelter.pattern.gz)
- [Controller position, material bindings and hatch rules](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/gtl/upgrades_20260927.json)
- [Removed interior blocks and pattern checksums](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/manifest.json)

On 2026-12-27 GT-Never-Reset converted the 136 × 93 × 121 hollow layout to `assets/gtneverreset/multiblock/super_blast_smelter.mbs`. The conversion reverses the vertical and depth axes for StructureLib and changes the controller symbol from `@` to `~` at offset `(47, 73, 3)`. It preserves all 133,618 occupied positions, including the 468 coils and the 24 hatch positions around the controller. Spaces remain unconstrained.

The uncompressed pattern has SHA-256 `0bad8349abb04f52acb72e725dbf1d06b68b7cc596e30f34667a2cf12df3820b`. The original MBS1 conversion had SHA-256 `18c035320bf9228943d4d467019aebbc989c29194224c5b56066c89c2de6e31f`.

GT-Never-Reset expanded the hatch area to the full 10 × 14 panel inside the controller's iridium frame. This changes 115 Heat Proof Machine Casing positions from `D` to `#` and retains the 24 original hatch positions. All 139 positions still accept the original casing. The updated MBS1 resource has SHA-256 `4bda8e97323849c55252fdc4235a9dcdc2a7f5f9b04fb194df5bf96527ca9509`.

The converted layout is distributed under the GNU Lesser General Public License, version 3. The [packaged license](../gtl-enhanced-wood-chemical-plant/LICENSE.txt) is identical to the [upstream license](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/LICENSE).

GTLCore 1.2.3.4 (`gtlcore-1.2.3.4.jar`, SHA-256 `2ec9eda8cb0b54637c0a68d485cb1d3173bfe68358ddf74f5315cb16cadf62dd`) provided the machine and controller recipe references in `MultiBlockMachineA` and `C2AssemblyLineRecipes`. GT-Never-Reset uses GT New Horizons blocks, hatches and recipe maps with its own processing threads, parameter modules and coil bonuses.
