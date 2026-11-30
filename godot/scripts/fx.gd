class_name Fx
extends Node2D
## Particles, shockwave rings, floating text, screen flashes and coins. Bursts come in the six Tap FX styles
## sold in the store: sparks, stardust, lightning, bubbles, pixel, petals.

var style := "sparks"
var accent := Color(0.2, 0.9, 1.0)
var glow := Color(1.0, 0.3, 0.7)
var effects := true
var scale_px := 1.0
var _pool: Array[CPUParticles2D] = []
var flash_rect: ColorRect
var shake_target: Node2D
var _shake := 0.0

func _ready() -> void:
	flash_rect = ColorRect.new()
	flash_rect.color = Color(1, 1, 1, 0)
	flash_rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
	flash_rect.material = Assets.add_material()
	flash_rect.z_index = 50
	add_child(flash_rect)

func resize(size: Vector2) -> void:
	flash_rect.size = size
	scale_px = size.x / 1080.0

func _process(delta: float) -> void:
	if shake_target:
		if _shake > 0.01:
			shake_target.position = Vector2(randf_range(-1, 1), randf_range(-1, 1)) * _shake * scale_px * 28.0
			_shake = maxf(0.0, _shake - delta * 3.5)
		elif shake_target.position != Vector2.ZERO:
			shake_target.position = Vector2.ZERO

func shake(amount: float) -> void:
	if effects: _shake = maxf(_shake, amount)

func flash(color: Color, alpha := 0.35, dur := 0.3) -> void:
	if not effects: alpha *= 0.4
	flash_rect.color = Color(color, alpha)
	var tw := create_tween()
	tw.tween_property(flash_rect, "color:a", 0.0, dur)

func _emitter() -> CPUParticles2D:
	for p in _pool:
		if not p.emitting: return p
	var p := CPUParticles2D.new()
	p.one_shot = true
	p.explosiveness = 0.95
	p.local_coords = false
	p.material = Assets.add_material()
	p.z_index = 20
	add_child(p)
	_pool.append(p)
	return p

func _ramp(c0: Color, c1: Color) -> Gradient:
	var g := Gradient.new()
	g.set_color(0, c0)
	g.set_color(1, Color(c1, 0.0))
	return g

func _curve(a: float, b: float, c: float) -> Curve:
	var cv := Curve.new()
	cv.add_point(Vector2(0, a)); cv.add_point(Vector2(0.3, b)); cv.add_point(Vector2(1, c))
	return cv

