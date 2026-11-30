extends SceneTree
## Desktop preview: plays a scripted vault on the real playfield and saves screenshots.
## godot --path . --resolution 540x1200 --script res://tools/preview.gd -- <out_dir> <scenario>
## Scenarios: point, glyph, color, echo, shuffle, door, menu, realms, skins

var main: Node2D
var out := ""
var scenario := "point"
var timeline: Array = []
var shots: Array = []
var t := 0.0
var shot_i := 0

func _init() -> void:
	var args := OS.get_cmdline_user_args()
	out = args[0] if args.size() > 0 else "/tmp"
	scenario = args[1] if args.size() > 1 else "point"
	main = load("res://main.tscn").instantiate()
	main.set_meta("demo_taps", [])
	main.set_meta("demo_events", [])
	root.add_child(main)
	process_frame.connect(_tick)
	_build()

func ev(at: float, e: Dictionary) -> void: timeline.append([at, e])
func cmd(at: float, c: Dictionary) -> void: timeline.append([at, {"__cmd": c}])
func shot(at: float, name: String) -> void: shots.append([at, name])

func _phase(at: float, mode: String, cols: int, rows: int, labels: Array, mods := [], kind := "normal", i := 0, of := 1) -> void:
	ev(at, {"e": "phase", "i": i, "of": of, "mode": mode, "cols": cols, "rows": rows, "labels": labels, "mods": mods, "kind": kind, "realm": 0, "guided": 0, "visible": 0})

