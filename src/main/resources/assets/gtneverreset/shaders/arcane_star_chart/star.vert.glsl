#version 120

uniform int halo;
uniform float radius;
uniform float coronaRadiusRatio;

varying vec3 localDirection;
varying vec3 viewPosition;
varying vec3 starCenter;
varying vec3 spinAxis;

void main() {
    starCenter = gl_ModelViewMatrix[3].xyz;
    spinAxis = normalize(gl_ModelViewMatrix[1].xyz);
    localDirection = gl_Vertex.xyz;
    if (halo == 0) {
        viewPosition = (gl_ModelViewMatrix * vec4(localDirection * radius, 1.0)).xyz;
    } else {
        float distanceToStar = length(starCenter);
        vec3 forward = distanceToStar > 0.001 ? starCenter / distanceToStar : vec3(0.0, 0.0, -1.0);
        vec3 referenceUp = abs(forward.y) < 0.98 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
        vec3 right = normalize(cross(forward, referenceUp));
        vec3 up = cross(right, forward);

        // Project the corona onto a plane between the eye and the photosphere.
        float planeDistance = max(0.25, distanceToStar - radius);
        float reach = radius * coronaRadiusRatio;
        float projectionDistance = sqrt(max(distanceToStar * distanceToStar - reach * reach, 0.0));
        float halfWidth = planeDistance * reach / max(projectionDistance, reach * 0.32);
        viewPosition = forward * planeDistance + halfWidth * (right * gl_Vertex.x + up * gl_Vertex.y);
    }
    gl_Position = gl_ProjectionMatrix * vec4(viewPosition, 1.0);
}