## A burst at [pos] in the current Tap FX style. [power] scales the size (combos burst bigger).
func burst(pos: Vector2, color: Color, power := 1.0, override_style := "") -> void:
	var st := override_style if override_style != "" else style
	var amount := int((26 if effects else 10) * clampf(power, 0.6, 2.0))
	var s := scale_px
	if st == "lightning":
		_lightning(pos, color, power)
		amount = int(amount * 0.6)
		st = "sparks"
	var p := _emitter()
	p.position = pos
	p.amount = amount
	p.lifetime = 0.75
	p.direction = Vector2(0, -1)
	p.spread = 180.0
	p.gravity = Vector2(0, 900 * s)
	p.initial_velocity_min = 380 * s * power
	p.initial_velocity_max = 900 * s * power
	p.damping_min = 80 * s; p.damping_max = 220 * s
	p.angular_velocity_min = 0; p.angular_velocity_max = 0
	p.angle_min = 0; p.angle_max = 0
	p.particle_flag_align_y = false
	p.scale_amount_min = 0.5 * s * 2.0
	p.scale_amount_max = 1.1 * s * 2.0
	p.scale_amount_curve = _curve(1.0, 1.0, 0.0)
	p.color_ramp = _ramp(Color(1, 1, 1), color)
	p.color = Color.WHITE
	p.texture = Assets.tex["soft"]
	match st:
		"sparks":
			p.texture = Assets.tex["spark"]
			p.particle_flag_align_y = true
			p.scale_amount_min = 0.35 * s * 2.0; p.scale_amount_max = 0.7 * s * 2.0
			p.color_ramp = _ramp(Color(1, 1, 0.9), color)
		"stardust":
			p.texture = Assets.tex["star"]
			p.gravity = Vector2(0, 200 * s)
			p.initial_velocity_min = 200 * s * power; p.initial_velocity_max = 600 * s * power
			p.angular_velocity_min = -360; p.angular_velocity_max = 360
			p.lifetime = 1.0
			p.color_ramp = _ramp(Color(1, 1, 0.8), color.lerp(Color(1, 0.9, 0.4), 0.5))
		"bubbles":
			p.texture = Assets.tex["bubble"]
			p.gravity = Vector2(0, -500 * s)
			p.initial_velocity_min = 150 * s * power; p.initial_velocity_max = 420 * s * power
			p.lifetime = 1.1
			p.scale_amount_curve = _curve(0.4, 1.0, 1.2)
			p.material = null
			p.color_ramp = _ramp(Color(1, 1, 1, 0.9), color)
		"pixel":
			p.texture = Assets.tex["square"]
			p.gravity = Vector2(0, 1400 * s)
			p.angular_velocity_min = -540; p.angular_velocity_max = 540
			p.material = null
			var g := Gradient.new()
			g.set_color(0, Color("ff3cac")); g.set_color(1, Color("22e3f0"))
			g.add_point(0.5, Color("ffd234"))
			p.color_ramp = null
			p.color_initial_ramp = g
		"petals":
			p.texture = Assets.tex["petal"]
			p.gravity = Vector2(0, 260 * s)
			p.initial_velocity_min = 220 * s * power; p.initial_velocity_max = 520 * s * power
			p.angular_velocity_min = -220; p.angular_velocity_max = 220
			p.angle_max = 360
			p.lifetime = 1.3
			p.material = null
			p.color_ramp = _ramp(Color("ffd1ec"), Color("ff7ac8"))
	if p.material == null and st != "bubbles" and st != "pixel" and st != "petals":
		p.material = Assets.add_material()
	if st != "pixel": p.color_initial_ramp = null
	p.restart()
	p.emitting = true
	# A soft glow pop under every burst.
	_glow_pop(pos, color, 0.9 * power)

func _glow_pop(pos: Vector2, color: Color, size := 1.0) -> void:
	var g := Sprite2D.new()
	g.texture = Assets.tex["soft"]
	g.material = Assets.add_material()
	g.modulate = Color(color, 0.9)
	g.position = pos
	g.z_index = 19
	var sc := 6.0 * scale_px * size
	g.scale = Vector2.ONE * sc * 0.4
	add_child(g)
	var tw := create_tween()
	tw.tween_property(g, "scale", Vector2.ONE * sc, 0.28).set_trans(Tween.TRANS_EXPO).set_ease(Tween.EASE_OUT)
	tw.parallel().tween_property(g, "modulate:a", 0.0, 0.4)
	tw.tween_callback(g.queue_free)

func _lightning(pos: Vector2, color: Color, power: float) -> void:
	for k in range(4):
		var l := Line2D.new()
		l.width = 7.0 * scale_px * 2.0
		l.default_color = Color(color.lightened(0.5), 1.0)
		l.material = Assets.add_material()
		l.joint_mode = Line2D.LINE_JOINT_ROUND
		l.z_index = 21
		var ang := randf() * TAU
		var dir := Vector2.from_angle(ang)
		var pts := PackedVector2Array([pos])
		var cur := pos
		for i in range(6):
			cur += dir * randf_range(50, 90) * scale_px * 2.0 * power + dir.orthogonal() * randf_range(-40, 40) * scale_px * 2.0
			pts.append(cur)
		l.points = pts
		add_child(l)
		var tw := create_tween()
		tw.tween_property(l, "modulate:a", 0.0, 0.35).set_delay(0.05 * k)
		tw.tween_callback(l.queue_free)

