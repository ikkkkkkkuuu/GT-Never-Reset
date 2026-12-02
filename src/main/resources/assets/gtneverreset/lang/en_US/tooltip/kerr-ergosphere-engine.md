Holds a black hole for the {white:Kerr modules} built into its arcs.
Runs no recipes itself. Everything else is in the GUI.
{hr}
Open: a {white:Black Hole Seed} in a bolt bus; the hole starts at {white:{var:openMass}}.
Close: a {white:Black Hole Collapser}; below {white:{var:massFloor}} it evaporates.
Hawking radiation bleeds mass; the governor fires bolts
from the bolt buses to hold your setpoint.
Setpoint: {white:{var:t1Range}} at Kerr T1, up to {white:{var:t2Max}} at Kerr T2.
Containment: {var:containment} ({var:amperage}) while open.
{red:Without power the governor stops and the hole shrinks.}
{hr}
Module bonus: {gold:{var:parallelFactor} x tier x floor(sqrt(M))} parallels
and {green:x1 to x{var:maxSpeed}} speed; a smaller hole runs faster.
Kerr T2: right-click with a {white:Kerr Density Upgrade}. {dark_red:Irreversible.}
{hr}
Automation: bolts, Seeds and Collapsers go into the bolt buses.
{dark_gray:Optional, later: Directive Hatches for redstone, a GRB Receptor}
{dark_gray:Port for a quasar link. A Kerr needs neither to run.}
{red:Chunk-load the whole footprint.}
