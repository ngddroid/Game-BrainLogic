class_name Board
extends Node2D
## The vault board: lays out gem-blocks, turns every VaultRun event (see vaultcore VaultRun.kt) into animation,
## and reports which slot the player touched. Rules stay in Kotlin; this only draws and hit-tests.

signal tapped(slot: int)
signal cinematic(kind: String)

var fx: Fx
var backdrop: Backdrop
var region := Rect2(0, 0, 540, 1200)
var cols := 2
var rows := 2
var cell := 200.0
var gap := 24.0
var origin := Vector2.ZERO
var blocks: Array[Block] = []
var id_at := PackedInt32Array()
var slot_of := PackedInt32Array()
var mode := "number"
var mods: Array = []
var kind := "normal"
var guided := false
var phase_i := 0
var phase_n := 1
var skin := Skins.get_skin("neon")
var realm := Realms.get_realm(0)
var sealed := false
var drift := false
var input_on := false
var frozen := false
var timer_frac := 1.0
var timed := false
var quality := 1.0
var t := 0.0
var hud_coin_pos := Vector2(900, 120)
var hud_heart_pos := Vector2(180, 120)

var pivot: Node2D
var cue_root: Node2D
var cue_label: Label
var cue_glyph: Sprite2D
var cue_ring: ColorRect
var cue_ring_mat: ShaderMaterial
var cue_cross: Line2D
var cue_slot := -1
var banner: Label
var sub_banner: Label
var bar_bg: ColorRect
var bar: ColorRect
var shield_frame: Line2D
var hint_glow: Sprite2D
var _bar_tween: Tween
var _hint_tween: Tween
var _cue_tween: Tween
var _banner_tween: Tween

var plate: Panel
var plate_brackets: Line2D
var plate_style: StyleBoxFlat

func _ready() -> void:
	plate = Panel.new()
	plate.mouse_filter = Control.MOUSE_FILTER_IGNORE
	plate_style = StyleBoxFlat.new()
	plate_style.bg_color = Color(0.015, 0.03, 0.06, 0.72)
	plate_style.set_corner_radius_all(36)
	plate_style.corner_detail = 1
	plate_style.set_border_width_all(2)
	plate_style.border_color = Color(0.2, 0.9, 1.0, 0.35)
	plate_style.shadow_color = Color(0.0, 0.0, 0.0, 0.45)
	plate_style.shadow_size = 24
	plate.add_theme_stylebox_override("panel", plate_style)
	plate.visible = false
	add_child(plate)
	plate_brackets = Line2D.new()
	plate_brackets.width = 4.0
	plate_brackets.default_color = Color(0.0, 0.9, 1.0, 0.9)
	plate.add_child(plate_brackets)
	pivot = Node2D.new()
	add_child(pivot)
	cue_root = Node2D.new()
	cue_root.z_index = 10
	cue_root.visible = false
	add_child(cue_root)
	cue_ring = ColorRect.new()
	cue_ring_mat = ShaderMaterial.new()
	cue_ring_mat.shader = Assets.shaders["ring"]
	cue_ring_mat.set_shader_parameter("mode", 0)
	cue_ring.material = cue_ring_mat
	cue_ring.mouse_filter = Control.MOUSE_FILTER_IGNORE
	cue_root.add_child(cue_ring)
	cue_glyph = Sprite2D.new()
	var gm := ShaderMaterial.new(); gm.shader = Assets.shaders["glyph"]
	cue_glyph.material = gm
	cue_root.add_child(cue_glyph)
	cue_label = Label.new()
	cue_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	cue_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	cue_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var hm := ShaderMaterial.new(); hm.shader = Assets.shaders["holo"]
	cue_label.material = hm
	cue_root.add_child(cue_label)
	cue_cross = Line2D.new()
	cue_cross.default_color = Color("ff3b4e")
	cue_cross.begin_cap_mode = Line2D.LINE_CAP_ROUND
	cue_cross.end_cap_mode = Line2D.LINE_CAP_ROUND
	cue_root.add_child(cue_cross)

	banner = _make_label(true)
	sub_banner = _make_label(false)
	bar_bg = ColorRect.new(); bar_bg.color = Color(1, 1, 1, 0.08); bar_bg.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(bar_bg)
	bar = ColorRect.new(); bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	bar.material = Assets.add_material()
	add_child(bar)
	bar_bg.visible = false; bar.visible = false

	shield_frame = Line2D.new()
	shield_frame.closed = true
	shield_frame.default_color = Color(0.5, 0.9, 1.0, 0.0)
	shield_frame.material = Assets.add_material()
	shield_frame.joint_mode = Line2D.LINE_JOINT_ROUND
	add_child(shield_frame)
	hint_glow = Sprite2D.new()
	hint_glow.texture = Assets.tex["soft"]
	hint_glow.material = Assets.add_material()
	hint_glow.visible = false
	# Above the blocks: their shadow margins would hide a glow drawn underneath.
	hint_glow.z_index = 5
	add_child(hint_glow)

func _make_label(big: bool) -> Label:
	var l := Label.new()
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	l.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	l.modulate.a = 0.0
	l.z_index = 12
	add_child(l)
	return l

# ------------------------------------------------------------------ layout

func set_region(r: Rect2) -> void:
	region = r
	_layout()
	for b in blocks: _place(b, false)

