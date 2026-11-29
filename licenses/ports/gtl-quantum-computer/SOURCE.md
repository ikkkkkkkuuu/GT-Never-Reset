# GTL-Extend Quantum Computer structure

The original structure is from [QiuYe-QAQ/GTL-Extend](https://github.com/QiuYe-QAQ/GTL-Extend/tree/7128734f979363d51da0152035b28523ae2744df), commit `7128734f979363d51da0152035b28523ae2744df`, under the accompanying MIT license.

The aisle order comes from [QuantumComputerMultiBlock.java](https://github.com/QiuYe-QAQ/GTL-Extend/blob/7128734f979363d51da0152035b28523ae2744df/src/main/java/cn/qiuye/gtlextend/common/data/machines/MultiBlock/QuantumComputerMultiBlock.java). The shape rows come from [QuantumComputer_Part1.java](https://github.com/QiuYe-QAQ/GTL-Extend/blob/7128734f979363d51da0152035b28523ae2744df/src/main/java/cn/qiuye/gtlextend/common/data/machines/MultiBlock/QuantumComputer/QuantumComputer_Part1.java) and [QuantumComputer_Part2.java](https://github.com/QiuYe-QAQ/GTL-Extend/blob/7128734f979363d51da0152035b28523ae2744df/src/main/java/cn/qiuye/gtlextend/common/data/machines/MultiBlock/QuantumComputer/QuantumComputer_Part2.java).

The GTNR MBS1 resource `src/main/resources/assets/gtneverreset/multiblock/gtl_quantum_computer.mbs` preserves the full 149 × 74 × 149 geometry and all unconstrained spaces. Rows and aisles are reversed along the vertical and depth axes to preserve each position when converting the GTCEu LEFT/UP/FRONT convention to StructureLib LEFT/DOWN/BACK. The controller marker changes from `H` to `~`. The GTNR controller maps the original symbols to available blocks and hatches.

MBS1 SHA-256 `71da29a4869c3e9fca69a6400ccca71a71a04610a624d279eec38f1c64d3ae4b`.
