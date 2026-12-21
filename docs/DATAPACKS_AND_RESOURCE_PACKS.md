# Add-ons with datapacks and resource packs

Imperio is being designed so ordinary content can be extended without an add-on Java mod.

> **Current implementation status:** Forge common configuration, the equipment tag API and per-ItemStack mastery storage helpers are implemented. The datapack skill-tree loader, runtime XP-award events, node effects, boss-unlock loader, profiles and resource-icon rendering are still planned. The example tree JSON documents the target format; it is not loaded by the game yet.

## 1. Add a modded weapon through an item tag

Imperio uses standard Minecraft item tags to classify equipment. The tag keys are declared in Java and the base JSON tag files are included in the mod.

For a sword, create or extend:

`data/imperio_enchantment_mastery/tags/items/weapons/swords.json`

```json
{
  "replace": false,
  "values": [
    "yourweaponmod:your_custom_sword"
  ]
}
```

Replace `yourweaponmod:your_custom_sword` with the exact registry ID of the weapon from the installed mod. The `replace: false` field appends your entry to Imperio's built-in values.

### Equipment tag keys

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

An item may belong to more than one tag. The current Java helper can check whether a stack belongs to any of these categories. XP-award gameplay events and the full user-facing progression are not wired yet.

## 2. Skill-tree definitions

Planned datapack directory:

`data/<namespace>/imperio/skill_trees/<tree_id>.json`

Each tree will declare an identifier, equipment category, nodes, edges, costs, requirements, icons and allowlisted effect definitions. Nodes will support normal unlocks, exclusive choices and special two-way choices. The server validates every selection.

The example at `examples/imperio-addon-datapack/data/imperio_addon/imperio/skill_trees/sword.json` documents the proposed version-1 schema. It is a design sample, not yet read by the game.

### Design rules for datapack authors

- Every tree and node needs a stable namespaced ID.
- Nodes should have translated title and description keys; avoid hard-coded display text.
- Costs and requirements must be visible before the player selects a node.
- Exclusive choice groups must identify all mutually exclusive nodes.
- Effects must use an allowlisted effect type. Arbitrary command execution or arbitrary Java class names will not be accepted.
- Unknown fields, invalid IDs, missing icons and impossible graph references should produce clear reload errors, not crash the world.
- The server is authoritative. A client-side resource pack cannot grant progression or change costs.

## 3. Resource packs

Resource packs control presentation only: textures, skill icons, GUI art, fonts and translations.

Planned paths:

- `assets/imperio_enchantment_mastery/textures/gui/` — interface panels and frames.
- `assets/imperio_enchantment_mastery/textures/gui/skill_icons/` — node icons.
- `assets/imperio_enchantment_mastery/lang/es_mx.json` — Spanish (Mexico) translations.
- `assets/imperio_enchantment_mastery/lang/en_us.json` — English translations.

A node's datapack definition will refer to an icon using a resource location such as `imperio_enchantment_mastery:textures/gui/skill_icons/sword_mastery.png`. Resource packs can replace that image without changing gameplay rules.

## 4. Configuration

Forge creates `config/imperio-common.toml`. The current settings are:

| Section / key | Default | Purpose |
|---|---:|---|
| `mastery.enabled` | `true` | Enable or disable per-item mastery. |
| `mastery.maxItemLevel` | `100` | Maximum level for an individual item. |
| `mastery.xpMultiplier` | `1.0` | Multiplier for mastery XP supplied by gameplay events. |
| `content.datapackSkillTreesEnabled` | `true` | Master switch for datapack-provided skill trees once the loader is implemented. |
| `content.tagBasedEquipmentEnabled` | `true` | Allow equipment in Imperio tags to be classified for mastery. |

Configuration is for global rules. Datapacks are for content (trees, nodes, item groups and boss requirements). Resource packs are for appearance. Keeping those responsibilities separate makes packs easier to maintain.

## 5. Compatibility promise and limits

A modded item placed in a valid Imperio tag can be classified without Imperio depending on the weapon mod. When the gameplay layer is complete, it will use the generic item mastery path. Specialized attacks, stances, animations, custom damage systems or unusual equipment slots may still need an optional compatibility adapter. A datapack can classify an item and describe data, but it cannot invent hooks that a different mod does not expose.
