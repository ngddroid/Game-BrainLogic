class_name Block
extends Node2D
## One gem-block: a shader face (glass, sealed armour, glow) plus the symbol it hides.

const MARGIN := 0.12

var id := 0
var cell := 160.0
var token := ""
var face: ColorRect
var mat: ShaderMaterial
var label: Label
var glyph: Sprite2D
var base_pos := Vector2.ZERO
var drift_phase := 0.0
var showing := false
var sealed_amount := 0.0
var lit := 0.0
var _flip_tween: Tween
var _fx_tween: Tween
var _lit_tween: Tween

func setup(block_id: int, cell_px: float, skin: Dictionary, glow_boost := 0.0) -> void:
	id = block_id
	cell = cell_px
	drift_phase = randf() * TAU
	face = ColorRect.new()
	var full := cell / (1.0 - 2.0 * MARGIN)
	face.size = Vector2(full, full)
	face.position = -face.size * 0.5
	face.mouse_filter = Control.MOUSE_FILTER_IGNORE
	mat = ShaderMaterial.new()
	mat.shader = Assets.shaders["block"]
	face.material = mat
	add_child(face)
	mat.set_shader_parameter("rect_size", face.size)
	mat.set_shader_parameter("margin", MARGIN)
	mat.set_shader_parameter("seed", randf())
	apply_skin(skin, glow_boost)

	glyph = Sprite2D.new()
	var gm := ShaderMaterial.new()
	gm.shader = Assets.shaders["glyph"]
	glyph.material = gm
	glyph.visible = false
	add_child(glyph)

	label = Label.new()
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.size = Vector2(cell, cell)
	label.position = Vector2(-cell, -cell) * 0.5 + Vector2(0, -cell * 0.02)
	label.pivot_offset = label.size * 0.5
	label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	label.visible = false
	add_child(label)

	# Sealed tiles show a dim "?" in the skin's accent, like a HUD readout.
	qmark = Label.new()
	qmark.text = "?"
	qmark.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	qmark.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	qmark.size = Vector2(cell, cell)
	qmark.position = Vector2(-cell, -cell) * 0.5
	qmark.mouse_filter = Control.MOUSE_FILTER_IGNORE
	qmark.visible = false
	add_child(qmark)
	_style_qmark()

var ink := Color(0, 0, 0, 0)
var tactical := false
var accent := Color(0.0, 0.9, 1.0)
var qmark: Label

func _style_qmark() -> void:
	if qmark == null: return
	qmark.label_settings = Assets.label_settings(int(cell * 0.42), Color(accent, 0.38), Color(0, 0, 0, 0), 0, Color(accent, 0.35), int(cell * 0.06))
	qmark.visible = sealed_amount > 0.5

func apply_skin(skin: Dictionary, glow_boost := 0.0) -> void:
	ink = skin.get("ink", Color(0, 0, 0, 0))
	tactical = int(skin["skin"]) == 10
	accent = skin["glow"]
	_style_qmark()
	if not token.is_empty() and label: set_token(token)
	mat.set_shader_parameter("skin", skin["skin"])
	mat.set_shader_parameter("base_a", skin["a"])
	mat.set_shader_parameter("base_b", skin["b"])
	mat.set_shader_parameter("rim", skin["rim"])
	mat.set_shader_parameter("glow_color", skin["glow"])
	mat.set_shader_parameter("glow", 0.32 + glow_boost)
	if glyph and glyph.material:
		(glyph.material as ShaderMaterial).set_shader_parameter("glow_color", skin["glow"])

func set_quality(q: float) -> void:
	mat.set_shader_parameter("quality", q)

## Sets what the block hides: "n:3", "l:2" (C), "g:5" (glyph), "c:4" (colour), "" (blank).
func set_token(tok: String, glow: Color = Color(0.3, 0.9, 1.0)) -> void:
	token = tok
	if ink.a > 0.0: glow = ink
	glyph.visible = false
	label.visible = false
	mat.set_shader_parameter("use_tint", 0.0)
	mat.set_shader_parameter("pattern", -1)
	if tok.is_empty(): return
	var parts := tok.split(":")
	var kind := parts[0]
	var v := int(parts[1]) if parts.size() > 1 else 0
	match kind:
		"n", "l":
			var txt := str(v) if kind == "n" else char(65 + v)
			var size := int(cell * (0.56 if txt.length() == 1 else 0.44))
			label.text = txt
			label.label_settings = Assets.label_settings(size, Color.WHITE, Color(0, 0, 0, 0.55), int(cell * 0.05), Color(glow, 0.9), int(cell * 0.09))
			label.visible = showing
		"g":
			glyph.texture = Assets.glyph(v, cell * 0.6)
			var s := cell * 0.58 / glyph.texture.get_width()
			glyph.scale = Vector2(s, s)
			(glyph.material as ShaderMaterial).set_shader_parameter("glow_color", glow)
			glyph.visible = showing
		"c":
			mat.set_shader_parameter("tint", GlyphData.COLORS[v])
			mat.set_shader_parameter("pattern", v)
			mat.set_shader_parameter("use_tint", 1.0)

