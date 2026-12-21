# Add-ons with datapacks and resource packs

Imperio is being designed so ordinary content can be extended without an add-on Java mod.

> **Implemented in source:** Forge common configuration, equipment tag keys and vanilla tag files, per-ItemStack NBT mastery storage, initial server-side XP events, a datapack tree loader with schema/graph checks and enchantment-registry validation, and a vanilla enchantment catalog/application helper.
>
> **Not implemented yet:** the skill unlock/effect engine, the skill-tree GUI, custom resource-icon rendering, item-profile loader, boss-unlock loader and third-party compatibility adapters. The datapack loader validates definitions; it does not execute their node effects yet.

## 1. Add equipment from another mod

Imperio uses standard Minecraft item tags to classify equipment. A datapack can add a third-party item to a tag without editing Java.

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

Replace the example ID with the exact registry ID of the external item. `replace: false` appends the entry to the built-in values.

### Equipment tag keys

| Tag | Intended items |
|---|---|
| `imperio_enchantment_mastery:weapons/swords` | Swords and sword-like melee weapons |
| `imperio_enchantment_mastery:weapons/heavy` | Heavy melee weapons, greatswords, hammers |
| `imperio_enchantment_mastery:weapons/tridents` | Tridents |
| `imperio_enchantment_mastery:weapons/bows` | Bows |
| `imperio_enchantment_mastery:weapons/crossbows` | Crossbows |
| `imperio_enchantment_mastery:armor/helmets` | Helmets |
| `imperio_enchantment_mastery:armor/chestplates` | Chestplates |
| `imperio_enchantment_mastery:armor/leggings` | Leggings |
| `imperio_enchantment_mastery:armor/boots` | Boots |
| `imperio_enchantment_mastery:armor/elytra` | Elytra |
| `imperio_enchantment_mastery:armor/shields` | Shields |
| `imperio_enchantment_mastery:tools/pickaxes` | Pickaxes |
| `imperio_enchantment_mastery:tools/axes` | Axes |
| `imperio_enchantment_mastery:tools/shovels` | Shovels |
| `imperio_enchantment_mastery:tools/hoes` | Hoes |
| `imperio_enchantment_mastery:tools/shears` | Shears |
| `imperio_enchantment_mastery:tools/fishing_rods` | Fishing rods |

### Current XP sources

- Direct melee damage: tagged melee weapon gains XP based on final damage.
- Bow/crossbow release: tagged ranged weapon gains configurable XP when released with ammunition.
- Block breaking: tagged tool gains configurable XP per block broken.
- Damage received: each tagged wearable armor piece gains XP based on final damage.
- Successful fishing catch: tagged fishing rod gains configurable XP.

Thrown trident damage and shield-block XP require dedicated event integration; tag classification alone does not complete those interactions. Objects with stack size greater than one do not yet receive individual item XP.

## 2. Skill-tree definitions

The server reload listener reads:

`data/<namespace>/imperio/skill_trees/<tree_id>.json`

For example, `data/imperio_addon/imperio/skill_trees/sword.json` is loaded as resource ID `imperio_addon:sword`; its JSON `id` must match.

Schema version 1 includes:
- Tree ID and category: `sword`, `armor`, `bow` or `tool`.
- Nodes with unique IDs, kinds, positions, icons and translation keys.
- Mastery XP and level costs.
- Requirement arrays, allowlisted effects and connections.
- Exclusive groups with at least two options; special groups with exactly two.

Enchantment unlock effects are checked against Forge's enchantment registry. Unknown IDs and levels above the registered enchantment's maximum are rejected during datapack reload. Invalid trees are skipped with an identifiable server log message.

**Current limit:** validated tree definitions are stored server-side, but node effects and player choices are not executed yet.

## 3. Vanilla enchantments first

The first complete enchantment milestone covers all 39 native Minecraft 1.20.1 enchantments. Imperio queries the registry, reads each enchantment's actual properties, validates item acceptance and compatibility, then applies it through native Minecraft enchantment storage. The game continues to execute the original enchantment effect.

See [the full vanilla list and implementation plan](VANILLA_ENCHANTMENT_SUPPORT.md).

## 4. Resource packs

Resource packs control presentation only: textures, skill icons, GUI art, fonts and translations.

Planned paths:
- `assets/imperio_enchantment_mastery/textures/gui/` — interface panels and frames.
- `assets/imperio_enchantment_mastery/textures/gui/skill_icons/` — node icons.
- `assets/imperio_enchantment_mastery/lang/es_mx.json` — Spanish (Mexico).
- `assets/imperio_enchantment_mastery/lang/en_us.json` — English.

A resource pack can change appearance and text. It cannot grant progression, alter costs or unlock skills.

## 5. Configuration

Forge creates `config/imperio-common.toml`. It controls item mastery, maximum level, global XP multiplier and base XP per supported action. Configuration is for global rules; datapacks are for content; resource packs are for appearance.

## 6. Future modded enchantments

After the vanilla milestone is complete, datapacks can describe progression for enchantments registered by other mods. A generic registered enchantment can use the native catalog path when its hooks are sufficient. Special effects may require an optional Java adapter. A datapack cannot invent a behavior hook inside another mod.
