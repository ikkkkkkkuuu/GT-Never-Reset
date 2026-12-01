Simulates other dimensions to extract their materials.
{gold:{hr}}
Place a {blue:dimensional display block} in the controller or an input bus to select its Eye of Harmony recipe.
With multiple blocks present, free threads take turns trying their recipes.
All {blue:spacetime compression fields} must match in tier. Their tier determines which dimensional recipes can run.
{blue:Time dilation} and {blue:stabilisation} fields must use the highest tier and only serve as structural components.
Success is guaranteed at {green:100%}. Each parallel produces all the items and fluids shown in NEI.
{gold:{hr}}
Mark {blue:hydrogen} and {blue:helium} in an {blue:ME input hatch} to draw them from ME storage when a thread starts.
Each thread starts as many parallels as the available fuel and startup energy allow.
{green:Hydrogen or helium per thread}{color_formula: = single recipe amount × running parallels}
{gold:{hr}}
{yellow:Startup energy is paid upfront from the owner's wireless network}
Set the {color_name:programmed circuit} in the input bus to overclock level {green:OC} (0–{var:maxOverclocks}).
{green:Recipe time}{color_formula: = max(1 tick, floor(base time / {var:overclockFactor}^OC))}
{green:Startup {EU} per thread}{color_formula: = base {EU} per recipe × {var:overclockFactor}^OC × running parallels}
{green:This machine does not output {EU}.}
