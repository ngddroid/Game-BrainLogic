extends SceneTree
## Dev tool: renders the glyph SVGs into one contact sheet PNG.  godot --headless --path . --script res://tools/glyph_sheet.gd -- out.png
func _init() -> void:
	var out: String = OS.get_cmdline_user_args()[0]
	var sheet := Image.create(1600, 400, false, Image.FORMAT_RGBA8)
	sheet.fill(Color(0.12, 0.12, 0.25))
	for i in range(16):
		var svg := FileAccess.get_file_as_string("res://art/glyphs/g%02d.svg" % i)
		var img := Image.new()
		img.load_svg_from_string(svg, 0.7)
		img.convert(Image.FORMAT_RGBA8)
		sheet.blend_rect(img, Rect2i(Vector2i.ZERO, img.get_size()), Vector2i((i % 8) * 200 + 10, (i / 8) * 200 + 10))
	sheet.save_png(out)
	quit()
