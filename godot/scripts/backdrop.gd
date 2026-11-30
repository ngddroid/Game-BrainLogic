class_name Backdrop
extends Node2D
## The animated realm background: the backdrop shader drawn at half resolution into a SubViewport and
## stretched to the screen, plus floating ambient motes in the realm's style.

var vp: SubViewport
var rect: ColorRect
var mat: ShaderMaterial
var view: TextureRect
var motes: CPUParticles2D
var t := 0.0
var speed := 1.0
var realm := {}
var realm_index := -1
var half_res := true
## Refresh the backdrop every Nth frame (vaults: 2, slow devices: 3). It moves slowly, so nobody can tell.
var throttle := 1
var _frame := 0
var res_scale := 0.34
var _pulse := 0.0
var _size := Vector2(540, 1200)

func _ready() -> void:
	vp = SubViewport.new()
	vp.disable_3d = true
	vp.transparent_bg = false
	vp.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	add_child(vp)
	rect = ColorRect.new()
	mat = ShaderMaterial.new()
	mat.shader = Assets.shaders["backdrop"]
	rect.material = mat
	vp.add_child(rect)
	view = TextureRect.new()
	view.texture = vp.get_texture()
	view.stretch_mode = TextureRect.STRETCH_SCALE
	view.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	view.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(view)
	motes = CPUParticles2D.new()
	motes.amount = 18
	motes.lifetime = 9.0
	motes.preprocess = 9.0
	motes.emission_shape = CPUParticles2D.EMISSION_SHAPE_RECTANGLE
	motes.gravity = Vector2.ZERO
	motes.material = Assets.add_material()
	add_child(motes)
	set_realm(0, true)

func resize(size: Vector2) -> void:
	_size = size
	var f := res_scale
	vp.size = Vector2i(maxi(64, int(size.x * f)), maxi(64, int(size.y * f)))
	rect.size = Vector2(vp.size)
	view.size = size
	mat.set_shader_parameter("aspect", size.x / size.y)
	motes.position = size * 0.5
	motes.emission_rect_extents = size * 0.5
	var s := size.x / 1080.0
	motes.scale_amount_min = 0.35 * s * 2.0
	motes.scale_amount_max = 1.0 * s * 2.0

func set_quality(high: bool) -> void:
	res_scale = 0.34 if high else 0.25
	motes.amount = 18 if high else 8
	resize(_size)

func set_throttle(n: int) -> void:
	throttle = maxi(1, n)
	vp.render_target_update_mode = SubViewport.UPDATE_ALWAYS if throttle == 1 else SubViewport.UPDATE_ONCE

## Menus: the calm HUD look in the app theme's accent colour.
func set_hud(accent: Color) -> void:
	realm_index = -1
	mat.set_shader_parameter("style", 10)
	mat.set_shader_parameter("overdrive", 0.0)
	mat.set_shader_parameter("hud_overlay", 0.0)
	mat.set_shader_parameter("c_accent", accent)
	mat.set_shader_parameter("c_glow", accent)
	motes.visible = false

func set_overlay(v: float) -> void:
	mat.set_shader_parameter("hud_overlay", v)

func set_realm(i: int, instant := false) -> void:
	if i == realm_index and not instant: return
	realm_index = i
	motes.visible = true
	realm = Realms.get_realm(i)
	mat.set_shader_parameter("style", realm["style"])
	mat.set_shader_parameter("overdrive", realm["overdrive"])
	var keys := {"c_top": "top", "c_bottom": "bottom", "c_accent": "accent", "c_glow": "glow"}
	if instant:
		for k in keys: mat.set_shader_parameter(k, realm[keys[k]])
	else:
		var tw := create_tween().set_parallel(true)
		for k in keys:
			var from: Color = mat.get_shader_parameter(k)
			var to: Color = realm[keys[k]]
			tw.tween_method(func(c: Color): mat.set_shader_parameter(k, c), from, to, 0.8)
	_set_motes(realm["mote"], realm["accent"], realm["glow"])

func _set_motes(kind: String, accent: Color, glow: Color) -> void:
	var s := _size.x / 1080.0
	motes.texture = Assets.tex["soft"]
	motes.direction = Vector2(0, -1)
	motes.spread = 30
	motes.initial_velocity_min = 20 * s; motes.initial_velocity_max = 70 * s
	motes.angular_velocity_min = 0; motes.angular_velocity_max = 0
	motes.gravity = Vector2.ZERO
	motes.material = Assets.add_material()
	var g := Gradient.new()
	g.set_color(0, Color(accent, 0.0)); g.set_color(1, Color(glow, 0.0))
	g.add_point(0.25, Color(accent, 0.55)); g.add_point(0.75, Color(glow, 0.4))
	motes.color_ramp = g
	match kind:
		"star": motes.texture = Assets.tex["star"]; motes.angular_velocity_min = -40; motes.angular_velocity_max = 40
		"bubble": motes.texture = Assets.tex["bubble"]; motes.initial_velocity_min = 60 * s; motes.initial_velocity_max = 140 * s; motes.material = null
		"ember": motes.texture = Assets.tex["hard"]; motes.initial_velocity_min = 80 * s; motes.initial_velocity_max = 200 * s
		"snow": motes.texture = Assets.tex["snow"]; motes.direction = Vector2(0.2, 1); motes.angular_velocity_min = -60; motes.angular_velocity_max = 60
		"leaf": motes.texture = Assets.tex["leaf"]; motes.direction = Vector2(0.3, 1); motes.angular_velocity_min = -90; motes.angular_velocity_max = 90; motes.material = null
		"dust": motes.texture = Assets.tex["soft"]; motes.direction = Vector2(1, -0.1); motes.initial_velocity_min = 60 * s; motes.initial_velocity_max = 160 * s
		_: motes.texture = Assets.tex["soft"]; motes.initial_velocity_min = 30 * s; motes.initial_velocity_max = 90 * s

func pulse(amount := 1.0) -> void:
	_pulse = maxf(_pulse, amount)

func set_intensity(v: float) -> void:
	mat.set_shader_parameter("intensity", v)

func set_danger(v: float) -> void:
	var tw := create_tween()
	var cur = mat.get_shader_parameter("danger")
	tw.tween_method(func(x: float): mat.set_shader_parameter("danger", x), 0.0 if cur == null else float(cur), v, 0.4)

func set_scroll(v: float) -> void:
	mat.set_shader_parameter("scroll", v)

func _process(delta: float) -> void:
	t += delta * speed
	mat.set_shader_parameter("t", t)
	if throttle > 1:
		_frame += 1
		if _frame % throttle == 0: vp.render_target_update_mode = SubViewport.UPDATE_ONCE
	if _pulse > 0.0:
		_pulse = maxf(0.0, _pulse - delta * 3.0)
		mat.set_shader_parameter("pulse", _pulse)
