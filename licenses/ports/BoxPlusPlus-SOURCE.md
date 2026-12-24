# Production Line Encapsulator

The original Box System was developed in [RealSilverMoon/BoxPlusPlus](https://github.com/RealSilverMoon/BoxPlusPlus/tree/bbe19838f40af0ea25f44b17d3ff7167ff2adddb).
The reference revision for this adaptation is `bbe19838f40af0ea25f44b17d3ff7167ff2adddb`.

The production line uses the original progression and machine families, batch duration and power rules, expected output accounting, wireless operation and routing interchange format. The related references are BoxModule, RecipeLoader, GTMachineBox, BoxRoutings, BoxRecipe, ItemContainer, FluidContainer and Util. The upstream license is reproduced in [BoxPlusPlus-LICENSE.txt](BoxPlusPlus-LICENSE.txt).

GT-Never-Reset uses its own structure, module sockets, pixel art, four-line thread scheduling and ModularUI 2 implementation. Imports resolve registered recipes against the installed GTNH version. Numeric inventory and energy calculations use extended counts to support large batches.
