extends SceneTree
## Offline "photo session": renders the app icon layers, the Play Store icon, the feature graphic and the
## store skin previews with the real playfield shaders.
## godot --path . --resolution 1024x1024 --script res://tools/art.gd -- <out_dir>

var out := ""
var jobs: Array = []
var frame := 0

func _init() -> void:
	out = OS.get_cmdline_user_args()[0] if OS.get_cmdline_user_args().size() > 0 else "/tmp"
	Assets.init()
	jobs.append(_icon_bg())
	jobs.append(_icon_fg())
	jobs.append(_icon_full())
	jobs.append(_feature())
	for id in ["tactical", "neon", "frost", "molten", "gold", "holo", "circuit", "candy", "obsidian", "aurora", "galaxy"]:
		jobs.append(_skin(id))
	process_frame.connect(_tick)

func _vp(size: Vector2i, transparent: bool) -> SubViewport:
	var vp := SubViewport.new()
	vp.size = size
	vp.transparent_bg = transparent
	vp.disable_3d = true
	vp.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	root.add_child(vp)
	return vp

func _bg_rect(vp: SubViewport, realm: int, t: float, intensity := 1.0) -> void:
	var r := ColorRect.new()
	r.size = Vector2(vp.size)
	var m := ShaderMaterial.new()
	m.shader = Assets.shaders["backdrop"]
	var rd := Realms.get_realm(realm)
	m.set_shader_parameter("style", rd["style"])
	m.set_shader_parameter("c_top", rd["top"]); m.set_shader_parameter("c_bottom", rd["bottom"])
	m.set_shader_parameter("c_accent", rd["accent"]); m.set_shader_parameter("c_glow", rd["glow"])
	m.set_shader_parameter("aspect", float(vp.size.x) / vp.size.y)
	m.set_shader_parameter("t", t)
	m.set_shader_parameter("intensity", intensity)
	r.material = m
	vp.add_child(r)

const ICON_COLORS := [
	[Color("22e3f0"), Color("7a1fe8")], [Color("ff3cac"), Color("7a1fe8")],
	[Color("ffd234"), Color("ff8a1f")], [Color("2bd66b"), Color("22e3f0")],
]

## The brand mark: four Tactical HUD tiles around a glowing hub ring.
func _brand(parent: Node, center: Vector2, cell: float, gap: float, sealed_index := -1, labels := ["", "", "", ""]) -> void:
	for i in range(4):
		var b := Block.new()
		parent.add_child(b)
		var skin := Skins.get_skin("tactical")
		b.setup(i, cell, skin, 0.35)
		b.set_param("lit", 0.55 if i == 0 else 0.12)
		b.set_param("seed", 0.3 + i * 0.17)
		b.set_param("t", 0.55)
		b.set_token(labels[i])
		b.set_sealed_now(i == sealed_index)
		var off := Vector2((i % 2) * 2 - 1, (i / 2) * 2 - 1) * (cell + gap) * 0.5
		b.position = center + off
	var g := Sprite2D.new()
	g.texture = Assets.tex["soft"]
	g.material = Assets.add_material()
	g.modulate = Color(0.0, 0.9, 1.0, 0.8)
	g.scale = Vector2.ONE * cell / 64.0 * 1.0
	g.position = center
	parent.add_child(g)
	var hub := HubRing.new()
	hub.radius = cell * 0.3
	hub.position = center
	parent.add_child(hub)

class HubRing extends Node2D:
	var radius := 60.0
	func _draw() -> void:
		draw_circle(Vector2.ZERO, radius, Color("02060c"))
		draw_arc(Vector2.ZERO, radius, 0, TAU, 64, Color("00e5ff"), radius * 0.2, true)
		draw_circle(Vector2.ZERO, radius * 0.34, Color("00e5ff"))

