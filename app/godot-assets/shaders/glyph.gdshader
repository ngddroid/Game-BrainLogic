// Glyph icon with an outer glow built from the texture's own alpha.
shader_type canvas_item;
uniform vec4 glow_color : source_color = vec4(0.3, 0.9, 1.0, 1.0);
uniform float glow = 0.8;
uniform float spread = 0.012;
void fragment() {
	float a = 0.0;
	for (int i = 0; i < 8; i++) {
		float ang = float(i) * 0.785398;
		a += texture(TEXTURE, UV + vec2(cos(ang), sin(ang)) * spread * 2.0).a;
	}
	a = clamp(a / 8.0, 0.0, 1.0) * glow;
	vec4 fill = COLOR;
	COLOR = vec4(mix(glow_color.rgb, fill.rgb, fill.a), max(fill.a, a));
}
