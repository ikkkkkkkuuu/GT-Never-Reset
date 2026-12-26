# Multiblock projector

Adapted from GTNotLeisure/GT-Not-Leisure PR #712 by LineBroke, commit
177e10bc58598bfec93c22049b93289b352ad69a. Includes the item texture,
translations, projection, simulation and UI. Adaptations cover registration,
event dispatch, network integration, available machine types and the GTNRLib API.
https://github.com/GTNotLeisure/GT-Not-Leisure/pull/712

License text is in GTNL-LICENSE.txt.

Updated the projector screens, hatch probing and energy hatch selection to commit
be2ede1c7524b0937e21d9cb3ab687814c773dd1, and adapted the wireless list scrollbar
to the shared GTNRLib widget.

## Further GTNR development

The existing port above remains the starting point for the projector. The feature
comparison for the next round of development used the behavior and source at
GT-Not-Leisure revision `58ce6d8e06e15d75102962f690a014bf4d469136`. This was
source-informed development. Existing attributions and license obligations remain
in effect.

GTNR extended its engineering tab and per-copy array design, shared the local
blueprint survey with the server, and added a footprint comparison for controller
alignment. The ME implementation tracks individual deliveries with AE2 crafting
links and transfers received materials to GTNR's existing construction escrow.
The light scheduler uses snapshots for background work and commits updates
through Minecraft on the server thread. This round imports no new animation
styles, sounds or art from the reference project.