func _layout() -> void:
	var w := region.size.x
	var h := region.size.y
	var top_band := h * 0.13
	var avail_w := w * 0.86
	var avail_h := h - top_band - h * 0.04
	var g_ratio := 0.14
	cell = minf(avail_w / (cols + (cols - 1) * g_ratio), avail_h / (rows + (rows - 1) * g_ratio))
	cell = minf(cell, w * 0.36)
	gap = cell * g_ratio
	var grid := Vector2(cols * cell + (cols - 1) * gap, rows * cell + (rows - 1) * gap)
	var area_top := region.position.y + top_band
	origin = Vector2(region.position.x + (w - grid.x) * 0.5, area_top + (avail_h - grid.y) * 0.5)
	pivot.position = origin + grid * 0.5
	var s := w / 1080.0
	banner.label_settings = Assets.label_settings(int(52 * s), Color.WHITE, Color(0, 0, 0, 0.6), int(6 * s), Color(Skins.accent, 0.55), int(18 * s), false, true)
	sub_banner.label_settings = Assets.label_settings(int(30 * s), Color(0.6, 0.72, 0.85), Color(0, 0, 0, 0.5), int(4 * s), Color(0, 0, 0, 0), 0, true)
	banner.size = Vector2(w, 90 * s); banner.position = Vector2(region.position.x, region.position.y + top_band * 0.12)
	banner.pivot_offset = banner.size * 0.5
	sub_banner.size = Vector2(w, 50 * s); sub_banner.position = Vector2(region.position.x, region.position.y + top_band * 0.12 + 86 * s)
	var bw := w * 0.56
	bar_bg.size = Vector2(bw, 12 * s); bar_bg.position = Vector2(region.position.x + (w - bw) * 0.5, region.position.y + top_band * 0.86)
	bar.position = bar_bg.position; bar.size = bar_bg.size
	var pad := cell * 0.22
	var r := Rect2(origin - Vector2(pad, pad), grid + Vector2(pad, pad) * 2.0)
	var pp := cell * 0.16
	plate.position = origin - Vector2(pp, pp)
	plate.size = grid + Vector2(pp, pp) * 2.0
	plate_style.set_corner_radius_all(int(cell * 0.18))
	plate_style.border_color = Color(Skins.accent, 0.35)
	# HUD corner brackets on the plate (top-left and bottom-right), as one polyline each way.
	var L := cell * 0.32
	var ps := plate.size
	var inset := 6.0
	plate_brackets.default_color = Color(Skins.accent, 0.95)
	plate_brackets.width = maxf(2.0, cell * 0.02)
	plate_brackets.points = PackedVector2Array()
	for child in plate_brackets.get_children(): child.queue_free()
	var tl := Line2D.new(); tl.width = plate_brackets.width; tl.default_color = plate_brackets.default_color
	tl.points = PackedVector2Array([Vector2(inset, inset + L), Vector2(inset, inset), Vector2(inset + L, inset)])
	var br := Line2D.new(); br.width = plate_brackets.width; br.default_color = plate_brackets.default_color
	br.points = PackedVector2Array([Vector2(ps.x - inset, ps.y - inset - L), Vector2(ps.x - inset, ps.y - inset), Vector2(ps.x - inset - L, ps.y - inset)])
	plate_brackets.add_child(tl); plate_brackets.add_child(br)
	shield_frame.width = 6.0 * s
	shield_frame.points = PackedVector2Array([r.position, Vector2(r.end.x, r.position.y), r.end, Vector2(r.position.x, r.end.y)])

func slot_center(s: int) -> Vector2:
	var c := s % cols
	var r := s / cols
	return origin + Vector2(c * (cell + gap) + cell * 0.5, r * (cell + gap) + cell * 0.5)

## Block positions are relative to the pivot (centre of the grid) so spins and flips turn the whole board.
func _local(s: int) -> Vector2:
	return slot_center(s) - pivot.position

func _place(b: Block, animate: bool) -> void:
	b.base_pos = _local(slot_of[b.id])
	if not animate: b.position = b.base_pos

# ------------------------------------------------------------------ frame

func _process(delta: float) -> void:
	t += delta
	for b in blocks:
		b.set_param("t", t)
		if b.moving: continue
		var off := Vector2.ZERO
		if drift and sealed:
			off = Vector2(sin(t * 0.9 + b.drift_phase), cos(t * 0.75 + b.drift_phase * 1.3)) * cell * 0.075
		b.position = b.base_pos + off + b.jolt
	if cue_root.visible:
		cue_ring_mat.set_shader_parameter("progress", timer_frac if timed else 1.0)
		(cue_label.material as ShaderMaterial).set_shader_parameter("t", t)
		if cue_slot >= 0 and cue_slot < id_at.size() and id_at[cue_slot] < blocks.size():
			var b := blocks[id_at[cue_slot]]
			cue_root.position = pivot.position + b.position
	if bar.visible and input_on and timed:
		bar.size.x = bar_bg.size.x * timer_frac

func set_state(st: PackedFloat32Array) -> void:
	if st.size() >= 2:
		timer_frac = st[0]
		var fz := st[1] > 0.5
		if fz != frozen: _set_frozen(fz)

# ------------------------------------------------------------------ input

