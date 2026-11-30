# Petrochemical Plant structure

The 10 × 14 × 11 layout and material bindings originate from GTLCore contributors at GNSW/GTLCore revision `d76e55ab8f6a08d89cb5186bce7dc06aa9ce0c47`. GregTech Leisure Enhanced's campus catalog confirms the machine's runtime dimensions, axes and controller position at GTL-Enhancedcore revision `97197a5abdd34cd66e2eb939b01e2ef9a7fa8cc7`.

- [GTLCore layout](https://github.com/GNSW/GTLCore/blob/d76e55ab8f6a08d89cb5186bce7dc06aa9ce0c47/src/main/java/org/gtlcore/gtlcore/common/data/machines/structure/MultiBlockMachineAStructureC.java)
- [GTLCore material and hatch bindings](https://github.com/GNSW/GTLCore/blob/d76e55ab8f6a08d89cb5186bce7dc06aa9ce0c47/src/main/java/org/gtlcore/gtlcore/common/data/machines/MultiBlockMachineA.java)
- [GTL-Enhancedcore runtime campus catalog](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/97197a5abdd34cd66e2eb939b01e2ef9a7fa8cc7/src/main/resources/data/gtl_enhancedcore/worldgen/factory_campus_machines.json)
- [GTL-Enhancedcore default native casing optimization](https://github.com/hongshaotimo/GTL-Enhancedcore/blob/97197a5abdd34cd66e2eb939b01e2ef9a7fa8cc7/src/main/java/com/gtl/enhancedcore/common/structure/NativeStructureHollowing.java)

GT-Never-Reset converted the layout to `assets/gtneverreset/multiblock/petrochemical_plant.mbs` on 2026-11-30. The conversion reverses source rows and aisles for StructureLib's down and back directions, maps the controller to `~` at `(7, 12, 0)`, and replaces 48 fully enclosed fixed casing cells with unconstrained spaces according to the Enhanced policy. GregTech New Horizons 1.7.10 blocks supply the material and hatch bindings.

The ported layout is distributed under the GNU Lesser General Public License, version 3. The [packaged GTLCore license](../large-fragment-world-collector/LICENSE.txt) is identical to the pinned upstream license.
