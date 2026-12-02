Plant real {white:Dandelifeon} flowers on the dirt or grass floor to lay out your starting cells
Use the mode button to cycle through {white:Input}, {white:Run}, and {white:Output}
In {white:Input}, press the power switch to record the pattern and send the original flowers to the output bus
Supply Dandelifeon to the input bus and switch on {white:Run}. Each round uses one flower per saved position
The generator starts the round with cell blocks. Other blocks act as obstacles
Breaking or moving a live cell kills it without dropping a flower

The board advances every {white:{var:stepTicks} ticks}. A live cell survives with two or three live neighbors and ages by one
An empty cell with exactly three live neighbors is born at the highest of their previous ages. Seed cells start at age zero
Seed cells next to the controller die before the first evolution. Later, a live cell in the surrounding eight spaces ends the round
For the settlement, cap each cell's age at {white:{var:maxAge}}, add the ages around the controller, then square the sum
Multiply that score by {white:{var:euMultiplier}} and the perimeter casing tier's nominal voltage to get total EU
Build the perimeter with GT Machine Casings of a single voltage tier
Rated EU/t is the round's EU divided by its duration in ticks
The total EU is credited to the owner's wireless energy account. Automatic play waits while that credit is pending
The {white:Lineage} tab follows the current generation and shows the selected cell's age and parent route

A settled round consumes its seed flowers. If all cells die first, the flowers are consumed and automatic rounds stop
Switch off {white:Run} to pause the current round. Switching modes also pauses it
In {white:Output}, press the power switch to clear the board and recover only the flowers consumed by the current unfinished round