func _unhandled_input(event: InputEvent) -> void:
	if not visible or blocks.is_empty(): return
	if event is InputEventScreenTouch and event.pressed:
		var p: Vector2 = event.position
		var best := -1
		var best_d := INF
		for b in blocks:
			var c := pivot.position + b.position
			var d := (p - c).length()
			var half := cell * 0.5 * 1.12
			if absf(p.x - c.x) <= half and absf(p.y - c.y) <= half and d < best_d:
				best = b.id; best_d = d
		if best >= 0:
			var b := blocks[best]
			b.press()
			tapped.emit(slot_of[best])
			get_viewport().set_input_as_handled()

# ------------------------------------------------------------------ events

func _ready_board() -> bool:
	return not blocks.is_empty() and blocks.size() == id_at.size() and id_at.size() == cols * rows

func on_event(e: Dictionary) -> void:
	var kind_e := String(e.get("e", ""))
	# Ignore anything that arrives for a board that isn't built (e.g. a late "end" from the previous screen).
	# The release engine skips GDScript bounds checks, so this guard also keeps the game from crashing.
	if kind_e != "phase" and not _ready_board(): return
	match kind_e:
		"phase": _phase(e)
		"reveal": _reveal(e)
		"seal": _seal()
		"swap": _swap(int(e["a"]), int(e["b"]), float(e["ms"]) / 1000.0)
		"spin": _spin(String(e["op"]), float(e["ms"]) / 1000.0, e["slots"])
		"cue": _cue(e)
		"hit": _hit(e)
		"miss": _miss(e)
		"held": _held(e)
		"round": _round(e)
		"echo": _echo(e)
		"flash": _flash(e)
		"count": _count(e)
		"hide": _hide()
		"input": _ev_input(e)
		"blink": _blink(e)
		"peek": _peek(e)
		"freeze": pass
		"shield": _shield(String(e["st"]))
		"hint": _hint(int(e["s"]))
		"clear": _clear(e)
		"won": _won(e)
		"lost": _lost()
		"revive": _revive()

func clear_board(animate := true) -> void:
	_hide_cue()
	_stop_hint()
	for b in blocks:
		if animate:
			var tw := b.create_tween()
			tw.tween_property(b, "scale", Vector2.ZERO, 0.25).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_IN)
			tw.tween_callback(b.queue_free)
		else:
			b.queue_free()
	blocks.clear()
	if plate: plate.visible = false
	sealed = false
	input_on = false
	bar.visible = false; bar_bg.visible = false

func _phase(e: Dictionary) -> void:
	clear_board(false)
	phase_i = int(e["i"]); phase_n = int(e["of"])
	mode = String(e["mode"])
	mods = e.get("mods", [])
	kind = String(e.get("kind", "normal"))
	guided = int(e.get("guided", 0)) == 1
	drift = mods.has("drift")
	cols = int(e["cols"]); rows = int(e["rows"])
	plate.visible = true
	plate.modulate.a = 0.0
	create_tween().tween_property(plate, "modulate:a", 1.0, 0.4)
	var n := cols * rows
	id_at = PackedInt32Array(); slot_of = PackedInt32Array()
	id_at.resize(n); slot_of.resize(n)
	for i in range(n): id_at[i] = i; slot_of[i] = i
	_layout()
	var labels: Array = e.get("labels", [])
	var boss := kind == "boss" or kind == "grand"
	for i in range(n):
		var b := Block.new()
		pivot.add_child(b)
		b.setup(i, cell, skin, 0.12 if boss else 0.0)
		b.set_quality(quality)
		if boss: b.set_param("rim", Color("ffcf5c"))
		b.set_token(labels[i] if i < labels.size() else "", realm["accent"])
		b.set_sealed_now(true)
		blocks.append(b)
		_place(b, false)
		# Drop in from above with a staggered bounce.
		b.moving = true
		var target := b.base_pos
		b.position = target - Vector2(0, region.size.y * 0.55 + randf() * cell)
		b.scale = Vector2.ONE * 0.7
		var tw := b.create_tween()
		tw.tween_interval(0.035 * i)
		tw.tween_property(b, "position", target, 0.5).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
		tw.parallel().tween_property(b, "scale", Vector2.ONE, 0.5).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
		tw.tween_callback(func():
			b.moving = false
			if fx: fx.burst(pivot.position + target + Vector2(0, cell * 0.45), realm["accent"], 0.35, "stardust"))
	var title := _mode_title(mode)
	if phase_n > 1:
		_show_banner("BOSS VAULT" if phase_i == 0 and boss else title, ("RING %d / %d  ·  " % [phase_i + 1, phase_n]) + title if boss else "")
	else:
		_show_banner(title, "")
	if fx: fx.shake(0.15)

func _mode_title(m: String) -> String:
	return {"number": "NUMBER LOCK", "letter": "LETTER LOCK", "glyph": "GLYPH LOCK", "color": "COLOR CLASH", "sum": "SUM LOCK",
		"shuffle": "SHUFFLE", "spin": "SPIN", "echo": "ECHO", "flash": "FLASH GRID", "count": "COUNT UP"}.get(m, m.to_upper())

