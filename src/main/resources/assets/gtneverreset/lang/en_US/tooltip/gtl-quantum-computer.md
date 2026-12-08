Supplies computation to TecTech Research Stations and other TecTech machines

{green:{bold:Computation}}
Coil temperature (from {green:{var:minTemperature} K} Cupronickel to {green:{var:maxTemperature} K} Eternal) and circuit number each contribute half of the output
Place a programmed circuit in the controller's bottom-right slot and {green:set its number to {var:minCircuit}–{var:maxCircuit}}
Minimum setup (Cupronickel + circuit {var:minCircuit}) produces {green:{var:lowestSettingCw} CW/t}; maximum setup (Eternal + circuit {var:maxCircuit}) produces {green:{var:maxCw} CW/t}
{green:1 CW/t = {var:computationPerCw} GTNH computation/t}

{gold:{bold:Wireless power}}
Draws EU directly from the controller owner's wireless energy network; power usage scales exponentially with computation
Minimum setup draws {yellow:{var:lowestSettingEnergy} EU/t}; maximum setup draws {yellow:{var:maxEnergy} EU/t}

{aqua:{bold:Coolant}}
Consumes Gelid Cryotheum from a fluid input hatch at {aqua:1 L/t per {var:cwPerLiter} CW/t}. {red:Output stops if power or coolant runs out}

{light_purple:{bold:Sending computation}}
{light_purple:Wired}  Paint both optical connectors and the data pipes the same color
{light_purple:Wireless}  Install a Cloud Computation Server Hatch, and set the request in a same-team Cloud Computation Client Hatch
