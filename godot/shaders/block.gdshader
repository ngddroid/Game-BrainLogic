// Gem-block material (docs/MASTER_SCRIPT.md §6): rounded SDF block with bevel, rim, gloss, specular sweep,
// skin patterns, an armoured sealed face with a symmetric lock emblem, outer glow and a soft drop shadow.
// The ColorRect is larger than the block by `margin` on every side so the glow and shadow have room.
shader_type canvas_item;

uniform vec2 rect_size = vec2(240.0);
uniform float margin = 0.12;
uniform float radius = 0.24;
uniform int skin = 0;
uniform vec4 base_a : source_color = vec4(0.10, 0.75, 1.0, 1.0);
uniform vec4 base_b : source_color = vec4(0.45, 0.12, 0.95, 1.0);
uniform vec4 rim : source_color = vec4(0.7, 1.0, 1.0, 1.0);
uniform vec4 glow_color : source_color = vec4(0.2, 0.9, 1.0, 1.0);
uniform float glow = 0.35;
uniform float sealed = 0.0;
uniform float flash = 0.0;
uniform vec4 flash_color : source_color = vec4(1.0);
uniform float press = 0.0;
uniform float lit = 0.0;
uniform float t = 0.0;
uniform float seed = 0.0;
uniform int pattern = -1;
uniform vec4 tint : source_color = vec4(1.0);
uniform float use_tint = 0.0;
uniform float frost = 0.0;
uniform float danger = 0.0;
uniform float quality = 1.0;

