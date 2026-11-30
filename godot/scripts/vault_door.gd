class_name VaultDoor
extends ColorRect
## The "vault cracked" cinematic: rings spin, bolts retract, the door splits open over a blast of light.

signal finished

var mat: ShaderMaterial
var t := 0.0

func _ready() -> void:
	mat = ShaderMaterial.new()
	mat.shader = Assets.shaders["door"]
	material = mat
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	visible = false
	z_index = 60

func resize(s: Vector2) -> void:
	size = s
	mat.set_shader_parameter("aspect", s.x / s.y)

func _process(delta: float) -> void:
	if visible:
		t += delta
		mat.set_shader_parameter("t", t)

func _p(name: String, from: float, to: float, dur: float, tw: Tween, trans := Tween.TRANS_SINE) -> void:
	tw.tween_method(func(v: float): mat.set_shader_parameter(name, v), from, to, dur).set_trans(trans).set_ease(Tween.EASE_IN_OUT)

func play(accent: Color, glow: Color, fx: Fx = null) -> void:
	visible = true
	modulate.a = 1.0
	mat.set_shader_parameter("accent", accent)
	mat.set_shader_parameter("glow", glow)
	for k in ["ring", "open", "light", "dim"]: mat.set_shader_parameter(k, 0.0)
	mat.set_shader_parameter("bolts", 1.0)
	var tw := create_tween()
	# Door swings in.
	scale = Vector2.ONE * 1.25
	pivot_offset = size * Vector2(0.5, 0.44)
	tw.set_parallel(true)
	tw.tween_property(self, "scale", Vector2.ONE, 0.35).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
	_p("dim", 0.0, 1.0, 0.3, tw)
	tw.set_parallel(false)
	_p("ring", 0.0, 1.0, 0.85, tw, Tween.TRANS_QUART)
	tw.tween_callback(func(): if fx: fx.shake(0.15))
	_p("bolts", 1.0, 0.0, 0.35, tw, Tween.TRANS_BACK)
	tw.tween_callback(func(): if fx: fx.shake(0.25))
	_p("light", 0.0, 1.0, 0.25, tw)
	tw.tween_callback(func():
		if fx:
			fx.flash(glow, 0.5, 0.5)
			fx.burst(size * Vector2(0.5, 0.44), glow, 2.0, "stardust")
			fx.burst(size * Vector2(0.5, 0.44), accent, 1.6, "sparks")
			fx.ring(size * Vector2(0.5, 0.44), glow, 3.0, 0.7))
	_p("open", 0.0, 1.0, 0.55, tw, Tween.TRANS_EXPO)
	tw.tween_interval(0.25)
	tw.tween_property(self, "modulate:a", 0.0, 0.45)
	tw.tween_callback(func():
		visible = false
		finished.emit())
