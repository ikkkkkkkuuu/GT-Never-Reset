{gold:A powerhouse for automated crop breeding!}
Insert an analyzed seed to consume it and archive its species and stats
Once a target is selected, the machine breeds archived parents step by step to keep producing target seeds
Each successful attempt outputs 1 seed; new species are archived at 1/1/1, and later outputs use the archived stats
If the target is already archived, Breeding mode directly duplicates it with its archived stats—no parents, substrate, or catalyst needed
Substrate requirements are disabled by default (can be enabled in config)
When enabled, requirements with a vanilla block option are satisfied automatically; place other substrates in an {white:input bus} ({green:not consumed})

Breeding spans 5 tiers ({yellow:HV} / {dark_gray:EV} / {blue:IV} / {light_purple:LuV} / {aqua:ZPM}); check the required voltage in the seed tooltip
Tier 1 takes {white:{var:firstSeconds}s} and doubles per tier; supplying higher voltage performs standard overclocks
Starting from 1 parallel at {yellow:HV}, the parallel limit doubles every {gold:two voltage tiers}
Base power is {white:{var:baseEu} EU/t} per parallel, consuming {white:{var:fertilizer} L Enriched Fertilizer} on start; unarchived species also require their recipe catalyst
Base success rates for tiers 1–5 are 100% / 80% / 60% / 40% / 20%; each parallel rolls independently, and failed attempts still consume fertilizer and catalyst

Switch to Stat Washing mode at the bottom right of the Run tab and select an archived crop
Stat washing uses {white:{var:baseEu} EU/t} and raises one stat below 31 by 1 every {white:{var:washSeconds}s}, stopping once all three reach 31
