Install multiple Fragment Dimension Hatches with one dimension marker in each to collect from several dimensions at once. The collector takes turns starting recipes from each dimension.
Programmed circuit settings 1–{var:lastOreCircuit} select ore groups. Setting 0 selects special recipes. Settings starting at {var:firstFluidCircuit} select drill-based fluid collection.
An ore group can contain several veins from the same dimension. Its recipe duration is the sum of their individual durations.
Set or insert programmed circuits in an input bus to filter the recipes available to the dimension hatches. Without programmed circuits, the collector selects recipes automatically and switches to fluid collection when a compatible drill head is available.
Fluid collection uses the compatible drill with the lowest wear rate.
Supply noble gas through a fluid input hatch to boost ore and drilled fluid yields.
At startup, each collection thread consumes {var:gasLitersPerSecond} L/s of recipe time and uses the strongest gas available in sufficient quantity.
Neon gives ×{var:neonMultiplier}, krypton ×{var:kryptonMultiplier}, xenon ×{var:xenonMultiplier}, and oganesson ×{var:oganessonMultiplier}. A thread with insufficient gas runs at ×1.
With no dimension hatches installed, use separate input buses or ME patterns to run different dimension markers and circuits at the same time.
Higher supply voltage does not shorten recipes. Additional power can run more threads.