func _symbol_visible(on: bool) -> void:
	var kind := token.substr(0, 1)
	label.visible = on and (kind == "n" or kind == "l")
	glyph.visible = on and kind == "g"
	if qmark: qmark.visible = not on

## Shows the symbol (face) or the armoured back, with a 3D-style flip.
func flip(to_sealed: bool, dur := 0.32, delay := 0.0) -> void:
	if _flip_tween: _flip_tween.kill()
	_flip_tween = create_tween()
	if delay > 0: _flip_tween.tween_interval(delay)
	_flip_tween.tween_property(self, "scale", Vector2(0.02, 1.06), dur * 0.5).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_IN)
	_flip_tween.tween_callback(func():
		showing = not to_sealed
		sealed_amount = 1.0 if to_sealed else 0.0
		mat.set_shader_parameter("sealed", sealed_amount)
		_symbol_visible(showing))
	_flip_tween.tween_property(self, "scale", Vector2.ONE, dur * 0.5).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)

func set_sealed_now(on: bool) -> void:
	showing = not on
	sealed_amount = 1.0 if on else 0.0
	mat.set_shader_parameter("sealed", sealed_amount)
	_symbol_visible(showing)

## Briefly shows the symbol, then seals again (after a hit, a miss or a peek).
func peek_symbol(hold := 0.6, alpha := 1.0) -> void:
	if not sealed_amount > 0.5: return
	flip(false, 0.22)
	modulate.a = 1.0
	label.modulate.a = alpha
	glyph.modulate.a = alpha
	var tw := create_tween()
	tw.tween_interval(0.22 + hold)
	tw.tween_callback(func():
		label.modulate.a = 1.0
		glyph.modulate.a = 1.0
		flip(true, 0.22))

func flash(color: Color, dur := 0.35) -> void:
	if _fx_tween: _fx_tween.kill()
	_fx_tween = create_tween()
	mat.set_shader_parameter("flash_color", color)
	_fx_tween.tween_method(func(v: float): mat.set_shader_parameter("flash", v), 0.85, 0.0, dur)

func set_lit(v: float, dur := 0.15) -> void:
	if _lit_tween: _lit_tween.kill()
	_lit_tween = create_tween()
	_lit_tween.tween_method(func(x: float):
		lit = x
		mat.set_shader_parameter("lit", x), lit, v, dur)

func bump(amount := 0.12) -> void:
	var tw := create_tween()
	tw.tween_property(self, "scale", Vector2.ONE * (1.0 + amount), 0.08).set_trans(Tween.TRANS_SINE)
	tw.tween_property(self, "scale", Vector2.ONE, 0.25).set_trans(Tween.TRANS_ELASTIC).set_ease(Tween.EASE_OUT)

func press() -> void:
	var tw := create_tween()
	tw.tween_method(func(v: float): mat.set_shader_parameter("press", v), 1.0, 0.0, 0.25)
	tw.parallel().tween_property(self, "scale", Vector2.ONE * 0.93, 0.05)
	tw.tween_property(self, "scale", Vector2.ONE, 0.18).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)

## Offset added on top of the board's placement (shakes), so drift and shakes can mix.
var jolt := Vector2.ZERO
## True while the board moves this block itself (swaps, spins, drop-in).
var moving := false

func shake(amount: float) -> void:
	var tw := create_tween()
	for i in range(6):
		var k := 1.0 - i / 6.0
		tw.tween_property(self, "jolt", Vector2(randf_range(-1, 1), randf_range(-0.4, 0.4)) * amount * k, 0.035)
	tw.tween_property(self, "jolt", Vector2.ZERO, 0.05)

func set_param(name: String, v: Variant) -> void:
	mat.set_shader_parameter(name, v)