func _show_banner(text: String, sub: String, color: Color = Color.WHITE) -> void:
	if _banner_tween: _banner_tween.kill()
	banner.text = text
	banner.modulate = Color(color, 0.0)
	sub_banner.text = sub
	banner.scale = Vector2.ONE * 0.6
	_banner_tween = create_tween().set_parallel(true)
	_banner_tween.tween_property(banner, "modulate:a", 1.0, 0.18)
	_banner_tween.tween_property(banner, "scale", Vector2.ONE, 0.35).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
	_banner_tween.tween_property(sub_banner, "modulate:a", 1.0 if sub != "" else 0.0, 0.25)

func _bar_countdown(ms: float, color: Color) -> void:
	if _bar_tween: _bar_tween.kill()
	bar_bg.visible = true; bar.visible = true
	bar.color = color
	bar.size.x = bar_bg.size.x
	if ms > 0:
		_bar_tween = create_tween()
		_bar_tween.tween_property(bar, "size:x", 0.0, ms / 1000.0)

func _reveal(e: Dictionary) -> void:
	var labels: Array = e["labels"]
	var slots: Array = e.get("slots", [])
	for b in blocks:
		if b.id < labels.size(): b.set_token(labels[b.id], realm["accent"])
	if slots.size() == blocks.size():
		for i in range(slots.size()):
			var sl := int(slots[i])
			if sl >= 0 and sl < id_at.size(): slot_of[i] = sl; id_at[sl] = i
	var keep := int(e.get("keep", 0)) == 1
	var reseal := int(e.get("reseal", 0)) == 1
	var i := 0
	for s in range(id_at.size()):
		var bk := _block_at(s)
		if bk: bk.flip(false, 0.34, 0.05 * i + (0.25 if reseal else 0.0))
		i += 1
	sealed = false
	_hide_cue()
	if keep:
		_show_banner("TAP ITS HOME", "Tap the block that owns the number")
	elif reseal:
		_show_banner("NEW LAYOUT!", "Memorise again", Color("ffd234"))
		if fx: fx.flash(realm["accent"], 0.25)
		_bar_countdown(float(e["ms"]) + 450.0, realm["accent"])
	else:
		_show_banner("MEMORISE", "Remember where each symbol lives" if phase_i == 0 else "")
		_bar_countdown(float(e["ms"]) + 450.0, realm["accent"])

func _seal() -> void:
	if _bar_tween: _bar_tween.kill()
	bar.visible = false; bar_bg.visible = false
	var i := 0
	for s in range(id_at.size()):
		var bk := _block_at(s)
		if bk: bk.flip(true, 0.3, 0.035 * i)
		i += 1
	sealed = true
	_show_banner("SEALED", "Find each symbol's home block")
	if fx: fx.shake(0.12)

func _swap(a: int, b: int, dur: float) -> void:
	var ba := _block_at(a)
	var bb := _block_at(b)
	if ba == null or bb == null: return
	var pa := _local(a); var pb := _local(b)
	var lift := (pb - pa).orthogonal().normalized() * cell * 0.55
	ba.moving = true; bb.moving = true
	ba.z_index = 2; bb.z_index = 1
	var tw := create_tween()
	tw.tween_method(func(k: float):
		var e := k * k * (3.0 - 2.0 * k)
		var arc := sin(e * PI)
		ba.position = pa.lerp(pb, e) + lift * arc
		bb.position = pb.lerp(pa, e) - lift * arc
		ba.scale = Vector2.ONE * (1.0 + 0.12 * arc)
		bb.scale = Vector2.ONE * (1.0 - 0.08 * arc), 0.0, 1.0, dur * 0.95)
	tw.tween_callback(func():
		ba.moving = false; bb.moving = false
		ba.z_index = 0; bb.z_index = 0
		ba.scale = Vector2.ONE; bb.scale = Vector2.ONE)
	if fx:
		fx.trail(ba, realm["accent"], dur)
		fx.trail(bb, realm["glow"], dur)
	var ia := id_at[a]; var ib := id_at[b]
	id_at[a] = ib; id_at[b] = ia; slot_of[ib] = a; slot_of[ia] = b
	ba.base_pos = pb; bb.base_pos = pa
	_show_banner("SHUFFLE!", "Keep your eyes on them", Color("ffd234"))

func _spin(op: String, dur: float, slots: Array) -> void:
	for b in blocks:
		b.moving = true
		# The "?" marks would turn with the board and snap back; fade them out for the turn instead.
		if b.qmark: b.create_tween().tween_property(b.qmark, "modulate:a", 0.0, 0.12)
	var tw := create_tween()
	match op:
		"cw90": tw.tween_property(pivot, "rotation", PI * 0.5, dur).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_IN_OUT)
		"cw180": tw.tween_property(pivot, "rotation", PI, dur).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_IN_OUT)
		"cw270": tw.tween_property(pivot, "rotation", -PI * 0.5, dur).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_IN_OUT)
		"fliph": tw.tween_property(pivot, "scale:x", -1.0, dur).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_IN_OUT)
		_: tw.tween_property(pivot, "scale:y", -1.0, dur).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_IN_OUT)
	var squash := create_tween()
	squash.tween_property(pivot, "skew", 0.18, dur * 0.5)
	squash.tween_property(pivot, "skew", 0.0, dur * 0.5)
	tw.tween_callback(func():
		pivot.rotation = 0.0; pivot.scale = Vector2.ONE; pivot.skew = 0.0
		if slots.size() == blocks.size():
			for i in range(slots.size()):
				var sl := int(slots[i])
				if sl >= 0 and sl < id_at.size(): slot_of[i] = sl; id_at[sl] = i
		for b in blocks:
			b.moving = false
			_place(b, false)
			if b.qmark: b.create_tween().tween_property(b.qmark, "modulate:a", 1.0, 0.2)
		if fx: fx.ring(pivot.position, realm["accent"], 1.6, 0.5))
	var names := {"cw90": "TURN RIGHT", "cw180": "UPSIDE DOWN", "cw270": "TURN LEFT", "fliph": "MIRROR FLIP", "flipv": "FLIP OVER"}
	_show_banner(names.get(op, "SPIN"), "Where did they go?", Color("ffd234"))

