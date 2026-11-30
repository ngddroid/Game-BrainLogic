class_name Skins
## Block skins (same ids as vaultcore Catalog.skins). Colours feed block.gdshader; `skin` picks its pattern.

const ALL := {
	"tactical": {"skin": 10, "a": Color("0b1a2a"), "b": Color("05101c"), "rim": Color("00e5ff"), "glow": Color("00e5ff")},
	"neon": {"skin": 0, "a": Color("1ac8ff"), "b": Color("7a1fe8"), "rim": Color("b8fbff"), "glow": Color("2ee6ff")},
	"frost": {"ink": Color("0b2f66"), "skin": 1, "a": Color("bfefff"), "b": Color("4a8fd8"), "rim": Color("ffffff"), "glow": Color("9be8ff")},
	"molten": {"skin": 2, "a": Color("ff7a1f"), "b": Color("8a1606"), "rim": Color("ffc46b"), "glow": Color("ff6a1a")},
	"gold": {"ink": Color("5a2e00"), "skin": 3, "a": Color("ffe08a"), "b": Color("b07408"), "rim": Color("fff2c4"), "glow": Color("ffc93d")},
	"holo": {"ink": Color("3a1670"), "skin": 4, "a": Color("9af7ff"), "b": Color("ff9af2"), "rim": Color("ffffff"), "glow": Color("c9a8ff")},
	"circuit": {"skin": 5, "a": Color("0d3b2e"), "b": Color("06201a"), "rim": Color("5cffb0"), "glow": Color("2bff9a")},
	"candy": {"ink": Color("7a0a4a"), "skin": 6, "a": Color("ff8ad8"), "b": Color("ff4f9a"), "rim": Color("ffe3f6"), "glow": Color("ff7ad0")},
	"obsidian": {"skin": 7, "a": Color("1a1428"), "b": Color("08060e"), "rim": Color("b48cff"), "glow": Color("9b5cff")},
	"aurora": {"skin": 8, "a": Color("1fe8b0"), "b": Color("7a3cff"), "rim": Color("d8fff2"), "glow": Color("5cffd0")},
	"galaxy": {"skin": 9, "a": Color("3a1a8a"), "b": Color("0a0a30"), "rim": Color("c8b8ff"), "glow": Color("8a7aff")},
}

## The Tactical skin takes the app theme's accent colour (sent by Kotlin) so tiles match the menus.
static var accent := Color("00e5ff")

static func get_skin(id: String) -> Dictionary:
	var s: Dictionary = ALL.get(id, ALL["tactical"]).duplicate()
	if int(s["skin"]) == 10:
		s["rim"] = accent; s["glow"] = accent
	return s
