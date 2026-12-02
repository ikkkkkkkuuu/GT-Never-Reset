This machine works like Conway's Game of Life
Plant real {white:Dandelifeon} flowers on the dirt or grass floor to lay out your starting cells
Use the mode button to cycle through {white:Input}, {white:Run}, and {white:Output}
In {white:Input}, press the power switch to record the pattern and send the original flowers to the output bus
Supply Botania {white:Cellular Blocks} to the input bus and switch on {white:Run}. Each round takes one block per recorded position
Other blocks can prevent cells from being born. Breaking or moving a live cell kills it without drops

The board advances every {white:{var:stepTicks} ticks}. A live cell survives with two or three live neighbors and ages by one
An empty cell with exactly three live neighbors is born at the highest of their previous ages. Seed cells start at age zero
Seed cells in the eight spaces around the controller die at the start of the first generation. Removing them does not trigger settlement
After each generation, a live cell in any of those eight spaces ends the round and triggers settlement
Entering settlement clears all cells from the board
{gold:{hr}}
Build the perimeter with GT Machine Casings of a single voltage tier
{green:Settlement age sum}{color_formula: = Σ min(age of each adjacent live cell, {var:maxAge})}
{green:Total {EU}}{color_formula: = settlement age sum² × {var:euMultiplier} × casing tier's nominal voltage}
{green:Evolution time (ticks)}{color_formula: = generation at settlement × {var:stepTicks}}
{green:Rated {EU}/t}{color_formula: = floor(total {EU} / evolution time)}
The total EU is credited to the owner's wireless energy account. Automatic play waits while that credit is pending
{gold:{hr}}
The {white:Lineage} tab follows the current generation and shows the selected cell's age and parent route

Cellular Blocks are consumed when the round settles or all cells die. If all cells die, automatic rounds stop
Switch off {white:Run} to pause the current round. Switching modes also pauses it
In {white:Output}, press the power switch to clear the board and return only the Cellular Blocks taken for the unfinished round
