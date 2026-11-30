extends Node2D
## Entry point of the Godot playfield. Kotlin owns the game (vaultcore VaultRun); this node draws it.
## Bridge: Engine singleton "VaultBridge" (app/.../godot/VaultBridge.kt).

const PROTOCOL := 1

var bridge: Object = null
var backdrop: Backdrop
var decor: Decor
var world: Node2D
var board: Board
var fx: Fx
var door: VaultDoor
var mode := "boot"
var paused := false
var effects := true
var _size := Vector2(540, 1200)
var _door_pending := false
var perf_log := false
var accent := Color("00e5ff")
## Auto quality: if a vault runs under 50 fps for 2 s, refresh the backdrop less and drop the shine.
var _q_t := 0.0
var _q_frames := 0
var low_perf := false
var _perf_t := 0.0
var _perf_frames := 0
var _perf_worst := 0.0
var _game_token := ""

func _ready() -> void:
	Assets.init()
	backdrop = Backdrop.new()
	add_child(backdrop)
	decor = Decor.new()
	add_child(decor)
	world = Node2D.new()
	add_child(world)
	board = Board.new()
	world.add_child(board)
	fx = Fx.new()
	world.add_child(fx)
	board.fx = fx
	board.backdrop = backdrop
	fx.shake_target = world
	door = VaultDoor.new()
	add_child(door)
	board.tapped.connect(_on_tapped)
	board.cinematic.connect(_on_cinematic)
	door.finished.connect(func(): _send_event("door_done"))
	get_viewport().size_changed.connect(_on_resize)
	_on_resize()
	if Engine.has_singleton("VaultBridge"):
		bridge = Engine.get_singleton("VaultBridge")
		bridge.connect("command", _on_command)
		_set_mode("menu")
		await _warmup()
		bridge.hello(PROTOCOL)
	else:
		_set_mode("menu")

func _send_event(name: String) -> void:
	if bridge: bridge.event(name)
	elif has_meta("demo_events"): get_meta("demo_events").append(name)

## Draw every material once behind the menus so shaders compile at boot, not mid-vault.
func _warmup() -> void:
	var holder := Node2D.new()
	holder.position = Vector2(-4000, -4000)
	add_child(holder)
	var b := Block.new(); holder.add_child(b); b.setup(0, 64, Skins.get_skin("neon")); b.set_token("n:1"); b.set_sealed_now(false)
	var g := Block.new(); holder.add_child(g); g.setup(1, 64, Skins.get_skin("neon")); g.set_token("g:3"); g.set_sealed_now(false)
	for sh in ["ring", "glow", "holo", "door"]:
		var r := ColorRect.new(); r.size = Vector2(32, 32)
		var m := ShaderMaterial.new(); m.shader = Assets.shaders[sh]; r.material = m
		holder.add_child(r)
	fx.burst(Vector2(-4000, -4000), Color.WHITE, 0.5)
	for i in range(3): await get_tree().process_frame
	holder.queue_free()

func _on_resize() -> void:
	_size = get_viewport().get_visible_rect().size
	backdrop.resize(_size)
	fx.resize(_size)
	door.resize(_size)
	if decor.items.is_empty() or absf(decor._size.x - _size.x) > 1.0: decor.build(_size, "neon")
	if board.region.size == Vector2(540, 1200) or mode != "game":
		board.set_region(Rect2(Vector2.ZERO, _size))
	if bridge: bridge.viewport(int(_size.x), int(_size.y))

func _set_mode(m: String) -> void:
	mode = m
	var idle := m == "idle"
	OS.low_processor_usage_mode = idle
	RenderingServer.render_loop_enabled = not idle
	Engine.max_fps = 60 if m == "game" else 30
	decor.visible = m == "menu"
	world.visible = m == "game"
	backdrop.set_intensity(1.0 if m == "menu" else 0.75)

func _on_command(json: String) -> void:
	var c = JSON.parse_string(json)
	if typeof(c) != TYPE_DICTIONARY: return
	apply_command(c)

