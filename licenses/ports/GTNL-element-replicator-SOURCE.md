# Cross-Recipe Element Replicator structure

The structure layout is adapted from the GT Not Leisure contributors' Element Copying multiblock at revision `fdf3f3d0c4ca7a57d18b1421e84b12e8986c11ef`. The original editable shape and controller mapping are available in the upstream repository.

- [Editable upstream shape](https://github.com/GTNotLeisure/GT-Not-Leisure/blob/fdf3f3d0c4ca7a57d18b1421e84b12e8986c11ef/multiblock/element_copying.mb)
- [Upstream controller](https://github.com/GTNotLeisure/GT-Not-Leisure/blob/fdf3f3d0c4ca7a57d18b1421e84b12e8986c11ef/src/main/java/com/science/gtnl/common/machine/multiblock/ElementCopying.java)

The GTNR shape replaces all eight `B` markers with `A` and uses Molecular Casings at the sixteen resulting `A` positions. It preserves hatch positions, whitespace, layer order and the controller offset. To regenerate `cross_recipe_element_replicator.mbs`, read the upstream text with `StructureFileCodec.readText`, replace `B` with `A` in each row, then write the result with `StructureFileCodec.writeBinary`.

The adapted structure is distributed under [GPL version 3](GTNL-LICENSE.txt).
