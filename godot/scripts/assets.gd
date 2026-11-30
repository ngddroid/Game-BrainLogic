class_name Assets
## Fonts, glyph textures and particle sprites, all built at boot from code (no image files to ship).

static var font: Font
static var font_ui: FontVariation
static var font_wide: FontVariation
static var tex := {}
static var _glyphs := {}
static var shaders := {}
static var loaded := false

const SVG_HEAD := "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 100 100\" width=\"100\" height=\"100\">"

static func init() -> void:
	if loaded: return
	# Orbitron (display, variable weight) and Chakra Petch (labels), both SIL OFL.
	var orb: FontFile = load("res://fonts/orbitron.ttf")
	orb.multichannel_signed_distance_field = true
	orb.msdf_pixel_range = 16
	var fv := FontVariation.new()
	fv.base_font = orb
	fv.variation_opentype = {TextServerManager.get_primary_interface().name_to_tag("wght"): 900}
	font = fv
	font_wide = FontVariation.new()
	font_wide.base_font = orb
	font_wide.variation_opentype = {TextServerManager.get_primary_interface().name_to_tag("wght"): 800}
	font_wide.spacing_glyph = 3
	var chakra: FontFile = load("res://fonts/chakrapetch_bold.ttf")
	chakra.multichannel_signed_distance_field = true
	font_ui = FontVariation.new()
	font_ui.base_font = chakra
	font_ui.spacing_glyph = 2
	for s in ["backdrop", "block", "ring", "glow", "holo", "glyph", "door"]:
		shaders[s] = load("res://shaders/%s.gdshader" % s)
	tex["soft"] = _radial(64, 1.6)
	tex["hard"] = _radial(64, 6.0)
	tex["star"] = svg(SVG_HEAD + "<path fill=\"#fff\" d=\"M50 2 L61 39 L98 50 L61 61 L50 98 L39 61 L2 50 L39 39 Z\"/></svg>", 0.64)
	tex["star5"] = svg(SVG_HEAD + "<path fill=\"#fff\" d=\"" + GlyphData.PATHS[0] + "\"/></svg>", 0.64)
	tex["petal"] = svg(SVG_HEAD + "<path fill=\"#fff\" d=\"M50 4 C78 26 78 74 50 96 C22 74 22 26 50 4 Z\"/></svg>", 0.5)
	tex["bubble"] = svg(SVG_HEAD + "<circle cx=\"50\" cy=\"50\" r=\"42\" fill=\"#ffffff22\" stroke=\"#fff\" stroke-width=\"7\"/><circle cx=\"36\" cy=\"34\" r=\"9\" fill=\"#fff\"/></svg>", 0.6)
	tex["square"] = svg(SVG_HEAD + "<rect x=\"14\" y=\"14\" width=\"72\" height=\"72\" fill=\"#fff\"/></svg>", 0.3)
	tex["spark"] = svg(SVG_HEAD + "<ellipse cx=\"50\" cy=\"50\" rx=\"9\" ry=\"46\" fill=\"#fff\"/></svg>", 0.5)
	tex["leaf"] = svg(SVG_HEAD + "<path fill=\"#fff\" d=\"" + GlyphData.PATHS[5] + "\"/></svg>", 0.4)
	tex["snow"] = svg(SVG_HEAD + "<g stroke=\"#fff\" stroke-width=\"9\" stroke-linecap=\"round\"><path d=\"M50 8 V92 M14 29 L86 71 M14 71 L86 29\"/></g></svg>", 0.4)
	tex["coin"] = svg(SVG_HEAD + "<circle cx=\"50\" cy=\"50\" r=\"46\" fill=\"#b8740a\"/><circle cx=\"50\" cy=\"46\" r=\"42\" fill=\"#ffd23d\"/>" +
		"<circle cx=\"50\" cy=\"46\" r=\"30\" fill=\"none\" stroke=\"#f5a623\" stroke-width=\"6\"/><path fill=\"#fff6c8\" d=\"M50 26 L56 42 L72 46 L56 50 L50 66 L44 50 L28 46 L44 42 Z\"/></svg>", 0.8)
	tex["heart"] = svg(SVG_HEAD + "<path fill=\"#fff\" d=\"" + GlyphData.PATHS[14] + "\"/></svg>", 0.6)
	loaded = true

static func svg(src: String, scale: float) -> ImageTexture:
	var img := Image.new()
	img.load_svg_from_string(src, scale)
	img.generate_mipmaps()
	return ImageTexture.create_from_image(img)

static func _radial(size: int, hardness: float) -> ImageTexture:
	var img := Image.create(size, size, true, Image.FORMAT_RGBA8)
	var c := Vector2(size, size) * 0.5
	for y in range(size):
		for x in range(size):
			var r := (Vector2(x + 0.5, y + 0.5) - c).length() / (size * 0.5)
			var a := pow(clampf(1.0 - r, 0.0, 1.0), hardness)
			img.set_pixel(x, y, Color(1, 1, 1, a))
	img.generate_mipmaps()
	return ImageTexture.create_from_image(img)

## Glyph [i] as a white texture about [px] pixels wide (bucketed so we keep a few sizes only).
static func glyph(i: int, px: float) -> Texture2D:
	var bucket := 64
	while bucket < px and bucket < 512: bucket *= 2
	var key := "%d_%d" % [i, bucket]
	if _glyphs.has(key): return _glyphs[key]
	var t := svg(SVG_HEAD.replace("width=\"100\" height=\"100\"", "width=\"%d\" height=\"%d\"" % [bucket, bucket]) +
		"<path fill=\"#fff\" fill-rule=\"evenodd\" d=\"" + GlyphData.PATHS[i] + "\"/></svg>", 1.0)
	_glyphs[key] = t
	return t

static func label_settings(size: int, color: Color, outline: Color, outline_px: int, glow: Color = Color(0, 0, 0, 0), glow_px: int = 0, ui := false, wide := false) -> LabelSettings:
	var s := LabelSettings.new()
	s.font = font_ui if ui else (font_wide if wide else font)
	s.font_size = size
	s.font_color = color
	s.outline_size = outline_px
	s.outline_color = outline
	if glow_px > 0:
		s.shadow_size = glow_px
		s.shadow_color = glow
		s.shadow_offset = Vector2.ZERO
	return s

static func add_material() -> CanvasItemMaterial:
	var m := CanvasItemMaterial.new()
	m.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
	return m