func apply_command(c: Dictionary) -> void:
	match String(c.get("cmd", "")):
		"menu":
			board.clear_board(false)
			door.visible = false
			if c.has("accent"): accent = Color(str(c["accent"])); Skins.accent = accent
			backdrop.set_hud(accent)
			backdrop.set_throttle(1)
			if c.has("skin"): decor.set_skin(String(c["skin"]))
			_set_mode("menu")
			decor.visible = bool(c.get("decor", false))
		"idle":
			_set_mode("idle")
		"game":
			paused = false
			# A new vault (new token) resets the board; the same vault only re-lays it out.
			var token := str(c.get("token", ""))
			var fresh := token != _game_token
			_game_token = token
			if fresh:
				board.clear_board(false)
				door.visible = false
			if c.has("accent"): accent = Color(str(c["accent"])); Skins.accent = accent
			if c.has("realm"):
				backdrop.set_realm(int(c["realm"]), true)
				board.set_realm(backdrop.realm)
			backdrop.set_overlay(0.55)
			backdrop.set_throttle(3 if low_perf else 2)
			if c.has("skin"): board.set_skin(String(c["skin"]))
			if c.has("fx"): fx.style = String(c["fx"])
			fx.accent = backdrop.realm["accent"]
			var top := float(c.get("top", _size.y * 0.15))
			var bottom := float(c.get("bottom", _size.y * 0.12))
			board.set_region(Rect2(0, top, _size.x, _size.y - top - bottom))
			if c.has("coin"): board.hud_coin_pos = Vector2(c["coin"][0], c["coin"][1])
			_set_mode("game")
			if fresh: _send_event("board_ready")
		"end":
			if c.has("token") and str(c["token"]) != _game_token: return
			_game_token = ""
			board.clear_board(true)
			door.visible = false
		"pause": paused = true
		"resume": paused = false
		"scroll":
			backdrop.set_scroll(float(c.get("v", 0.0)))
			if c.has("realm"): backdrop.set_realm(int(c["realm"]))
		"settings":
			perf_log = bool(c.get("perf", false))
			effects = bool(c.get("effects", true))
			fx.effects = effects
			var q := 1.0 if int(c.get("quality", 1)) == 1 else 0.0
			board.set_quality(q)
			backdrop.set_quality(q > 0.5)
		"skin":
			board.set_skin(String(c["id"])); decor.set_skin(String(c["id"]))
		"fx":
			fx.style = String(c["id"])
		"preview_fx":
			fx.style = String(c["id"])
			fx.burst(_size * 0.5, backdrop.realm["accent"], 1.5)

func _on_tapped(slot: int) -> void:
	if bridge and not paused: bridge.tap(slot)
	elif has_meta("demo_taps"): get_meta("demo_taps").append(slot)

func _on_cinematic(kind: String) -> void:
	if kind == "won":
		_door_pending = true
		await get_tree().create_timer(0.75).timeout
		if _door_pending:
			_door_pending = false
			door.play(backdrop.realm["accent"], Color("ffd27a"), fx)
	elif kind == "lost":
		await get_tree().create_timer(0.9).timeout
		_send_event("lost_done")

func feed(events: Array) -> void:
	for e in events:
		if typeof(e) == TYPE_DICTIONARY: board.on_event(e)

func _process(delta: float) -> void:
	if perf_log and bridge and mode != "idle":
		_perf_t += delta; _perf_frames += 1; _perf_worst = maxf(_perf_worst, delta)
		if _perf_t >= 3.0:
			bridge.log("perf %s: fps %.1f, worst frame %.1f ms, draws %d, objects %d" % [mode, _perf_frames / _perf_t, _perf_worst * 1000.0,
				Performance.get_monitor(Performance.RENDER_TOTAL_DRAW_CALLS_IN_FRAME), Performance.get_monitor(Performance.RENDER_TOTAL_OBJECTS_IN_FRAME)])
			_perf_t = 0.0; _perf_frames = 0; _perf_worst = 0.0
	if bridge == null or mode != "game": return
	if not low_perf:
		_q_t += delta; _q_frames += 1
		if _q_t >= 2.0:
			if _q_frames / _q_t < 50.0:
				low_perf = true
				backdrop.set_throttle(3)
				board.set_quality(0.0)
				bridge.log("auto quality: low (%.1f fps)" % (_q_frames / _q_t))
			_q_t = 0.0; _q_frames = 0
	var js: String = bridge.frame(0.0 if paused else delta * 1000.0)
	if js.length() > 2:
		var arr = JSON.parse_string(js)
		if typeof(arr) == TYPE_ARRAY: feed(arr)
	board.set_state(bridge.state())
