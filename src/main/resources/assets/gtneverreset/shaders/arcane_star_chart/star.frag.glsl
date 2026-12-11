#version 120

uniform int halo;
uniform float radius;
uniform float coronaRadiusRatio;
uniform float seconds;

varying vec3 localDirection;
varying vec3 viewPosition;
varying vec3 starCenter;
varying vec3 spinAxis;

vec3 cellHash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

// Nearest two feature points and the closest cell's ID. The points drift as the surface boils.
vec3 convectionCells(vec3 position, float phase) {
    vec3 lattice = floor(position);
    vec3 fraction = fract(position);
    vec3 offset = step(0.5, fraction) - 1.0;
    float nearest = 8.0;
    float second = 8.0;
    float cellId = 0.0;
    for (int i = 0; i < 8; i++) {
        vec3 cell = offset + vec3(float(i - 2 * (i / 2)), float(i / 2 - 2 * (i / 4)), float(i / 4));
        vec3 hash = cellHash(lattice + cell);
        vec3 drift = sin(phase * (vec3(0.7, 0.6, 0.8) + hash) + hash.yzx * 6.2831853);
        vec3 delta = cell + 0.5 + 0.608 * (hash - 0.5) + 0.12 * drift - fraction;
        float distanceSquared = dot(delta, delta);
        if (distanceSquared < nearest) {
            second = nearest;
            nearest = distanceSquared;
            cellId = hash.x;
        } else if (distanceSquared < second) {
            second = distanceSquared;
        }
    }
    return vec3(sqrt(nearest), sqrt(second), cellId);
}

vec3 photosphere(vec3 ray) {
    vec3 surface = normalize(localDirection);
    float rotation = seconds * 0.018;
    float c = cos(rotation);
    float s = sin(rotation);
    vec3 turned = vec3(c * surface.x + s * surface.z, surface.y, c * surface.z - s * surface.x);
    float granuleFrequency = 34.0;
    float footprint = length(fwidth(turned)) * granuleFrequency;
    float fade = 1.0 - smoothstep(0.35, 1.0, footprint);
    float phase = seconds * 0.35;
    float granulation = 1.0;
    if (fade > 0.0) {
        vec3 cell = convectionCells(turned * granuleFrequency, phase);
        float lane = smoothstep(0.0, 0.29, cell.y - cell.x);
        float body = 1.0 - 0.65 * cell.x * cell.x;
        float flicker = 0.92 + 0.12 * sin(phase * 0.6 + cell.z * 29.0);
        granulation = mix(0.94, mix(0.56, 1.08, lane) * body * flicker, fade * 0.84);
    }

    float facing = max(dot(normalize(viewPosition - starCenter), -ray), 0.0);
    float edge = 1.0 - facing;
    float limb = 1.0 - 0.32 * edge - 0.15 * edge * edge;
    float mottling = 0.97 + 0.05 * sin(13.0 * turned.x + 5.0 * turned.z) * cos(15.0 * turned.y);
    vec3 warm = vec3(1.0, 0.66, 0.29);
    vec3 hot = vec3(1.0, 0.91, 0.62);
    float heat = clamp(0.3 + 0.35 * facing + 0.4 * granulation, 0.0, 1.0);
    return mix(warm, hot, heat) * granulation * limb * mottling * 1.18;
}

vec4 corona(vec3 ray) {
    float distanceAlongRay = dot(starCenter, ray);
    vec3 impact = distanceAlongRay * ray - starCenter;
    float relativeDistance = length(impact) / radius;
    if (distanceAlongRay <= 0.0 || relativeDistance < 0.965 || relativeDistance >= coronaRadiusRatio) discard;

    vec3 direction = normalize(impact);
    vec3 up = spinAxis - ray * dot(spinAxis, ray);
    up = dot(up, up) > 0.0001 ? normalize(up) : normalize(cross(ray, vec3(1.0, 0.0, 0.0)));
    float latitude = dot(direction, up);
    float angle = atan(dot(direction, cross(ray, up)), latitude);
    float over = max(relativeDistance - 1.0, 0.0);
    float glare = 0.75 * exp(-over / 0.19) + 0.25 / (1.0 + 12.0 * over * over);
    glare *= 0.22 * smoothstep(0.965, 1.01, relativeDistance);

    // Layer radial streamers over the glare, favouring the star's equator.
    float rays = 0.56
        + 0.25 * cos(11.0 * angle + 1.6 * sin(3.0 * angle + seconds * 0.025) + 2.0 * over)
        + 0.16 * cos(19.0 * angle - over * 4.2 - seconds * 0.04)
        + 0.09 * cos(37.0 * angle + over * 5.7);
    float equator = 0.45 + 0.55 * (1.0 - latitude * latitude);
    float streamers = 0.47 * rays * equator * exp(-over * 3.8) * smoothstep(0.98, 1.06, relativeDistance);
    float fade = 1.0 - smoothstep(1.18, coronaRadiusRatio, relativeDistance);
    float intensity = (glare + streamers) * fade;
    return vec4(vec3(1.0, 0.72, 0.32) * intensity, intensity);
}

void main() {
    vec3 ray = normalize(viewPosition);
    if (halo == 0) {
        gl_FragColor = vec4(photosphere(ray), 1.0);
    } else {
        gl_FragColor = corona(ray);
    }
}
