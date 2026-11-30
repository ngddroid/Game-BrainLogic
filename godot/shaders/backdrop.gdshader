// Animated realm backdrops (docs/MASTER_SCRIPT.md §6). One shader, ten looks picked by `style`.
// Rendered into a half-resolution SubViewport, then stretched, so it stays cheap on single-core GPUs.
shader_type canvas_item;

uniform int style = 0;
uniform vec4 c_top : source_color = vec4(0.04, 0.06, 0.2, 1.0);
uniform vec4 c_bottom : source_color = vec4(0.1, 0.04, 0.24, 1.0);
uniform vec4 c_accent : source_color = vec4(0.13, 0.89, 0.94, 1.0);
uniform vec4 c_glow : source_color = vec4(1.0, 0.24, 0.67, 1.0);
uniform float t = 0.0;
uniform float aspect = 0.45;
uniform float intensity = 1.0;
uniform float scroll = 0.0;
uniform float pulse = 0.0;
uniform float danger = 0.0;
uniform float overdrive = 0.0;
// 0..1: HUD rings drawn over a realm scene (gameplay), so every screen shares the same tactical look.
uniform float hud_overlay = 0.0;

float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
vec2 hash2(vec2 p) { return vec2(hash(p), hash(p + 17.13)); }
float noise(vec2 p) {
	vec2 i = floor(p); vec2 f = fract(p);
	vec2 u = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);
}
float fbm(vec2 p) {
	float v = 0.0; float a = 0.5;
	for (int i = 0; i < 3; i++) { v += a * noise(p); p = p * 2.03 + vec2(1.7, 9.2); a *= 0.5; }
	return v;
}
// Distance to the nearest Voronoi edge (x) and the cell id hash (y).
vec2 voronoi(vec2 p) {
	vec2 n = floor(p); vec2 f = fract(p);
	float d1 = 8.0; float d2 = 8.0; float id = 0.0;
	for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
		vec2 g = vec2(float(i), float(j));
		vec2 o = hash2(n + g);
		o = 0.5 + 0.4 * sin(t * 0.3 + 6.2831 * o);
		float d = length(g + o - f);
		if (d < d1) { d2 = d1; d1 = d; id = hash(n + g); } else if (d < d2) { d2 = d; }
	}
	return vec2(d2 - d1, id);
}
float stars(vec2 p, float dens) {
	vec2 g = floor(p * dens); vec2 f = fract(p * dens) - 0.5;
	float h = hash(g);
	float s = step(0.93, h) * (0.6 + 0.4 * sin(t * (1.0 + h * 3.0) + h * 40.0));
	return s * smoothstep(0.12, 0.0, length(f));
}

// HUD rings, ticks, spokes and a slow scanning arc (reference-style calm menus).
float hud_lines(vec2 p, float aspect_) {
	vec2 c = vec2(aspect_ * 0.5, 0.52);
	vec2 d = p - c;
	float r = length(d);
	float a = atan(d.y, d.x);
	float v = 0.0;
	v += smoothstep(0.0025, 0.0, abs(r - 0.16)) * 0.55;
	v += smoothstep(0.002, 0.0, abs(r - 0.30)) * 0.40;
	v += smoothstep(0.002, 0.0, abs(r - 0.47)) * 0.30;
	v += smoothstep(0.002, 0.0, abs(r - 0.68)) * 0.22;
	v += step(0.86, fract(a * 72.0 / 6.28318)) * smoothstep(0.01, 0.0, abs(r - 0.47)) * 0.5;
	v += smoothstep(0.003, 0.0, abs(sin(a * 4.0)) * r) * smoothstep(0.75, 0.2, r) * 0.18;
	float scan = fract(a / 6.28318 - t * 0.04);
	v += smoothstep(0.82, 1.0, scan) * smoothstep(0.012, 0.0, abs(r - 0.30)) * 1.6;
	// sparse drifting "scratch" lines
	vec2 g = floor(p * 7.0);
	float h = hash(g);
	vec2 f = fract(p * 7.0) - 0.5;
	float sl = smoothstep(0.012, 0.0, abs(f.x * 0.8 - f.y * 0.4 + (h - 0.5) * 0.3)) * step(abs(f.y), 0.22) * step(0.86, h);
	v += sl * 0.35;
	return v;
}

