// Hologram look for the cue symbol: scanlines and flicker on top of the normal (MSDF) text colour.
// COLOR already holds the texture colour here, so the font's MSDF rendering stays intact.
shader_type canvas_item;
uniform float t = 0.0;
uniform float strength = 1.0;
void fragment() {
	float scan = 0.86 + 0.14 * sin(FRAGCOORD.y * 1.4 + t * 12.0);
	float flick = 0.94 + 0.06 * sin(t * 37.0) * sin(t * 13.0);
	COLOR.rgb *= mix(1.0, scan * flick, strength);
}
