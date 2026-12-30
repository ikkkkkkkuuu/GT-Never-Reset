# Universal Steam Machine

GT-Never-Reset adapted the General Purpose Steam Engine layout and crafting patterns from GTL-Extend by QiuYe, revision `7128734f979363d51da0152035b28523ae2744df`.

- [Structure](<https://github.com/QiuYe-QAQ/GTL-Extend/blob/7128734f979363d51da0152035b28523ae2744df/src/main/java/cn/qiuye/gtlextend/common/data/machines/MultiBlock/MultiBlockStructure.java#L7-L12>)
- [Block bindings and machine settings](<https://github.com/QiuYe-QAQ/GTL-Extend/blob/7128734f979363d51da0152035b28523ae2744df/src/main/java/cn/qiuye/gtlextend/common/data/machines/MultiBlockMachineA.java#L92-L147>)
- [World Core recipe](<https://github.com/QiuYe-QAQ/GTL-Extend/blob/7128734f979363d51da0152035b28523ae2744df/src/main/java/cn/qiuye/gtlextend/data/recipe/AdvFormulationLimitsRecipe.java#L25-L31>)
- [Controller recipe](<https://github.com/QiuYe-QAQ/GTL-Extend/blob/7128734f979363d51da0152035b28523ae2744df/src/main/java/cn/qiuye/gtlextend/data/recipe/GTLEXMachineRecipe.java#L74-L82>)

The MBS1 file `assets/gtneverreset/multiblock/universal_steam_machine.mbs` stores the 5 × 5 × 5 shape in horizontal layers from top to bottom, with rows running front to back. StructureLib transposes the layers at load time. The controller is at offset (2, 4, 0), with one World Core at the center, 79 casing or hatch positions and 44 unconstrained spaces. The file has SHA-256 `a6a145b63e6323ca7b8933928e390ec177959e06f8ee3fc79ddaa03b7f80d5d7`.

The GTNH controller recipe places Bronze Plated Bricks in the four corners, a High Pressure Steam Forge Hammer in the center and World Cores in the remaining four slots. GT-Never-Reset supplies the World Core texture and the machine implementation.

The [MIT license](LICENSE.txt) matches the [upstream license](https://github.com/QiuYe-QAQ/GTL-Extend/blob/7128734f979363d51da0152035b28523ae2744df/LICENSE).
