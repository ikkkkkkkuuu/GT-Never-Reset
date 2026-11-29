Supplies computation to TecTech Research Stations and other TecTech machines.

{green:{bold:Computation}}
Coil temperature and circuit number each contribute half of the output range.
Uses the coil's rated temperature, from {green:{var:minTemperature} K} for Cupronickel to {green:{var:maxTemperature} K} for Eternal.
Place a programmable circuit in the controller's bottom-right slot and {green:set its number to {var:minCircuit}–{var:maxCircuit}}.
{white:C = {var:minCw} + ({var:maxCw} − {var:minCw}) × (T / {var:maxTemperature} + S / {var:maxCircuit}) / 2}
T is the coil temperature in K and S is the programmed circuit number. Round C down to a whole CW/t.
{green:1 CW/t = {var:computationPerCw} GTNH computation/t}

{gold:{bold:Wireless power}}
Draws EU from the controller owner's wireless energy network.
{white:log10(E) = A × C + B}, where A ≈ {var:energyCoefficient} and B ≈ {var:energyIntercept}. Round E up to a whole EU/t.
The theoretical lower endpoint is {var:minEnergy} EU/t at {var:minCw} CW/t. Full output draws {yellow:{var:maxEnergy} EU/t}.
The lowest setting, Cupronickel with circuit number {var:minCircuit}, produces {green:{var:lowestSettingCw} CW/t} and draws {yellow:{var:lowestSettingEnergy} EU/t}.

{aqua:{bold:Coolant}}
Feed Gelid Cryotheum into a fluid input hatch. It uses {aqua:1 L/t per {var:cwPerLiter} CW/t}. {red:Output stops if coolant or EU runs short.}

{light_purple:{bold:Sending computation}}
{light_purple:Wired}  Paint both optical connectors and the data pipes the same color.
{light_purple:Wireless}  Install a Cloud Computation Server Hatch. Set the request in a Cloud Computation Client Hatch on the same team.