func _cue_symbol(tok: String, size: float) -> void:
	cue_label.visible = false
	cue_glyph.visible = false
	cue_cross.visible = false
	var parts := tok.split(":")
	var k := parts[0]
	var txt := ""
	var col := Color.WHITE
	var glowc: Color = realm["accent"]
	match k:
		"n": txt = parts[1]
		"l": txt = char(65 + int(parts[1]))
		"g":
			cue_glyph.texture = Assets.glyph(int(parts[1]), size * 0.62)
			var sc := size * 0.6 / cue_glyph.texture.get_width()
			cue_glyph.scale = Vector2(sc, sc)
			(cue_glyph.material as ShaderMaterial).set_shader_parameter("glow_color", glowc)
			cue_glyph.modulate = Color("e9fdff")
			cue_glyph.visible = true
			return
		"w", "i":
			txt = GlyphData.COLOR_NAMES[int(parts[1])]
			col = GlyphData.COLORS[int(parts[2])]
			glowc = Color(0, 0, 0, 0.8)
		"s": txt = parts[1].replace("x", "×").replace("-", "−")
	var fsize := size * (0.56 if txt.length() <= 1 else (0.42 if txt.length() == 2 else (0.3 if txt.length() <= 4 else 0.22)))
	cue_label.text = txt
	cue_label.label_settings = Assets.label_settings(int(fsize), col, Color(0, 0, 0, 0.8), int(size * 0.05), Color(glowc, 0.9), int(size * 0.1))
	cue_label.size = Vector2(size * 1.4, size)
	cue_label.position = -cue_label.size * 0.5
	cue_label.visible = true

func _cue(e: Dictionary) -> void:
	_stop_hint()
	var tok := String(e["t"])
	var nogo := int(e.get("g", 0)) == 1
	var mirror := int(e.get("m", 0)) == 1
	timed = int(e.get("ms", 0)) > 0
	cue_slot = int(e["s"])
	var parts := tok.split("|")
	if nogo: tok = tok.substr(2)
	if parts.size() > 1:
		# Dual cue: both symbols, small, side by side.
		_cue_symbol(parts[0], cell * 0.7)
		cue_label.text = _token_text(parts[0]) + " · " + _token_text(parts[1])
		cue_label.label_settings.font_size = int(cell * 0.3)
		cue_glyph.visible = false
		cue_label.visible = true
		if parts[0].begins_with("g") or parts[1].begins_with("g"):
			cue_label.text = "%s · %s" % [_token_text(parts[0]), _token_text(parts[1])]
	else:
		_cue_symbol(tok, cell)
	var ring_size := cell * 1.32
	cue_ring.size = Vector2(ring_size, ring_size)
	cue_ring.position = -cue_ring.size * 0.5
	var rc: Color = Color("ff3b4e") if nogo else (Color("ffd234") if mirror else realm["accent"])
	cue_ring_mat.set_shader_parameter("color", rc)
	cue_ring_mat.set_shader_parameter("radius", 0.43)
	cue_ring_mat.set_shader_parameter("thickness", 0.028)
	cue_ring_mat.set_shader_parameter("alpha", 1.0 if timed else 0.0)
	if nogo:
		var r := cell * 0.32
		cue_cross.width = cell * 0.07
		cue_cross.points = PackedVector2Array([Vector2(-r, -r), Vector2(r, r), Vector2(0, 0), Vector2(r, -r), Vector2(-r, r)])
		cue_cross.visible = true
	cue_root.visible = true
	cue_root.scale = Vector2.ZERO
	cue_root.modulate.a = 1.0
	if _cue_tween: _cue_tween.kill()
	_cue_tween = create_tween()
	_cue_tween.tween_property(cue_root, "scale", Vector2.ONE * 1.15, 0.12).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
	_cue_tween.tween_property(cue_root, "scale", Vector2.ONE, 0.08)
	var under := _block_at(cue_slot)
	if under:
		under.set_lit(0.25)
		# When symbols are visible (training), hide the one under the cue so they never overlap.
		if under.showing: under.label.modulate.a = 0.0; under.glyph.modulate.a = 0.0
		if under.qmark: under.qmark.modulate.a = 0.0
	if nogo:
		_show_banner("HOLD!", "Don't tap", Color("ff5a6e"))
	elif mirror:
		_show_banner("MIRROR!", "Tap the opposite side", Color("ffd234"))
	elif tok.begins_with("i:"):
		_show_banner("TAP THE INK", "Ignore the word", Color("ff8ad8"))
	elif tok.begins_with("w:"):
		_show_banner("TAP THE WORD", "Ignore the ink")
	elif tok.begins_with("s:"):
		_show_banner("SOLVE IT", "Tap the block with the answer")
	elif parts.size() > 1:
		_show_banner("DOUBLE!", "Left symbol first")
	elif int(e["i"]) == 0 or banner.text in ["SEALED", "SHUFFLE!", "NEW LAYOUT!", "HOLD!", "MIRROR!"] or banner.text.begins_with("TURN") or banner.text.ends_with("FLIP") or banner.text.begins_with("UPSIDE") or banner.text == "FLIP OVER":
		_show_banner("FIND ITS HOME", "%d / %d" % [int(e["i"]) + 1, int(e["n"])])
	else:
		sub_banner.text = "%d / %d" % [int(e["i"]) + 1, int(e["n"])]