func _build() -> void:
	var game := {"cmd": "game", "token": "t1", "realm": 0, "accent": "#00e5ff", "skin": "tactical", "fx": "sparks", "top": 260, "bottom": 200}
	match scenario:
		"menu":
			cmd(0.1, {"cmd": "menu", "realm": 0})
			shot(1.5, "menu_realm0")
			cmd(1.6, {"cmd": "menu", "realm": 6})
			shot(3.0, "menu_realm6")
		"realms":
			for r in range(10):
				cmd(0.1 + r * 1.2, {"cmd": "menu", "realm": r})
				shot(1.1 + r * 1.2, "realm_%d" % r)
		"skins":
			var ids := ["tactical", "neon", "frost", "molten", "gold", "holo", "circuit", "candy", "obsidian", "aurora", "galaxy"]
			for k in range(ids.size()):
				var at := 0.1 + k * 1.6
				game["skin"] = ids[k]
				game["token"] = "skin%d" % k
				cmd(at, game.duplicate())
				_phase(at + 0.05, "glyph", 2, 2, ["g:0", "g:7", "g:12", "g:14"])
				ev(at + 0.8, {"e": "reveal", "labels": ["g:0", "g:7", "g:12", "g:14"], "slots": [0, 1, 2, 3], "ms": 3000})
				ev(at + 1.25, {"e": "seal"})
				shot(at + 1.6, "skin_" + ids[k])
		"color":
			cmd(0.1, game)
			_phase(0.2, "color", 2, 3, ["c:0", "c:1", "c:2", "c:3", "c:4", "c:5"])
			ev(1.0, {"e": "reveal", "labels": ["c:0", "c:1", "c:2", "c:3", "c:4", "c:5"], "slots": [0, 1, 2, 3, 4, 5], "ms": 3000})
			shot(2.0, "color_reveal")
			ev(2.2, {"e": "seal"})
			ev(3.0, {"e": "cue", "i": 0, "n": 8, "t": "w:0:1", "s": 3, "ms": 3000, "m": 0, "g": 0, "soft": 0})
			shot(3.6, "color_cue")
		"echo":
			cmd(0.1, game)
			_phase(0.2, "echo", 3, 3, [])
			ev(1.0, {"e": "round", "i": 0, "n": 5, "rev": 0, "k": 4})
			ev(1.6, {"e": "echo", "s": 4, "j": 0, "n": 4, "ms": 600})
			ev(2.2, {"e": "echo", "s": 0, "j": 1, "n": 4, "ms": 600})
			shot(2.35, "echo_step")
			ev(2.8, {"e": "input", "mode": "echo", "rev": 0, "k": 4, "ms": 2500})
			shot(3.2, "echo_input")
		"shuffle":
			cmd(0.1, game)
			var lb := ["n:3", "n:1", "n:4", "n:2", "n:6", "n:5"]
			_phase(0.2, "shuffle", 2, 3, lb)
			ev(1.0, {"e": "reveal", "labels": lb, "slots": [0, 1, 2, 3, 4, 5], "ms": 1500})
			ev(2.8, {"e": "seal"})
			ev(3.5, {"e": "swap", "a": 0, "b": 5, "ms": 700})
			shot(3.85, "shuffle_mid")
			ev(4.3, {"e": "swap", "a": 1, "b": 2, "ms": 700})
			ev(5.2, {"e": "cue", "i": 0, "n": 8, "t": "n:3", "s": 2, "ms": 3000, "m": 0, "g": 0, "soft": 0})
			shot(5.8, "shuffle_cue")
		"race":
			# Reproduces a vault switch where the previous screen's "end" arrives after the next vault started.
			cmd(0.1, game)
			_phase(0.2, "echo", 3, 3, [])
			ev(1.0, {"e": "round", "i": 0, "n": 5, "rev": 0, "k": 4})
			ev(1.3, {"e": "echo", "s": 4, "j": 0, "n": 4, "ms": 400})
			var g2 := game.duplicate(); g2["token"] = "t2"
			cmd(1.5, g2)
			var lb := ["n:3", "n:1", "n:4", "n:2", "n:6", "n:5"]
			_phase(1.55, "shuffle", 2, 3, lb)
			cmd(1.6, {"cmd": "end"})
			ev(2.0, {"e": "reveal", "labels": lb, "slots": [0, 1, 2, 3, 4, 5], "ms": 800})
			ev(3.0, {"e": "seal"})
			ev(3.6, {"e": "swap", "a": 0, "b": 5, "ms": 500})
			ev(4.3, {"e": "cue", "i": 0, "n": 8, "t": "n:3", "s": 2, "ms": 3000, "m": 0, "g": 0, "soft": 0})
			ev(4.6, {"e": "hit", "s": 5, "c": 1, "p": 120, "x": 1, "part": 0, "id": 0, "t": "n:3"})
			shot(5.2, "after")
		"hint":
			cmd(0.1, game)
			var lb := ["n:1", "n:2", "n:3", "n:4"]
			_phase(0.2, "number", 2, 2, lb)
			ev(1.0, {"e": "reveal", "labels": lb, "slots": [0, 1, 2, 3], "ms": 0, "keep": 1})
			ev(1.6, {"e": "cue", "i": 0, "n": 4, "t": "n:4", "s": 0, "ms": 0, "m": 0, "g": 0, "soft": 1})
			ev(2.0, {"e": "hint", "s": 3})
			shot(2.5, "glow")
		"door":
			cmd(0.1, game)
			var lb := ["n:2", "n:4", "n:1", "n:3"]
			_phase(0.2, "number", 2, 2, lb)
			ev(1.0, {"e": "reveal", "labels": lb, "slots": [0, 1, 2, 3], "ms": 1000})
			ev(2.4, {"e": "seal"})
			ev(3.2, {"e": "clear", "i": 0, "last": 1})
			ev(3.6, {"e": "won", "stars": 3, "score": 1500})
			shot(4.0, "won_blocks")
			shot(5.0, "door_rings")
			shot(6.05, "door_light")
			shot(6.45, "door_open")
		_:
			cmd(0.1, game)
			var lb := ["g:4", "g:12", "g:0", "g:9", "g:15", "g:7", "g:2", "g:13", "g:10"] if scenario == "glyph" else ["n:7", "n:2", "n:9", "n:4", "n:1", "n:6", "n:3", "n:8", "n:5"]
			_phase(0.2, scenario if scenario == "glyph" else "number", 3, 3, lb)
			shot(0.45, "drop_in")
			ev(1.2, {"e": "reveal", "labels": lb, "slots": [0, 1, 2, 3, 4, 5, 6, 7, 8], "ms": 3000})
			shot(2.2, "memorise")
			ev(2.6, {"e": "seal"})
			shot(3.3, "sealed")
			ev(3.4, {"e": "cue", "i": 0, "n": 12, "t": lb[4], "s": 2, "ms": 3000, "m": 0, "g": 0, "soft": 0})
			shot(4.3, "cue")
			ev(4.5, {"e": "hit", "s": 4, "c": 5, "p": 245, "x": 2, "part": 0, "id": 4, "t": lb[4]})
			shot(4.62, "hit")
			ev(5.4, {"e": "cue", "i": 1, "n": 12, "t": "x:" + lb[1], "s": 6, "ms": 2000, "m": 0, "g": 1, "soft": 0})
			shot(5.9, "nogo")
			ev(6.2, {"e": "cue", "i": 2, "n": 12, "t": lb[7], "s": 0, "ms": 3000, "m": 1, "g": 0, "soft": 0})
			ev(6.8, {"e": "miss", "s": 3, "ok": 7, "l": 1, "r": "wrong", "g": 0})
			shot(6.95, "miss")

func _tick() -> void:
	t += 1.0 / 60.0
	while not timeline.is_empty() and timeline[0][0] <= t:
		var item = timeline.pop_front()
		var e: Dictionary = item[1]
		if e.has("__cmd"): main.apply_command(e["__cmd"])
		else: main.feed([e])
	while not shots.is_empty() and shots[0][0] <= t:
		var s = shots.pop_front()
		var img := root.get_viewport().get_texture().get_image()
		img.save_png("%s/%s_%s.png" % [out, scenario, s[1]])
	if timeline.is_empty() and shots.is_empty():
		quit()
