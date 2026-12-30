# AE2Things fluid substitution

GT Never Reset adapts the crafting pattern fluid substitution feature from
[AE2Things 1.4.13](https://github.com/GTNotLeisure/AE2Things/tree/436da0a1396ed1d0956cffc1e9989405b655da0e).

Copyright (c) 2024-2026 the AE2Things contributors (see the git history)

Copyright (c) 2026 GTNotLeisure org (Applied Botanics module, 29x maintenance)

The upstream implementation is distributed under the GNU General Public License version 3.
See [LICENSE](LICENSE) for the full text.

GT Never Reset adapted the behavior on 2026-12-30. The port preserves the
`substituteFluids` pattern flag and the original crafting ingredients. It uses GTNR's
terminal layout, a new button graphic, conditional mixin loading, and GTNR's own
assembler matrix and pattern restoration paths. An installed AE2Things version with
fluid substitution takes precedence. No upstream textures are included.
