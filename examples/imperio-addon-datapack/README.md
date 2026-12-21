# Imperio add-on datapack example

Place this folder (or a ZIP of its contents) in a world's `datapacks` directory.

**Important:** this is a schema example for the planned Imperio data loader. The current scaffold does not yet read the skill-tree JSON. The item tag file uses vanilla's standard tag format, but generic mastery support must also be implemented in Imperio before it has an in-game effect.

## Add your weapon

Edit:

`data/imperio_enchantment_mastery/tags/items/weapons/swords.json`

Add your exact item registry ID, preserving `"replace": false`.

To obtain an ID, enable advanced tooltips with F3+H and inspect the item's registry name, or use the relevant mod documentation.

## Add a skill tree

The sample tree is under:

`data/imperio_addon/imperio/skill_trees/sword.json`

Use unique IDs in your own namespace (here, `imperio_addon`). Consult `../../docs/DATAPACKS_AND_RESOURCE_PACKS.md` for the planned fields and design rules.