func _token_text(tok: String) -> String:
	var p := tok.split(":")
	match p[0]:
		"n": return p[1]
		"l": return char(65 + int(p[1]))
		"g": return GlyphData.NAMES[int(p[1])].to_upper()
	return tok

func _hide_cue(pop := false) -> void:
	if not cue_root.visible: return
	var under := _block_at(cue_slot)
	if under:
		under.set_lit(0.0)
		under.label.modulate.a = 1.0; under.glyph.modulate.a = 1.0
		if under.qmark: under.qmark.modulate.a = 1.0
	if pop:
		if _cue_tween: _cue_tween.kill()
		_cue_tween = create_tween().set_parallel(true)
		_cue_tween.tween_property(cue_root, "scale", Vector2.ONE * 1.5, 0.2)
		_cue_tween.tween_property(cue_root, "modulate:a", 0.0, 0.2)
		_cue_tween.chain().tween_callback(func(): cue_root.visible = false)
	else:
		cue_root.visible = false
	cue_slot = -1

func _block_at(s: int) -> Block:
	if s < 0 or s >= id_at.size(): return null
	var i := id_at[s]
	if i < 0 or i >= blocks.size(): return null
	return blocks[i]

func _world(b: Block) -> Vector2:
	return pivot.position + b.position

func _hit(e: Dictionary) -> void:
	var b := _block_at(int(e["s"]))
	if b == null: return
	var part := int(e.get("part", 0)) == 1
	var combo := int(e.get("c", 0))
	var col: Color = realm["accent"]
	if mode == "echo" or mode == "flash" or mode == "count":
		b.set_lit(1.0, 0.05)
		var tw := b.create_tween(); tw.tween_interval(0.18); tw.tween_callback(func(): b.set_lit(0.0, 0.25))
		if mode == "count" and b.sealed_amount > 0.5: pass
	if part:
		b.bump(0.08)
		if fx: fx.burst(_world(b), col, 0.5)
		return
	_stop_hint()
	_hide_cue(true)
	b.flash(Color(1, 1, 1), 0.35)
	b.bump(0.14)
	var tok := String(e.get("t", ""))
	if sealed and tok != "" and mode != "count":
		b.peek_symbol(0.35)
	if fx:
		var power := 1.0 + minf(combo, 20) * 0.03
		fx.burst(_world(b), col if combo < 10 else realm["glow"], power)
		fx.ring(_world(b), col, 0.7 + minf(combo, 20) * 0.02)
		var p := int(e.get("p", 0))
		if p > 0: fx.popup(_world(b) - Vector2(0, cell * 0.55), "+%d" % p, Color("fff2b0"), 46)
		if combo >= 3 and combo % 1 == 0:
			var x := int(e.get("x", 1))
			var cc: Color = [Color.WHITE, Color("7df2ff"), Color("5cff9d"), Color("ffd234"), Color("ff7af5")][clampi(x - 1, 0, 4)]
			if combo % 5 == 0 or combo == 3:
				fx.popup(Vector2(pivot.position.x, origin.y - cell * 0.35), "COMBO ×%d" % combo, cc, 58, 50, 1.0)
		if combo > 0 and combo % 10 == 0:
			fx.flash(realm["glow"], 0.22)
			fx.shake(0.18)
	if backdrop: backdrop.pulse(0.6 + minf(combo, 10) * 0.04)

func _miss(e: Dictionary) -> void:
	var s := int(e.get("s", -1))
	var ok := int(e.get("ok", -1))
	var reason := String(e.get("r", "wrong"))
	var g := int(e.get("g", 0)) == 1
	var b := _block_at(s)
	if b:
		b.flash(Color("ff2a4a"), 0.45)
		b.shake(cell * 0.12)
	var okb := _block_at(ok)
	if okb and mode != "echo" and mode != "flash" and mode != "count":
		okb.set_lit(1.0)
		if sealed: okb.peek_symbol(0.7)
		var tw := okb.create_tween(); tw.tween_interval(0.9); tw.tween_callback(func(): okb.set_lit(0.0, 0.3))
	var show: Array = e.get("show", [])
	for i in range(show.size()):
		var sb := _block_at(int(show[i]))
		if sb == null: continue
		var tw := sb.create_tween()
		tw.tween_interval(0.12 * i)
		tw.tween_callback(func(): sb.set_lit(1.0, 0.05))
		tw.tween_interval(0.25)
		tw.tween_callback(func(): sb.set_lit(0.0, 0.2))
	if not g: _hide_cue(false)
	var text: String = {"slow": "TOO SLOW", "nogo": "HOLD IT!", "wrong": "MISS"}.get(reason, "MISS")
	if g: text = "TRY AGAIN"
	if fx:
		var at := _world(b) if b else pivot.position
		fx.popup(at - Vector2(0, cell * 0.5), text, Color("ff5a6e"), 56)
		if not g:
			fx.flash(Color("ff1a3a"), 0.3)
			fx.shake(0.35)
	var lives := int(e.get("l", 3))
	if backdrop: backdrop.set_danger(0.7 if (lives == 1 and not g) else 0.0)
	cinematic.emit("heart" if not g else "")

