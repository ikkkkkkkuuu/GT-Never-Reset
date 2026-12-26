# Three-ring collider

The visual reference was the GregTech Odyssey large hadron collider
(`gtocore:lhc`) shown in the supplied screenshot.
The upstream [machine definition](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/f48d890e7771317bff9bb2f7400f3b116694b8b5/src/main/java/com/gtocore/common/data/machines/MultiBlockH.java#L57-L92)
and [pattern](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/f48d890e7771317bff9bb2f7400f3b116694b8b5/src/main/resources/pattern/lhc.mbs)
were inspected to identify the original model and its scale.
GregTech Odyssey publishes its [licensing terms](https://github.com/GregTech-Odyssey/GregTech-Odyssey#license) separately.

GT Never Reset uses an independently designed 255 × 11 × 255 layout.
It places the 63- and 127-block rings inside the 255-block main ring.
The control room, beam channels, transfer lines, support spacing and material
profiles are generated from local geometry. The four MBS1 files contain no
imported GTOCore pattern data, code or textures.

Run `python tools/generate_three_ring_collider.py` in this repository to
regenerate `three_ring_collider_{entry,small,medium,large}.mbs` with Python 3.10
or later. The generator takes no external files as input.
