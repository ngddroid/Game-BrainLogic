class_name Realms
## The 20 realms (same order as vaultcore Realms.kt): backdrop style, colours and ambient particle look.

const BASE := [
	{"name": "Neon Circuit", "top": Color("0b1033"), "bottom": Color("1a0b3d"), "accent": Color("22e3f0"), "glow": Color("ff3cac"), "mote": "spark"},
	{"name": "Crystal Caverns", "top": Color("0a1a2e"), "bottom": Color("23104a"), "accent": Color("8be9ff"), "glow": Color("b57bff"), "mote": "star"},
	{"name": "Abyss Reef", "top": Color("021a2b"), "bottom": Color("003d4d"), "accent": Color("2bf5c8"), "glow": Color("3da8ff"), "mote": "bubble"},
	{"name": "Solar Forge", "top": Color("2a0a06"), "bottom": Color("4a1804"), "accent": Color("ffb238"), "glow": Color("ff5a1f"), "mote": "ember"},
	{"name": "Frost Core", "top": Color("06142b"), "bottom": Color("0f2e4f"), "accent": Color("bff4ff"), "glow": Color("6fc7ff"), "mote": "snow"},
	{"name": "Jade Ruins", "top": Color("051a12"), "bottom": Color("0f3320"), "accent": Color("5cff9d"), "glow": Color("ffe066"), "mote": "leaf"},
	{"name": "Nebula Drift", "top": Color("0a0420"), "bottom": Color("2a0a3f"), "accent": Color("ff7af5"), "glow": Color("7a8cff"), "mote": "star"},
	{"name": "Candy Lab", "top": Color("2a0a2a"), "bottom": Color("4a1542"), "accent": Color("ff8ad8"), "glow": Color("7df2ff"), "mote": "bubble"},
	{"name": "Mirage Dunes", "top": Color("2b1506"), "bottom": Color("4a2a0c"), "accent": Color("ffd27a"), "glow": Color("ff8a5c"), "mote": "dust"},
	{"name": "Shadow Temple", "top": Color("0a0a14"), "bottom": Color("1f0a1a"), "accent": Color("ff4d6d"), "glow": Color("b38cff"), "mote": "ember"},
]

static func get_realm(i: int) -> Dictionary:
	var b: Dictionary = BASE[i % 10].duplicate()
	b["style"] = i % 10
	b["overdrive"] = 1.0 if i >= 10 else 0.0
	if i >= 10:
		b["top"] = (b["top"] as Color).darkened(0.4)
		b["bottom"] = (b["bottom"] as Color).darkened(0.4)
		var a: Color = b["accent"]
		b["accent"] = b["glow"]
		b["glow"] = a
	return b