func _held(e: Dictionary) -> void:
	_hide_cue(true)
	if fx:
		fx.popup(pivot.position, "HELD! +%d" % int(e.get("p", 80)), Color("5cff9d"), 60)
		fx.ring(pivot.position, Color("5cff9d"), 1.4)

func _round(e: Dictionary) -> void:
	_hide_cue()
	for b in blocks: b.set_lit(0.0, 0.1)
	var rev := int(e.get("rev", 0)) == 1
	var sub := "Round %d / %d" % [int(e["i"]) + 1, int(e["n"])]
	match mode:
		"echo": _show_banner("REVERSE!" if rev else "WATCH", sub, Color("ffd234") if rev else Color.WHITE)
		"flash": _show_banner("WATCH THE LIGHTS", sub)
		_: _show_banner("COUNT UP", sub)
	input_on = false
	bar.visible = false; bar_bg.visible = false

func _echo(e: Dictionary) -> void:
	var b := _block_at(int(e["s"]))
	if b == null: return
	var dur := float(e.get("ms", 600)) / 1000.0
	b.set_lit(1.0, 0.05)
	b.bump(0.1)
	var tw := b.create_tween(); tw.tween_interval(dur * 0.55); tw.tween_callback(func(): b.set_lit(0.0, dur * 0.3))
	if fx: fx.ring(_world(b), realm["accent"], 0.6, 0.4)

func _flash(e: Dictionary) -> void:
	for s in e["slots"]:
		var b := _block_at(int(s))
		if b: b.set_lit(1.0, 0.1); b.bump(0.06)

func _count(e: Dictionary) -> void:
	var slots: Array = e["slots"]
	for j in range(slots.size()):
		var b := _block_at(int(slots[j]))
		if b == null: continue
		b.set_token("n:%d" % (j + 1), realm["accent"])
		b.flip(false, 0.3, 0.03 * j)

func _hide() -> void:
	for b in blocks:
		b.set_lit(0.0, 0.15)
		if mode == "count" and not b.showing: continue
		if mode == "count" or mode != "flash": b.flip(true, 0.26)

func _ev_input(e: Dictionary) -> void:
	input_on = true
	timed = int(e.get("ms", 0)) > 0
	var rev := int(e.get("rev", 0)) == 1
	match mode:
		"echo": _show_banner("REVERSE IT!" if rev else "YOUR TURN", "Repeat %d steps" % int(e["k"]), Color("ffd234") if rev else Color.WHITE)
		"flash": _show_banner("YOUR TURN", "Tap all %d lights" % int(e["k"]))
		_: _show_banner("1 → %d" % int(e["k"]), "Lowest first")
	if timed:
		bar_bg.visible = true; bar.visible = true
		bar.color = realm["accent"]

func _blink(e: Dictionary) -> void:
	var b := _block_at(int(e["s"]))
	if b == null or not sealed: return
	var ghost := Label.new()
	var tok := String(e["t"])
	ghost.text = _token_text(tok) if not tok.begins_with("g") else "?"
	ghost.label_settings = Assets.label_settings(int(cell * 0.45), Color(1, 1, 1, 0.55), Color(0, 0, 0, 0), 0, Color(realm["glow"], 0.6), int(cell * 0.08))
	ghost.size = Vector2(cell, cell)
	ghost.position = -ghost.size * 0.5
	ghost.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	ghost.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	ghost.modulate.a = 0.0
	b.add_child(ghost)
	var tw := ghost.create_tween()
	tw.tween_property(ghost, "modulate:a", 1.0, 0.08)
	tw.tween_interval(0.22)
	tw.tween_property(ghost, "modulate:a", 0.0, 0.15)
	tw.tween_callback(ghost.queue_free)

func _peek(e: Dictionary) -> void:
	if int(e.get("on", 0)) == 1:
		for b in blocks: b.peek_symbol(1.0, 0.85)
		if fx: fx.flash(Color("9be8ff"), 0.2)

func _set_frozen(on: bool) -> void:
	frozen = on
	for b in blocks: b.set_param("frost", 1.0 if on else 0.0)
	cue_ring_mat.set_shader_parameter("color", Color("9be8ff") if on else realm["accent"])
	if on and fx:
		fx.flash(Color("bff4ff"), 0.3)
		fx.popup(pivot.position, "FROZEN", Color("bff4ff"), 64)

func _shield(st: String) -> void:
	var tw := create_tween()
	if st == "on":
		tw.tween_property(shield_frame, "default_color:a", 0.75, 0.3)
		if fx: fx.popup(pivot.position, "SHIELD UP", Color("9be8ff"), 56)
	else:
		tw.tween_property(shield_frame, "default_color:a", 0.0, 0.25)
		if fx:
			for p in shield_frame.points: fx.burst(p, Color("9be8ff"), 0.6, "sparks")
			fx.popup(pivot.position, "SHIELD SAVED YOU", Color("9be8ff"), 52)

