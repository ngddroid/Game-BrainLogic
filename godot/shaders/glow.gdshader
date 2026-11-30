// Soft additive glow sprite (halo, sparks, light blasts). Cheaper than full-screen bloom.
shader_type canvas_item;
render_mode blend_add;
uniform vec4 color : source_color = vec4(1.0);
uniform float hardness = 2.0;
void fragment() {
	float r = length(UV - 0.5) * 2.0;
	float a = pow(max(0.0, 1.0 - r), hardness);
	COLOR = vec4(color.rgb * a * color.a * COLOR.a, 1.0);
}
