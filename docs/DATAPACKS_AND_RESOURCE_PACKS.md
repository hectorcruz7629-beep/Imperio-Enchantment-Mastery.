# Add-ons with datapacks and resource packs

Imperio is intended to be extensible without requiring add-on Java mods for ordinary content. The long-term content API is data-driven.

> **Current implementation status:** Forge common configuration is implemented. Item-tag files and the sample add-on folders are examples of the intended format. The skill-tree JSON loader, node effects, boss-unlock loader and runtime resource-icon rendering are planned and are **not active in this scaffold yet**. Do not treat the example JSON as functional until the corresponding loader lands.

## 1. Add a modded weapon through an item tag

Imperio will classify generic equipment through standard Minecraft item tags. A datapack can extend a tag without editing Imperio's JAR.

For a sword, create:

`data/imperio_enchantment_mastery/tags/items/weapons/swords.json`

```json
{
  "replace": false,
  "values": [
    "minecraft:diamond_sword",
    "yourweaponmod:your_custom_sword"
  ]
}
```

Replace `yourweaponmod:your_custom_sword` with the exact registry ID of the weapon from the installed mod. The `replace: false` field allows datapacks to add entries instead of replacing the built-in tag.

Planned tag families:

| Tag | Intended items |
|---|---|
| `imperio_enchantment_mastery:weapons/swords` | Swords and sword-like melee weapons |
| `imperio_enchantment_mastery:weapons/heavy` | Heavy melee weapons, greatswords, hammers |
| `imperio_enchantment_mastery:weapons/bows` | Bows and bow-like ranged weapons |
| `imperio_enchantment_mastery:weapons/crossbows` | Crossbows and crossbow-like weapons |
| `imperio_enchantment_mastery:armor/helmets` | Helmets |
| `imperio_enchantment_mastery:armor/chestplates` | Chestplates |
| `imperio_enchantment_mastery:armor/leggings` | Leggings |
| `imperio_enchantment_mastery:armor/boots` | Boots |
| `imperio_enchantment_mastery:tools/pickaxes` | Pickaxes |
| `imperio_enchantment_mastery:tools/axes` | Axes |
| `imperio_enchantment_mastery:tools/shovels` | Shovels |
| `imperio_enchantment_mastery:tools/hoes` | Hoes |

An item may belong to more than one functional tag where that makes sense. If an item has unusual behavior, a tag can grant generic mastery but cannot automatically translate its special combat mechanics into Imperio effects.

## 2. Skill-tree definitions

Planned datapack directory:

`data/<namespace>/imperio/skill_trees/<tree_id>.json`

Each tree will declare an identifier, equipment category, nodes, edges, costs, requirements, icons and effect definitions. Nodes will support normal unlocks, exclusive choices and special two-way choices. The server validates every selection.

The example at `examples/imperio-addon-datapack/data/imperio_addon/imperio/skill_trees/sword.json` documents the proposed version-1 schema. It is a design sample, not yet read by the game.

### Design rules for datapack authors

- Every tree and node needs a stable namespaced ID.
- Nodes should have a translated title and description key; avoid hard-coded display text.
- Costs and requirements must be visible in the tooltip before the player selects a node.
- Exclusive choice groups must identify all mutually exclusive nodes.
- Effects must use an allowlisted effect type. Arbitrary command execution or arbitrary Java class names will not be accepted.
- Unknown fields, invalid IDs, missing icons and impossible graph references should produce clear datapack-reload errors, not crash the world.
- The server is authoritative. A client-side resource pack cannot grant progression or change costs.

## 3. Resource packs

Resource packs will control presentation only: textures, skill icons, GUI art, fonts and translations.

Planned paths in a resource pack:

- `assets/imperio_enchantment_mastery/textures/gui/` — interface panels and frames.
- `assets/imperio_enchantment_mastery/textures/gui/skill_icons/` — node icons.
- `assets/imperio_enchantment_mastery/lang/es_mx.json` — Spanish (Mexico) translations.
- `assets/imperio_enchantment_mastery/lang/en_us.json` — English translations.

A node's datapack definition will refer to an icon using a resource location such as `imperio_enchantment_mastery:textures/gui/skill_icons/sword_mastery.png`. A resource pack can replace that image while leaving the skill tree's rules unchanged.

## 4. Configuration

Forge creates `config/imperio-common.toml`. The current settings cover:

- Enable or disable item mastery.
- Maximum mastery level per item.
- Experience multiplier.
- Enable datapack-provided skill trees.
- Enable modded equipment added through Imperio tags.

Configuration is for global rules. Datapacks are for content (trees, nodes, item groups and boss requirements). Resource packs are for appearance. Keeping those responsibilities separate makes packs easier to maintain.

## 5. Compatibility promise and limits

Any modded item with a valid tag/profile can participate in generic item progression without Imperio depending on that weapon mod. Specialized attacks, stances, animations, custom damage systems or unusual equipment slots may need an optional compatibility adapter. A datapack can classify an item and describe data, but it cannot invent hooks that a different mod does not expose.
