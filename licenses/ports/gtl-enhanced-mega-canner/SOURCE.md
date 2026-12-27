# Mega Canner structure

The layout and material bindings come from GTL-Enhancedcore 6.9.3 by hongshaotimo (红烧提莫) and contributors, revision `8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff`.

- [Hollow layout](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/gtl/mega_canner.pattern.gz)
- [Controller position, material bindings and hatch rules](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/gtl/manifest.json)
- [Removed interior blocks and pattern checksums](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/manifest.json)

On 2026-12-27 GT-Never-Reset converted the 84 × 59 × 94 hollow layout to `assets/gtneverreset/multiblock/mega_canner.mbs`. The conversion reverses the vertical and depth axes for StructureLib. It maps the controller from `@` to `~` at offset (52, 34, 0) and its 24 surrounding hatch positions from `#` to `X`. The layout preserves all 43,757 occupied positions and leaves the spaces unconstrained. GT-Never-Reset provides the GTNH block bindings, controller recipe and machine behavior.

The uncompressed source pattern has SHA-256 `cd53a597ee1427e8e99761cc855b1e303a026b73dea45d90097efce54c1e31f1`. The MBS1 resource has SHA-256 `737bf3960ec3ac489427501069a51c2002681004c44756c933e2510c6fc47a34`.

The converted layout is distributed under the GNU Lesser General Public License version 3. The [packaged license](../gtl-enhanced-wood-chemical-plant/LICENSE.txt) matches the [upstream license](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/LICENSE).