## Expanding ring (shockwave).
func ring(pos: Vector2, color: Color, size := 1.0, dur := 0.5) -> void:
	var r := ColorRect.new()
	var m := ShaderMaterial.new()
	m.shader = Assets.shaders["ring"]
	m.set_shader_parameter("mode", 1)
	m.set_shader_parameter("color", color)
	m.set_shader_parameter("thickness", 0.035)
	r.material = m
	r.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var full := 520.0 * scale_px * 2.0 * size
	r.size = Vector2(full, full)
	r.pivot_offset = r.size * 0.5
	r.position = pos - r.size * 0.5
	r.scale = Vector2.ONE * 0.2
	r.z_index = 18
	add_child(r)
	var tw := create_tween()
	tw.tween_property(r, "scale", Vector2.ONE, dur).set_trans(Tween.TRANS_EXPO).set_ease(Tween.EASE_OUT)
	tw.parallel().tween_method(func(a: float): m.set_shader_parameter("alpha", a), 1.0, 0.0, dur)
	tw.tween_callback(r.queue_free)

## Floating text ("+150", "COMBO x3", "TOO SLOW").
func popup(pos: Vector2, text: String, color: Color, size_px := 64, rise := 120.0, dur := 0.9) -> void:
	var l := Label.new()
	l.text = text
	l.label_settings = Assets.label_settings(int(size_px * scale_px * 2.0), color, Color(0.02, 0.02, 0.08, 0.9), int(10 * scale_px * 2.0), Color(color, 0.6), int(14 * scale_px * 2.0))
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	l.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	l.size = Vector2(900, 200) * scale_px * 2.0
	l.pivot_offset = l.size * 0.5
	l.position = pos - l.size * 0.5
	l.scale = Vector2.ONE * 0.3
	l.z_index = 30
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(l)
	var tw := create_tween()
	tw.tween_property(l, "scale", Vector2.ONE * 1.12, 0.14).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
	tw.tween_property(l, "scale", Vector2.ONE, 0.1)
	tw.parallel().tween_property(l, "position:y", l.position.y - rise * scale_px * 2.0, dur).set_trans(Tween.TRANS_QUART).set_ease(Tween.EASE_OUT)
	tw.parallel().tween_property(l, "modulate:a", 0.0, dur * 0.45).set_delay(dur * 0.55)
	tw.tween_callback(l.queue_free)

## Coins fly from [from] towards [to] (the HUD coin counter).
func coins(from: Vector2, to: Vector2, n := 8) -> void:
	for i in range(n):
		var c := Sprite2D.new()
		c.texture = Assets.tex["coin"]
		var sc := 0.9 * scale_px * 2.0
		c.scale = Vector2.ONE * sc
		c.position = from + Vector2(randf_range(-60, 60), randf_range(-40, 40)) * scale_px * 2.0
		c.z_index = 40
		add_child(c)
		var mid := c.position.lerp(to, 0.5) + Vector2(randf_range(-260, 260), randf_range(-200, 40)) * scale_px * 2.0
		var start := c.position
		var tw := create_tween()
		tw.tween_interval(0.04 * i)
		tw.tween_method(func(k: float):
			var a := start.lerp(mid, k); var b := mid.lerp(to, k)
			c.position = a.lerp(b, k)
			c.rotation = k * 6.0, 0.0, 1.0, 0.7).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_IN)
		tw.parallel().tween_property(c, "scale", Vector2.ONE * sc * 0.6, 0.7)
		tw.tween_callback(c.queue_free)

## A trail of glow particles following [target] while it moves (swaps).
func trail(target: Node2D, color: Color, dur: float) -> void:
	var p := CPUParticles2D.new()
	p.amount = 24 if effects else 10
	p.lifetime = 0.35
	p.local_coords = false
	p.texture = Assets.tex["soft"]
	p.material = Assets.add_material()
	p.spread = 180
	p.initial_velocity_min = 10; p.initial_velocity_max = 40
	p.gravity = Vector2.ZERO
	p.scale_amount_min = 1.2 * scale_px * 2.0; p.scale_amount_max = 2.2 * scale_px * 2.0
	p.scale_amount_curve = _curve(1.0, 0.8, 0.0)
	p.color_ramp = _ramp(Color(color, 0.8), color)
	p.z_index = -1
	target.add_child(p)
	var tw := create_tween()
	tw.tween_interval(dur)
	tw.tween_callback(func(): p.emitting = false)
	tw.tween_interval(0.4)
	tw.tween_callback(p.queue_free)
