# Beyond the Stars stellar shader

The Arcane Star Chart's stellar effect is based on the Sol photosphere and corona from GTNH: Beyond the Stars by V3rySp3d (MIT License).

- [Upstream revision `3c6e1d49e2b9d3d46a6336cdcd561f67daa536b5`](https://github.com/v3rysp3d/GTNH-Beyond-the-Stars/tree/3c6e1d49e2b9d3d46a6336cdcd561f67daa536b5)
- [Upstream stellar shader files](https://github.com/v3rysp3d/GTNH-Beyond-the-Stars/tree/3c6e1d49e2b9d3d46a6336cdcd561f67daa536b5/src/main/resources/assets/beyondthestars/shaders/star)

The local shaders adapt the 3D cellular convection from `star/lib.glsl`, the surface and limb shading from `star/surface.glsl`, and the glare and streamers from `star/halo.glsl`. They use the Arcane Star Chart's own sphere and corona mesh, a fixed gold palette, and procedural streamer modulation.
