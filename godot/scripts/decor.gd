class_name Decor
extends Node2D
## Living menus: a few gem-blocks with glyphs float and turn slowly behind the Compose menus.

var items: Array[Block] = []
var t := 0.0
var _size := Vector2(540, 1200)
var skin := Skins.get_skin("neon")

func build(s: Vector2, skin_id: String) -> void:
	_size = s
	skin = Skins.get_skin(skin_id)
	for b in items: b.queue_free()
	items.clear()
	var rng := RandomNumberGenerator.new()
	rng.seed = 7
	for i in range(7):
		var b := Block.new()
		add_child(b)
		var c := s.x * rng.randf_range(0.13, 0.22)
		b.setup(i, c, skin)
		b.set_token("g:%d" % rng.randi_range(0, 15) if i % 2 == 0 else "n:%d" % rng.randi_range(1, 9))
		b.set_sealed_now(i % 3 == 0)
		b.base_pos = Vector2(rng.randf_range(0.08, 0.92) * s.x, rng.randf_range(0.1, 0.95) * s.y)
		b.position = b.base_pos
		b.modulate.a = rng.randf_range(0.35, 0.6)
		b.rotation = rng.randf_range(-0.4, 0.4)
		items.append(b)

func set_skin(skin_id: String) -> void:
	skin = Skins.get_skin(skin_id)
	for b in items: b.apply_skin(skin)

func _process(delta: float) -> void:
	if not visible: return
	t += delta
	for b in items:
		b.set_param("t", t)
		b.position = b.base_pos + Vector2(sin(t * 0.3 + b.drift_phase) * 18.0, cos(t * 0.25 + b.drift_phase) * 26.0) * (_size.x / 1080.0) * 2.0
		b.rotation += sin(t * 0.2 + b.drift_phase) * delta * 0.1