func _hint(s: int) -> void:
	var b := _block_at(s)
	if b == null: return
	hint_glow.visible = true
	hint_glow.position = _world(b)
	hint_glow.modulate = Color(realm["accent"], 0.0)
	var sc := cell / 64.0 * 2.0
	_hint_block = b
	if _hint_tween: _hint_tween.kill()
	_hint_tween = create_tween().set_loops()
	_hint_tween.tween_property(hint_glow, "modulate:a", 0.42, 0.5)
	_hint_tween.parallel().tween_property(hint_glow, "scale", Vector2.ONE * sc, 0.5)
	_hint_tween.parallel().tween_method(func(v: float): if is_instance_valid(b): b.set_param("lit", v), 0.1, 0.85, 0.5)
	_hint_tween.tween_property(hint_glow, "modulate:a", 0.08, 0.5)
	_hint_tween.parallel().tween_property(hint_glow, "scale", Vector2.ONE * sc * 0.75, 0.5)
	_hint_tween.parallel().tween_method(func(v: float): if is_instance_valid(b): b.set_param("lit", v), 0.85, 0.1, 0.5)
	b.bump(0.1)

var _hint_block: Block

func _stop_hint() -> void:
	if _hint_tween: _hint_tween.kill(); _hint_tween = null
	hint_glow.visible = false
	if _hint_block and is_instance_valid(_hint_block): _hint_block.set_param("lit", 0.0)
	_hint_block = null

func _clear(e: Dictionary) -> void:
	_hide_cue()
	_stop_hint()
	input_on = false
	bar.visible = false; bar_bg.visible = false
	var last := int(e.get("last", 0)) == 1
	if last: return
	# A lock ring cracks: blocks burst outward and the plate dims until the next ring drops in.
	_show_banner("RING CRACKED!", "Next ring", Color("ffd234"))
	create_tween().tween_property(plate, "modulate:a", 0.0, 0.45)
	for b in blocks:
		b.moving = true
		var dir := (b.position).normalized()
		if dir == Vector2.ZERO: dir = Vector2.UP
		var tw := b.create_tween().set_parallel(true)
		tw.tween_property(b, "position", b.position + dir * cell * 1.2, 0.45).set_trans(Tween.TRANS_EXPO).set_ease(Tween.EASE_OUT)
		tw.tween_property(b, "scale", Vector2.ONE * 0.2, 0.45)
		tw.tween_property(b, "modulate:a", 0.0, 0.45)
		if fx: fx.burst(_world(b), realm["accent"], 0.7)
	if fx:
		fx.ring(pivot.position, Color("ffd234"), 2.6, 0.7)
		fx.flash(Color("ffd234"), 0.3)
		fx.shake(0.3)

func _won(e: Dictionary) -> void:
	_hide_cue()
	_show_banner("VAULT CRACKED!", "", Color("ffd234"))
	var i := 0
	for s in range(id_at.size()):
		var b := _block_at(s)
		if b == null: continue
		var tw := b.create_tween()
		tw.tween_interval(0.05 * i)
		tw.tween_callback(func():
			b.flip(false, 0.28)
			b.set_lit(1.0, 0.1)
			if fx: fx.burst(_world(b), realm["accent"], 0.6, "stardust"))
		i += 1
	if fx:
		fx.flash(Color(1, 0.9, 0.5), 0.35)
		fx.coins(pivot.position, hud_coin_pos, 10)
	if backdrop: backdrop.set_danger(0.0)
	cinematic.emit("won")

func _lost() -> void:
	_hide_cue()
	_show_banner("VAULT LOCKED", "Out of hearts", Color("ff5a6e"))
	for b in blocks:
		b.flash(Color("ff2a4a"), 0.6)
		b.moving = true
		var tw := b.create_tween()
		tw.tween_interval(randf() * 0.2)
		tw.tween_property(b, "rotation", randf_range(-0.35, 0.35), 0.5)
		tw.parallel().tween_property(b, "position:y", b.position.y + cell * 0.35, 0.5).set_trans(Tween.TRANS_BOUNCE).set_ease(Tween.EASE_OUT)
		tw.parallel().tween_property(b, "modulate", Color(0.45, 0.45, 0.55), 0.5)
	if fx:
		fx.flash(Color("ff1a3a"), 0.45, 0.6)
		fx.shake(0.6)
	cinematic.emit("lost")

func _revive() -> void:
	for b in blocks:
		b.moving = false
		b.rotation = 0.0
		b.modulate = Color.WHITE
		_place(b, false)
	_show_banner("SECOND CHANCE!", "Back in the vault", Color("5cff9d"))
	if backdrop: backdrop.set_danger(0.0)
	if fx:
		fx.flash(Color("5cff9d"), 0.3)
		fx.ring(pivot.position, Color("5cff9d"), 2.2)

func set_skin(id: String) -> void:
	skin = Skins.get_skin(id)
	for b in blocks: b.apply_skin(skin)

func set_realm(r: Dictionary) -> void:
	realm = r
	_layout()

func set_quality(q: float) -> void:
	quality = q
	for b in blocks: b.set_quality(q)
