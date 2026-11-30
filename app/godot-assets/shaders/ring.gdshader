// Timer ring (mode 0: arc that empties clockwise) and shockwave ring (mode 1: full ring that fades).
shader_type canvas_item;
render_mode blend_add;

uniform float progress = 1.0;
uniform float radius = 0.42;
uniform float thickness = 0.05;
uniform vec4 color : source_color = vec4(0.2, 0.9, 1.0, 1.0);
uniform vec4 low_color : source_color = vec4(1.0, 0.3, 0.35, 1.0);
uniform float alpha = 1.0;
uniform int mode = 0;

void fragment() {
	vec2 q = UV - 0.5;
	float r = length(q);
	float ring = smoothstep(thickness, thickness * 0.4, abs(r - radius));
	float halo = exp(-abs(r - radius) / (thickness * 1.6)) * 0.55;
	vec3 c = color.rgb;
	float a = 0.0;
	if (mode == 0) {
		float ang = fract(atan(q.x, -q.y) / 6.28318 + 1.0);
		float on = step(ang, progress);
		c = mix(low_color.rgb, color.rgb, smoothstep(0.15, 0.45, progress));
		float head = exp(-abs(ang - progress) * 60.0) * step(0.01, progress);
		a = (ring + halo) * on + ring * 0.12 + head * ring * 1.5;
	} else {
		a = ring + halo;
	}
	COLOR = vec4(c * a * alpha, 1.0);
}
