In the stopped machine's arena, place GT machine casings of a single voltage tier to lay out your starting cells
Select {white:Capture Pattern} to save their positions and send the original casings to the output bus
Supply matching casings to the input bus and turn on the {white:Power Switch}. Each round uses one casing per saved position
Other blocks on the board act as obstacles. Breaking or moving a live cell kills it without dropping a casing

The board advances every {white:{var:stepTicks} ticks}. A live cell survives with two or three live neighbors and ages by one
An empty cell with exactly three live neighbors is born at the highest of their previous ages. Seed cells start at age zero
Seed cells next to the controller die before the first evolution. Later, a live cell in the surrounding eight spaces ends the round
For the settlement, cap each cell's age at {white:{var:maxAge}}, add the ages around the controller, then square the sum
Multiply that score by {white:{var:euMultiplier}} and the seed tier's nominal voltage to get total EU
Rated EU/t is the round's EU divided by its duration in ticks
The total EU is credited to the owner's wireless energy account. Automatic play waits while that credit is pending

A settled round consumes its seed casings. If all cells die first, the casings are consumed and automatic rounds stop
Turn off the power switch to pause the current round
Select {white:Stop & Return} to clear the board and recover only the casings consumed by the current unfinished round