func _hud_bg(vp: SubViewport) -> void:
	var r := ColorRect.new()
	r.size = Vector2(vp.size)
	var m := ShaderMaterial.new()
	m.shader = Assets.shaders["backdrop"]
	m.set_shader_parameter("style", 10)
	m.set_shader_parameter("c_accent", Color("00e5ff"))
	m.set_shader_parameter("aspect", float(vp.size.x) / vp.size.y)
	m.set_shader_parameter("t", 3.0)
	r.material = m
	vp.add_child(r)

func _icon_bg() -> Dictionary:
	var vp := _vp(Vector2i(1024, 1024), false)
	_hud_bg(vp)
	var glow := Sprite2D.new(); glow.texture = Assets.tex["soft"]; glow.material = Assets.add_material()
	glow.modulate = Color(0.0, 0.85, 1.0, 0.25); glow.scale = Vector2.ONE * 15.0; glow.position = Vector2(512, 512)
	vp.add_child(glow)
	return {"vp": vp, "file": "icon_bg.png"}

func _icon_fg() -> Dictionary:
	var vp := _vp(Vector2i(1024, 1024), true)
	# Adaptive icons show the middle 66/108 of the layer; keep the mark inside it.
	_brand(vp, Vector2(512, 512), 236.0, 26.0)
	return {"vp": vp, "file": "icon_fg.png"}

func _icon_full() -> Dictionary:
	var vp := _vp(Vector2i(1024, 1024), false)
	_hud_bg(vp)
	_brand(vp, Vector2(512, 512), 330.0, 34.0)
	return {"vp": vp, "file": "icon_full.png"}

func _feature() -> Dictionary:
	var vp := _vp(Vector2i(1024, 500), false)
	_hud_bg(vp)
	_brand(vp, Vector2(250, 250), 150.0, 18.0, 3, ["n:3", "g:0", "l:1", ""])
	var title := Label.new()
	title.text = "BRAIN LOGIC"
	title.label_settings = Assets.label_settings(64, Color("00e5ff"), Color(0.02, 0.02, 0.1, 0.9), 6, Color(0.0, 0.9, 1.0, 0.7), 30)
	title.position = Vector2(446, 140)
	vp.add_child(title)
	var sub := Label.new()
	sub.text = "M I N D   V A U L T"
	sub.label_settings = Assets.label_settings(34, Color("eaf6ff"), Color(0.02, 0.02, 0.1, 0.9), 4, Color(0, 0, 0, 0), 0, true)
	sub.position = Vector2(452, 240)
	vp.add_child(sub)
	var tag := Label.new()
	tag.text = "10,000 vaults · 10 modes · crack them all"
	tag.label_settings = Assets.label_settings(22, Color(1, 1, 1, 0.9), Color(0, 0, 0, 0.7), 4, Color(0, 0, 0, 0), 0, true)
	tag.position = Vector2(456, 322)
	vp.add_child(tag)
	return {"vp": vp, "file": "feature_graphic.png"}

func _skin(id: String) -> Dictionary:
	var vp := _vp(Vector2i(420, 420), true)
	var skin := Skins.get_skin(id)
	var toks := ["g:0", "g:7", "g:14", "g:12"]
	for i in range(4):
		var b := Block.new()
		vp.add_child(b)
		b.setup(i, 150.0, skin, 0.1)
		b.set_param("seed", 0.2 + i * 0.21)
		b.set_param("t", 1.3 + i)
		b.set_token(toks[i], Color(0.3, 0.9, 1.0))
		b.set_sealed_now(i == 3)
		b.position = Vector2(210, 210) + Vector2((i % 2) * 2 - 1, (i / 2) * 2 - 1) * 84.0
	return {"vp": vp, "file": "skin_%s.png" % id}

func _tick() -> void:
	frame += 1
	if frame < 8: return
	for j in jobs:
		var img: Image = j["vp"].get_texture().get_image()
		img.save_png("%s/%s" % [out, j["file"]])
	quit()
