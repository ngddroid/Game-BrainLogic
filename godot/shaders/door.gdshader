// Vault door cinematic for a cleared level: counter-rotating rings, retracting bolts, then the door splits
// open over a blast of light. Driven by `ring`, `bolts`, `open` and `light` from vault_door.gd.
shader_type canvas_item;

uniform float aspect = 0.45;
uniform float ring = 0.0;
uniform float bolts = 1.0;
uniform float open = 0.0;
uniform float light = 0.0;
uniform float dim = 0.0;
uniform float t = 0.0;
uniform vec4 accent : source_color = vec4(0.13, 0.89, 0.94, 1.0);
uniform vec4 glow : source_color = vec4(1.0, 0.8, 0.3, 1.0);

float hash(float x) { return fract(sin(x * 91.3) * 43758.5453); }

vec4 door(vec2 p) {
	float r = length(p);
	float a = atan(p.y, p.x);
	float R = 0.40;
	if (r > R) return vec4(0.0);
	vec3 metal = mix(vec3(0.36, 0.38, 0.48), vec3(0.08, 0.09, 0.14), (p.y / R) * 0.5 + 0.5);
	metal = mix(metal, metal * vec3(0.9, 0.95, 1.15), 0.5);
	metal += 0.035 * sin(a * 90.0) * (1.0 - r / R);
	metal += accent.rgb * 0.06 * (1.0 - smoothstep(0.0, R, r));
	// Engraved concentric grooves and a soft top highlight.
	metal *= 1.0 - 0.25 * smoothstep(0.004, 0.0, abs(fract(r * 28.0) - 0.5) - 0.46);
	metal += vec3(0.25) * smoothstep(0.38, 0.0, length(p - vec2(-0.12, -0.2)));
	// Outer frame ring with rivets.
	float frame = smoothstep(0.012, 0.0, abs(r - 0.385)) + smoothstep(0.006, 0.0, abs(r - 0.355));
	float rivet = step(0.82, fract(a / 6.28318 * 24.0)) * smoothstep(0.012, 0.0, abs(r - 0.37));
	// Middle ring: segmented, turning one way.
	float a1 = a + ring * 3.14159;
	float seg = step(0.12, fract(a1 / 6.28318 * 12.0)) * step(abs(r - 0.29), 0.035);
	float seg_edge = smoothstep(0.004, 0.0, abs(abs(r - 0.29) - 0.035));
	// Inner ring: notched, turning the other way.
	float a2 = a - ring * 4.71;
	float notch = step(0.75, fract(a2 / 6.28318 * 6.0)) * step(abs(r - 0.19), 0.025);
	float inner_edge = smoothstep(0.004, 0.0, abs(abs(r - 0.19) - 0.025));
	// Spokes/bolts from the hub: they retract as `bolts` falls.
	float spokes = 0.0;
	for (int i = 0; i < 6; i++) {
		float ang = float(i) * 1.0472 + ring * 1.2;
		vec2 dir = vec2(cos(ang), sin(ang));
		float along = dot(p, dir);
		float across = abs(dot(p, vec2(-dir.y, dir.x)));
		spokes += step(across, 0.014) * step(0.07, along) * step(along, 0.07 + 0.25 * bolts);
	}
	float hub = smoothstep(0.075, 0.07, r);
	vec3 col = metal;
	col = mix(col, metal * 1.35, seg);
	col = mix(col, metal * 0.7, notch);
	col = mix(col, vec3(0.75, 0.78, 0.86), clamp(spokes, 0.0, 1.0));
	col = mix(col, vec3(0.55, 0.58, 0.68), hub);
	col += accent.rgb * (frame * 0.9 + seg_edge * 0.8 + inner_edge * 0.7 + rivet * 0.6);
	col += accent.rgb * smoothstep(0.03, 0.0, r) * (0.6 + 0.4 * sin(t * 5.0));
	col += glow.rgb * light * 0.4 * (1.0 - r / R);
	float aa = smoothstep(R, R - 0.004, r);
	return vec4(col, aa);
}

void fragment() {
	vec2 uv = UV;
	// Width-normalised coordinates: the door is 80% of the screen width wide on any phone.
	vec2 p = vec2(uv.x - 0.5, (uv.y - 0.44) / aspect);
	vec4 bg = vec4(0.0, 0.0, 0.0, dim * 0.65);
	// Light behind the door.
	float r = length(p);
	float ang = atan(p.y, p.x);
	float rays = pow(max(0.0, sin(ang * 14.0 + t * 0.6) * 0.5 + 0.5), 6.0);
	vec3 lc = glow.rgb * (exp(-r * 4.0) * 1.6 + rays * exp(-r * 2.0) * 0.8) * light;
	bg.rgb += lc;
	bg.a = max(bg.a, clamp(length(lc), 0.0, 1.0) * 0.9);
	// The two halves slide apart.
	float shift = open * 0.55;
	vec4 left = door(p + vec2(shift, 0.0));
	vec4 right = door(p - vec2(shift, 0.0));
	vec4 d = (p.x + shift < 0.0 || open <= 0.0) ? left : vec4(0.0);
	if (open > 0.0 && p.x - shift >= 0.0) d = right;
	if (open <= 0.0) d = door(p);
	// Seam glow while opening.
	float seam = exp(-abs(p.x) * 120.0) * light * step(abs(p.y), 0.4) * (1.0 - open);
	vec4 c = mix(bg, vec4(d.rgb, 1.0), d.a);
	c.rgb += glow.rgb * seam;
	c.a = max(c.a, seam);
	COLOR = c;
}
