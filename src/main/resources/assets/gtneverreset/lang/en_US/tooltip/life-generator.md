Operates according to Conway's Game of Life
Plant regular {white:Dandelifeons} (not floating flowers) on the dirt or grass board to lay out the starting pattern
Use the mode button to cycle between {white:Input}, {white:Run}, and {white:Output}
Start the machine in {white:Input} mode to record the pattern; planted Dandelifeons are returned to the output bus
Supply Botania {white:Cellular Blocks} to the input bus and start in {white:Run} mode (consumes 1 block per recorded cell each round)
Other blocks on the board block new cells from spawning; breaking or moving a live cell kills it with no drop

Advances one generation every {white:{var:stepTicks} ticks}: a live cell survives with 2 or 3 live neighbors and ages by 1
An empty cell spawns with exactly 3 live neighbors, inheriting their highest previous age; seed cells start at age 0
{yellow:Note: keep the 8 tiles around the controller clear} — cells placed there are cleared on startup without paying out
When any live cell reaches the 8 tiles around the controller, the round settles and clears the board
{gold:{hr}}
Use GT machine casings of a single voltage tier for the outer perimeter
{green:Settled age sum}{color_formula: = sum of live cell ages in the 8 tiles around the controller (capped at {var:maxAge} each)}
{green:Total {EU}}{color_formula: = (settled age sum)² × {var:euMultiplier} × casing voltage}
{green:Run time (ticks)}{color_formula: = settled generations × {var:stepTicks}}
{green:Rated {EU}/t}{color_formula: = total {EU} / run time (rounded down)}
Total EU is credited directly to the owner's wireless energy network; the next round starts once payout completes
{gold:{hr}}
The {white:Lineage} tab tracks the current generation, showing each selected cell's age and ancestry

Both settlement and total extinction consume the round's Cellular Blocks; extinction stops auto-restart
Turning off the machine or switching modes in {white:Run} mode pauses the current round
Starting in {white:Output} mode clears the board and refunds the Cellular Blocks spent on the unfinished round
