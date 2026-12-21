# Imperio add-on resource pack example

Place this folder (or a ZIP of its contents) in the world's `resourcepacks` directory and enable it in Minecraft.

This sample demonstrates where to override Imperio's GUI translations and where custom skill icons will live.

## Translation files

- `assets/imperio_enchantment_mastery/lang/es_mx.json`
- `assets/imperio_enchantment_mastery/lang/en_us.json`

Use the exact translation keys requested by the version of Imperio you are targeting. Keys in this example are illustrative until the UI screens are implemented.

## Skill icons

Add PNG files under:

`assets/imperio_enchantment_mastery/textures/gui/skill_icons/`

Then reference them from a skill-tree node's `icon` resource location, for example:

`imperio_enchantment_mastery:textures/gui/skill_icons/duelist.png`

A resource pack changes visuals only. It cannot grant skills, change costs, unlock enchantments or modify server progression.
