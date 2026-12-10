Supports multiple Dimension Hatches (1 dimension marker per hatch); the machine cycles through their recipes to harvest multiple dimensions in parallel
Programmed circuits 1–{var:lastOreCircuit} select weighted ore groups, circuit 0 selects special recipes, and circuits {var:firstFluidCircuit}+ harvest fluids with drills
Without a circuit set, recipes are chosen automatically; when a compatible drill is present, it switches to fluid harvesting and prefers the drill with the lowest wear rate
Supply noble gases via fluid input hatches to multiply ore and fluid yields
Each thread consumes gas upfront based on recipe duration ({var:gasLitersPerSecond} L/s), automatically choosing the highest-multiplier gas with enough supply
Neon ×{var:neonMultiplier}, Krypton ×{var:kryptonMultiplier}, Xenon ×{var:xenonMultiplier}, Oganesson ×{var:oganessonMultiplier}; threads without enough gas run at ×1
Without Dimension Hatches, separate dimension markers and circuits across individual input buses (or separate ME patterns) to run multiple routes at once
Higher voltage does not speed up recipes; increasing total power allows more concurrent threads
