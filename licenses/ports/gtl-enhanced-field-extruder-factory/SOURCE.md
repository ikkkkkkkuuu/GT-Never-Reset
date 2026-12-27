# Field Extruder Factory

The 75 × 59 × 107 layout comes from GTL-Enhancedcore 6.9.3 by hongshaotimo (红烧提莫) and contributors, revision `8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff`. Its conversion retains the [GNU Lesser General Public License version 3](../gtl-enhanced-wood-chemical-plant/LICENSE.txt) from the [upstream project](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/LICENSE).

- [Hollow layout](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/gtl/field_extruder_factory.pattern.gz)
- [Block bindings and controller position](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/gtl/manifest.json)
- [Hollow pattern checksums](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/8012d7c39c7ea985ce247b2c8fc20dd3fd4284ff/src/main/resources/data/gtl_enhancedcore/structures/hollow/manifest.json)

On 2026-12-27 GT-Never-Reset converted the hollow pattern to `assets/gtneverreset/multiblock/field_extruder_factory.mbs`. The conversion reverses rows and aisles, maps the controller from `@` to `~` at offset (16, 32, 9), and changes the 24 hatch markers from `#` to `X`. It preserves all 51,923 occupied positions and leaves spaces unconstrained. The GTNH bindings use chemical grade glass, GTNR hyper mechanical casings, advanced iridium plated machine casings, molecular casings, containment field generators and hollow casings.

The uncompressed source pattern has SHA-256 `382b5a7c113aa41eb442e0b4bb8730395e3ff55d5da4063a277a3efc7247c604`. The MBS1 resource has SHA-256 `be1c64846d22cfbdbe1e962091251d4afd6fc85c9291bb30e13864f08e66b33b`.

The research and assembly line costs follow the `gtceu:field_extruder_factory` entry in GTLCore's `C2AssemblyLineRecipes` (`gtlcore-1.2.3.4.jar`, SHA-256 `2ec9eda8cb0b54637c0a68d485cb1d3173bfe68358ddf74f5315cb16cadf62dd`). GT-Never-Reset uses its own processing code, adds 16 Universal Joint Factories and substitutes the industrial extruder, neutronium nanites, high pressure resistant casings and UV superconductor base for the corresponding inputs.
