Supplies computation to TecTech Research Stations and other TecTech machines.

{green:{bold:Computation}}
Coil tier and circuit number each account for half the increase. Raising either increases output.
Cupronickel counts as 1 K and Eternal as {green:{var:maxTemperature} K}, with even steps in between.
Place a programmable circuit in the controller's bottom-right slot and {green:set its number to {var:minCircuit}–{var:maxCircuit}}.
{white:C = {var:minCw} + ({var:maxCw} − {var:minCw}) × (T / {var:maxTemperature} + S / {var:maxCircuit}) / 2}
T is the effective coil temperature in K and S is the programmed circuit number. Round C down to a whole CW/t.
{green:1 CW/t = {var:computationPerCw} GTNH computation/t}

{gold:{bold:Wireless power}}
Draws EU from the controller owner's wireless energy network.
{white:log10(E) = A / C + B}, where A ≈ {var:energyCoefficient} and B ≈ {var:energyIntercept}. Round E up to a whole EU/t.
The curve starts at {var:minEnergy} EU/t for {var:minCw} CW/t and reaches {yellow:10^{var:maxEnergyExponent} EU/t} at full output.
Even Cupronickel coils with circuit number {var:minCircuit} need about {yellow:{var:lowestSettingEnergy} EU/t}.

{aqua:{bold:Coolant}}
Feed Gelid Cryotheum into a fluid input hatch. It uses {aqua:1 L/t per {var:cwPerLiter} CW/t}. {red:Output stops if coolant or EU runs short.}

{light_purple:{bold:Sending computation}}
{light_purple:Wired}  Paint both optical connectors and the data pipes the same color.
{light_purple:Wireless}  Install a Cloud Computation Server Hatch. Set the request in a Cloud Computation Client Hatch on the same team.
