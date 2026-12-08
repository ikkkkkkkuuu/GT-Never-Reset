{gold:Automatically breeds bees — no more manual beekeeping}
Select a target species in the controller GUI; the machine automatically breeds archived bees along the mutation chain to unlock it
Base success chance matches the species' native mutation rate
Insert a princess, queen, or drone to archive that species in the seed bank; the bee stays in the input bus
Bee foundations are disabled by default; when enabled in config, place the required foundation in an {white:input bus} ({green:not consumed})
Species span seven voltage tiers from HV to UHV; check each species' required tier in the GUI

Each breeding attempt takes {white:{var:attemptSeconds}s} and uses {white:{var:baseEu} EU/t} per parallel
Higher voltage performs standard overclocks; consuming 2 Royal Jelly per parallel grants one extra standard overclock
Glass counts from {yellow:HV} upward: each tier {red:doubles} power usage and adds {gold:+{var:glassChance}%} success chance
Breeding requires the route's princess (or queen) and drone; missing parents are replenished from the seed bank, and intermediate species are kept for later steps
On success, the female has a {var:femaleRetentionChance}% chance to be kept and the drone has a {var:droneConsumptionChance}% chance to be consumed; both are kept on failure
Auto mode breeds toward the target and outputs princesses once archived; Drone and Princess modes export the archived target directly
Parent replenishment and exports take a fixed {white:{var:seedSeconds}s} per bee at that species' voltage tier, with no overclocking or parallels
All output bees have pure maxed traits while retaining their species' native special effect
Parameter module changes apply from the next cycle; the parallel multiplier scales voltage-based parallels, and overclock settings also affect the Royal Jelly overclock