void fragment() {
	vec2 uv = UV;
	vec2 p = vec2(uv.x * aspect, uv.y + scroll * 0.15);
	vec3 col = mix(c_top.rgb, c_bottom.rgb, smoothstep(0.0, 1.0, uv.y));
	vec3 acc = c_accent.rgb; vec3 glo = c_glow.rgb;

	if (style == 10) {
		// Calm HUD backdrop for menus.
		col = mix(vec3(0.012, 0.022, 0.05), vec3(0.025, 0.045, 0.09), smoothstep(0.0, 1.0, uv.y));
		col += acc * exp(-length(p - vec2(aspect * 0.5, 0.52)) * 2.2) * 0.07;
		col += acc * hud_lines(p, aspect) * 0.22;
	} else if (style == 0) {
		// Neon Circuit: starfield, a striped sun and a synthwave grid floor.
		col += stars(p + vec2(0.0, t * 0.004), 60.0) * 0.8;
		float hz = 0.66;
		vec2 sc = vec2(aspect * 0.5, hz - 0.11);
		float sd = length(p - sc);
		float sun = smoothstep(0.16, 0.15, sd) * step(0.0, hz - uv.y);
		float bands = step(0.5, fract((uv.y - (hz - 0.27)) * 26.0)) * smoothstep(hz - 0.15, hz - 0.02, uv.y);
		col = mix(col, mix(glo, acc, (uv.y - (hz - 0.27)) * 3.0), sun * (1.0 - bands * 0.9));
		col += glo * exp(-sd * 9.0) * 0.35;
		if (uv.y > hz) {
			float z = 0.08 / (uv.y - hz + 0.004);
			float gx = abs(fract((uv.x - 0.5) * z * 1.4) - 0.5);
			float gz = abs(fract(z * 0.9 + t * 0.6) - 0.5);
			float line = smoothstep(0.035 * z, 0.0, gx) + smoothstep(0.05 * z, 0.0, gz);
			float fade = smoothstep(0.0, 0.25, uv.y - hz);
			col = mix(col, c_bottom.rgb * 0.5, 0.6);
			col += acc * clamp(line, 0.0, 1.0) * fade * 0.9;
		}
		col += acc * exp(-abs(uv.y - hz) * 60.0) * 0.6;
	} else if (style == 1) {
		// Crystal Caverns: drifting crystal facets with glowing edges and glints.
		vec2 v = voronoi(p * 5.0 + vec2(0.0, t * 0.02));
		float facet = v.y;
		col = mix(col, mix(c_top.rgb, acc * 0.5, facet), 0.55);
		col += acc * smoothstep(0.06, 0.0, v.x) * 0.7;
		col += glo * pow(max(0.0, sin(t * 1.3 + facet * 40.0)), 24.0) * smoothstep(0.3, 0.0, v.x) * 0.8;
		col *= 0.75 + 0.25 * (1.0 - uv.y);
	} else if (style == 2) {
		// Abyss Reef: caustic light, god rays from the surface, deep blue fade.
		vec2 q = p * 6.0;
		float c = 0.0;
		for (int i = 0; i < 3; i++) {
			q += vec2(sin(q.y * 1.3 + t * 0.7), cos(q.x * 1.1 - t * 0.6)) * 0.35;
			c += abs(sin(q.x) * sin(q.y));
		}
		c = pow(1.0 - c / 3.0, 6.0);
		col += acc * c * (1.0 - uv.y) * 0.9;
		float ang = (uv.x - 0.5) / (uv.y + 0.3);
		float rays = pow(max(0.0, sin(ang * 9.0 + t * 0.25) * 0.5 + 0.5), 5.0) * (1.0 - uv.y);
		col += glo * rays * 0.25;
		col *= 1.0 - uv.y * 0.35;
	} else if (style == 3) {
		// Solar Forge: dark rock above, lava flowing below with glowing cracks.
		float n = fbm(p * 3.0 + vec2(t * 0.05, -t * 0.12));
		float cracks = 1.0 - abs(fbm(p * 7.0 + vec2(0.0, t * 0.1)) * 2.0 - 1.0);
		float lava = smoothstep(0.45, 1.0, uv.y + n * 0.3);
		col = mix(col * 0.7, mix(glo, acc, n), lava);
		col += acc * pow(cracks, 12.0) * (0.4 + lava) * 1.2;
		col += glo * exp(-(1.0 - uv.y) * 3.0) * 0.25;
	} else if (style == 4) {
		// Frost Core: aurora ribbons over a starry night and an icy glow.
		col += stars(p, 70.0) * 0.7;
		for (int i = 0; i < 3; i++) {
			float fi = float(i);
			float y = 0.18 + fi * 0.1 + 0.05 * sin(p.x * 4.0 + t * 0.4 + fi * 2.0) + 0.08 * fbm(vec2(p.x * 2.0 + t * 0.05, fi));
			float band = exp(-pow((uv.y - y) * 18.0, 2.0));
			float curtain = smoothstep(0.0, 0.12, y + 0.12 - uv.y) * smoothstep(-0.02, 0.0, uv.y - y + 0.15);
			col += mix(acc, glo, fi * 0.5) * (band * 0.6 + curtain * band * 0.4) * (0.6 + 0.4 * sin(p.x * 10.0 + t + fi));
		}
		col += acc * exp(-(1.0 - uv.y) * 6.0) * 0.4;
	} else if (style == 5) {
		// Jade Ruins: mist, slow rune circles and pillar silhouettes.
		float m = fbm(p * 2.5 + vec2(t * 0.03, 0.0));
		col = mix(col, acc * 0.35, m * 0.5);
		vec2 rc = vec2(aspect * 0.5, 0.42);
		float r = length(p - rc);
		float a = atan(p.y - rc.y, p.x - rc.x);
		float ring = smoothstep(0.006, 0.0, abs(r - 0.32)) + smoothstep(0.004, 0.0, abs(r - 0.27));
		float ticks = step(0.8, fract(a * 6.0 / 3.14159 + t * 0.05)) * smoothstep(0.02, 0.0, abs(r - 0.295));
		col += glo * (ring + ticks) * 0.35;
		for (int i = 0; i < 4; i++) {
			float fi = float(i);
			float x = fract(fi * 0.37 + 0.11) * aspect;
			float w = 0.03 + fi * 0.008;
			float pil = step(abs(p.x - x), w) * step(0.35 + fi * 0.08, uv.y);
			col = mix(col, c_top.rgb * 0.4, pil * 0.8);
		}
	} else if (style == 6) {
		// Nebula Drift: two-colour nebula and twinkling stars.
		vec2 q = p * 2.2 + vec2(t * 0.01, -t * 0.015);
		float n1 = fbm(q + vec2(sin(q.y * 1.3 + t * 0.05), cos(q.x * 1.1)) * 0.6);
		float n2 = fbm(q * 1.7 - 3.0);
		col += acc * pow(n1, 2.5) * 1.1 + glo * pow(n2, 3.0) * 0.9;
		col += stars(p, 90.0) + stars(p + 0.3, 45.0) * 0.6;
	} else if (style == 7) {
		// Candy Lab: soft stripes and floating jelly blobs.
		float st = step(0.5, fract((p.x + p.y) * 9.0 - t * 0.1));
		col = mix(col, col * 1.12, st * 0.5);
		float f = 0.0;
		for (int i = 0; i < 5; i++) {
			float fi = float(i);
			vec2 c = vec2(fract(fi * 0.31 + 0.1) * aspect + 0.05 * sin(t * 0.5 + fi), fract(fi * 0.53 + 0.2 - t * 0.02));
			f += 0.012 / max(0.0005, dot(p - c, p - c));
		}
		col = mix(col, mix(acc, glo, 0.5 + 0.5 * sin(t * 0.3)), smoothstep(0.9, 1.3, f) * 0.6);
	} else if (style == 8) {
		// Mirage Dunes: sun, layered dunes, heat shimmer.
		float sh = sin(uv.y * 80.0 + t * 3.0) * 0.003 * smoothstep(0.4, 0.6, uv.y);
		vec2 q = vec2(p.x + sh, uv.y);
		col += glo * exp(-length(q - vec2(aspect * 0.7, 0.3)) * 6.0) * 0.8;
		col = mix(col, acc, smoothstep(0.06, 0.05, length(q - vec2(aspect * 0.7, 0.3))));
		for (int i = 0; i < 4; i++) {
			float fi = float(i);
			float h = 0.5 + fi * 0.12 + 0.04 * sin(q.x * (3.0 + fi) + fi * 2.0 + t * 0.03 * fi);
			float dune = smoothstep(h, h + 0.004, uv.y);
			col = mix(col, mix(c_bottom.rgb, acc * 0.5, 0.35 - fi * 0.08) * (1.0 - fi * 0.15), dune);
		}
	} else {
		// Shadow Temple: drifting smoke and red light shafts.
		float s = fbm(p * 3.0 + vec2(0.0, -t * 0.08));
		col = mix(col, glo * 0.25, s * 0.5);
		for (int i = 0; i < 3; i++) {
			float fi = float(i);
			float x = (0.2 + fi * 0.3) * aspect;
			float shaft = exp(-pow((p.x - x - (uv.y - 0.5) * 0.15) * 14.0, 2.0)) * (0.5 + 0.5 * sin(t * 0.7 + fi * 2.0));
			col += acc * shaft * 0.35 * (1.0 - uv.y * 0.6);
		}
		col += acc * exp(-(1.0 - uv.y) * 8.0) * 0.3;
	}

	col = mix(col, col * 0.55 + acc * hud_lines(p, aspect) * 0.2, hud_overlay);
	// Overdrive realms get a slow colour shift and extra sparkle.
	col = mix(col, col.gbr, overdrive * 0.25 * (0.5 + 0.5 * sin(t * 0.2)));
	col += overdrive * stars(p + 0.7, 30.0) * 0.4;
	// Vignette, event pulse, danger tint, menu dimming.
	vec2 vc = uv - 0.5;
	col *= 1.0 - dot(vc, vc) * 0.9;
	col += acc * pulse * 0.18;
	col = mix(col, col * vec3(1.4, 0.45, 0.45), danger * (0.35 + 0.15 * sin(t * 6.0)));
	COLOR = vec4(col * intensity, 1.0);
}