float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p) {
	vec2 i = floor(p); vec2 f = fract(p); vec2 u = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);
}
float fbm(vec2 p) { float v = 0.0; float a = 0.5; for (int i = 0; i < 3; i++) { v += a * noise(p); p *= 2.1; a *= 0.5; } return v; }
float sdRound(vec2 p, vec2 b, float r) { vec2 q = abs(p) - b + r; return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r; }
// Chamfered (cut-corner) rectangle for the Tactical tile.
float sdChamfer(vec2 p, vec2 b, float c) {
	vec2 q = abs(p);
	return max(max(q.x - b.x, q.y - b.y), (q.x + q.y - (b.x + b.y - c)) * 0.7071);
}
// One L-shaped corner bracket whose corner sits at c (pointing into the tile).
float bracket_arm(vec2 p, vec2 c, float len, float th) {
	float h = step(abs(p.y - c.y), th) * step(c.x, p.x) * step(p.x, c.x + len);
	float v = step(abs(p.x - c.x), th) * step(c.y, p.y) * step(p.y, c.y + len);
	return max(h, v);
}
vec3 hue(float h) { return clamp(abs(mod(h * 6.0 + vec3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0); }

vec3 skin_face(vec2 q, vec3 base) {
	// q: -1..1 inside the block
	float tt = t + seed * 7.0;
	if (skin == 0) { // Neon Glass: glowing core
		base += glow_color.rgb * exp(-dot(q, q) * 2.2) * 0.35;
	} else if (skin == 1) { // Frost Crystal: facets
		vec2 g = floor((q + 2.0) * 2.2); float h = hash(g + seed);
		base = mix(base, vec3(0.85, 0.97, 1.0), h * 0.35);
		base += step(0.97, hash(floor((q + 2.0) * 9.0) + floor(tt * 2.0))) * 0.6;
	} else if (skin == 2) { // Molten Core: rock with lava cracks
		float c = 1.0 - abs(fbm(q * 2.5 + vec2(0.0, tt * 0.2)) * 2.0 - 1.0);
		base = mix(vec3(0.12, 0.06, 0.05), base, 0.2) + vec3(1.0, 0.45, 0.1) * pow(c, 6.0) * 1.6;
	} else if (skin == 3) { // Royal Gold: brushed metal bands, ruby heart
		float band = 0.5 + 0.5 * sin(q.y * 14.0 + q.x * 3.0);
		base = mix(vec3(0.55, 0.36, 0.08), vec3(1.0, 0.86, 0.42), band * 0.7 + 0.3 * (1.0 - q.y) * 0.5);
		base = mix(base, vec3(0.9, 0.05, 0.25), smoothstep(0.32, 0.28, length(q)) * 0.55);
	} else if (skin == 4) { // Hologram: shifting rainbow
		base = mix(base, hue(fract(q.x * 0.3 + q.y * 0.4 + tt * 0.15)), 0.7) + 0.1 * sin(q.y * 40.0 + tt * 6.0);
	} else if (skin == 5) { // Circuit: traces with travelling pulses
		vec2 g = abs(fract(q * 3.0 + 0.5) - 0.5);
		float tr = smoothstep(0.06, 0.02, min(g.x, g.y)) * step(0.5, hash(floor(q * 3.0 + 0.5) + seed));
		float pulse = smoothstep(0.85, 1.0, fract(q.x * 0.5 + q.y * 0.5 - tt * 0.5));
		base = base * 0.6 + glow_color.rgb * tr * (0.35 + pulse);
	} else if (skin == 6) { // Candy Gel: stripes and jelly
		base = mix(base, vec3(1.0), step(0.5, fract((q.x + q.y) * 3.0)) * 0.18);
	} else if (skin == 7) { // Obsidian: violet veins
		float v = 1.0 - abs(fbm(q * 3.0 + seed) * 2.0 - 1.0);
		base = vec3(0.05, 0.04, 0.08) + vec3(0.55, 0.25, 1.0) * pow(v, 8.0) * 1.3;
	} else if (skin == 8) { // Aurora: flowing bands
		float b = sin(q.y * 5.0 + sin(q.x * 3.0 + tt * 0.8) * 1.5 + tt);
		base = mix(vec3(0.05, 0.15, 0.25), mix(vec3(0.2, 1.0, 0.7), vec3(0.7, 0.3, 1.0), 0.5 + 0.5 * b), 0.65 + 0.2 * b);
	} else if (skin == 9) { // Galaxy: nebula and stars
		float n = fbm(q * 2.0 + vec2(tt * 0.05, seed));
		base = mix(vec3(0.03, 0.02, 0.1), mix(vec3(0.5, 0.2, 0.9), vec3(0.1, 0.7, 1.0), n), n * 0.9);
		vec2 g = floor((q + 2.0) * 10.0);
		base += step(0.95, hash(g + seed)) * (0.6 + 0.4 * sin(tt * 3.0 + hash(g) * 20.0));
	}
	return base;
}

float pattern_mask(vec2 q) {
	if (pattern < 0) return 0.0;
	vec2 g = q * 3.2;
	if (pattern == 0) return smoothstep(0.24, 0.18, length(fract(g) - 0.5));                         // dots
	if (pattern == 1) return step(0.5, fract((q.x + q.y) * 3.0));                                      // stripes
	if (pattern == 2) return step(0.5, fract(length(q) * 4.0));                                         // rings
	if (pattern == 3) return smoothstep(0.1, 0.0, abs(fract(q.y * 3.0 + abs(fract(q.x * 3.0) - 0.5)) - 0.5)); // zigzag
	if (pattern == 4) { vec2 f = abs(fract(g) - 0.5); return step(0.4, max(f.x, f.y)); }               // grid
	if (pattern == 5) return smoothstep(0.12, 0.0, abs(fract(q.y * 3.0 + sin(q.x * 6.0) * 0.15) - 0.5)); // waves
	if (pattern == 6) { vec2 f = abs(fract(g) - 0.5); return step(f.x + f.y, 0.25); }                  // diamonds
	vec2 f = abs(fract(g) - 0.5); return step(min(f.x, f.y), 0.07) * step(max(f.x, f.y), 0.3);        // plus
}

vec3 sealed_face(vec2 q, float d, vec2 half) {
	// HUD sealed plate in the skin's own colours: dark tinted glass, scanlines, inner edge glow and two corner
	// brackets (the "?" is a label drawn on top by block.gd). Cheap: no noise.
	vec2 p = q * half;
	vec3 acc = glow_color.rgb;
	vec3 c = mix(vec3(0.05, 0.08, 0.13), vec3(0.02, 0.035, 0.065), q.y * 0.5 + 0.5);
	c = mix(c, mix(base_a.rgb, base_b.rgb, 0.6) * 0.32, 0.3);
	c += acc * 0.03 * step(0.5, fract((q.y + 1.0) * 26.0));
	c += acc * (1.0 - smoothstep(0.0, half.x * 0.22, -d)) * 0.16;
	float inset = half.x * 0.14, len = half.x * 0.3, th = max(1.4, half.x * 0.022);
	float br = max(bracket_arm(p, -half + inset, len, th), bracket_arm(-p, -half + inset, len, th));
	c = mix(c, acc * 1.1, br * 0.8);
	return c;
}

vec4 tactical(vec2 p, vec2 half) {
	// Flat HUD tile: dark glass, scanlines, a thin accent stroke and two corner brackets. Cheap on small GPUs.
	vec3 acc = glow_color.rgb;
	float ch = half.x * 0.22;
	float d = sdChamfer(p, half, ch);
	vec2 q = p / half;
	float aa = clamp(0.5 - d, 0.0, 1.0);
	float g = glow * (0.6 + lit * 2.2) * exp(-max(d, 0.0) / (half.x * 0.07));
	vec4 outside = vec4(acc, clamp(g * 0.8, 0.0, 1.0));
	vec3 c = mix(vec3(0.045, 0.085, 0.13), vec3(0.02, 0.04, 0.07), q.y * 0.5 + 0.5);
	c = mix(c, c * 0.65, sealed);
	c += acc * 0.03 * step(0.5, fract((q.y + 1.0) * 26.0));
	float inner = -d;
	c += acc * (1.0 - smoothstep(0.0, half.x * 0.22, inner)) * (0.10 + lit * 0.3);
	c = mix(c, acc * 0.42 + vec3(0.02, 0.05, 0.08), lit * 0.55);
	float stroke = 1.0 - smoothstep(1.2, 2.6, inner);
	c = mix(c, acc, stroke * (0.55 + lit * 0.45) * (1.0 - sealed * 0.35));
	float inset = half.x * 0.12, len = half.x * 0.3, th = max(1.4, half.x * 0.022);
	float br = max(bracket_arm(p, -half + inset, len, th), bracket_arm(-p, -half + inset, len, th));
	c = mix(c, acc * 1.15, br * (0.85 - sealed * 0.35));
	c = mix(c, c * vec3(1.4, 0.45, 0.45), danger * 0.6);
	c = mix(c, vec3(0.8, 0.95, 1.0), frost * 0.3);
	c *= 1.0 - press * 0.2;
	c = mix(c, flash_color.rgb, flash);
	return mix(outside, vec4(c, 0.96), aa);
}

void fragment() {
	vec2 p = (UV - 0.5) * rect_size;
	vec2 half = rect_size * (0.5 - margin);
	if (skin == 10) { COLOR = tactical(p, half); } else {
	float rr = radius * 2.0 * half.x * 0.5;
	float d = sdRound(p, half, rr);
	vec2 q = p / half;

	// Outside: drop shadow and outer glow.
	float sd = sdRound(p - vec2(0.0, half.y * 0.10), half, rr);
	float shadow = (1.0 - smoothstep(0.0, half.x * 0.22, sd)) * 0.45;
	float g = glow * (1.0 + lit * 2.5) * exp(-max(d, 0.0) / (half.x * 0.11));
	vec4 outside = vec4(glow_color.rgb, clamp(g, 0.0, 1.0));
	outside = mix(vec4(0.0, 0.0, 0.0, shadow), outside, clamp(g * 1.8, 0.0, 1.0));

	// Face.
	vec3 base = mix(base_a.rgb, base_b.rgb, clamp(q.y * 0.5 + 0.5 + q.x * 0.15, 0.0, 1.0));
	base = mix(base, tint.rgb * mix(1.15, 0.8, q.y * 0.5 + 0.5), use_tint);
	// Sealed blocks (most of a vault) skip the skin work entirely.
	vec3 face;
	if (sealed > 0.999) {
		face = sealed_face(q, d, half);
	} else {
		face = skin_face(q, base);
		if (use_tint > 0.0) face += vec3(1.0) * pattern_mask(q) * 0.22 * use_tint;
		face = mix(face, sealed_face(q, d, half), sealed);
	}

	// Bevel lighting from the top-left, rim line, gloss and a periodic specular sweep.
	float inner = -d;
	float bw = half.x * 0.14;
	vec2 n = normalize(vec2(dFdx(d), dFdy(d)) + 1e-5);
	float bevel = 1.0 - smoothstep(0.0, bw, inner);
	float light = dot(n, normalize(vec2(-0.6, -0.8)));
	face += bevel * light * 0.32;
	face -= bevel * max(0.0, -light) * 0.12;
	face += rim.rgb * smoothstep(3.0, 0.5, abs(inner - 2.5)) * 0.55;
	float gloss = smoothstep(0.55, 0.0, length((q - vec2(-0.15, -0.62)) * vec2(0.75, 2.2)));
	face += gloss * 0.22 * (1.0 - sealed * 0.8);
	float sweep_pos = mod(t * 0.33 + seed * 3.0, 4.5) - 2.0;
	face += exp(-pow((q.x + q.y) * 0.7 - sweep_pos, 2.0) * 22.0) * 0.28 * quality;

	// States.
	face += glow_color.rgb * lit * (0.45 + 0.25 * exp(-dot(q, q) * 1.5));
	face = mix(face, vec3(0.75, 0.92, 1.0), frost * 0.35);
	face = mix(face, face * vec3(1.4, 0.4, 0.4), danger * 0.6);
	face *= 1.0 - press * 0.22;
	face = mix(face, flash_color.rgb, flash);

	float aa = clamp(0.5 - d, 0.0, 1.0);
	COLOR = mix(outside, vec4(face, 1.0), aa);
	}
}
