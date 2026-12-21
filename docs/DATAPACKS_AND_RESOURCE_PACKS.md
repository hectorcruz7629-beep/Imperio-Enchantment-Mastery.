# Add-ons with datapacks and resource packs

Imperio is being designed so ordinary content can be extended without an add-on Java mod.

> **Implemented in the current source:** Forge common configuration, equipment tag keys, vanilla item tag definitions, per-ItemStack NBT mastery storage, server-side XP events, and a datapack loader that validates skill-tree JSON.
>
> **Not implemented yet:** the skill unlock/effect engine, the skill-tree GUI, custom resource-icon rendering, item-profile loader, boss-unlock loader and optional compatibility adapters. The datapack loader reads and validates trees, but it does not yet execute their node effects.

## 1. Add a modded weapon through an item tag

Imperio uses standard Minecraft item tags to classify equipment. The tag keys are declared in Java and base JSON tag files for vanilla items are included in the mod.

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

Replace `yourweaponmod:your_custom_sword` with the exact registry ID of the weapon from the installed mod. `replace: false` appends your entry to the built-in values.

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

An item may belong to multiple tags. Items that receive individual mastery XP must currently have stack size one; stackable weapons are skipped until a safe split/instance policy is added.

### Current XP sources

- Direct melee damage: the active tagged melee weapon gains XP based on final damage.
- Bow/crossbow release: the tagged ranged item gains configurable XP when released with ammunition.
- Block breaking: the active tagged tool gains configurable XP per block broken.
- Damage received: each tagged armor piece worn by the player gains XP based on final damage.

All sources use the global multiplier, and action-specific base values are configurable:

| Config key | Default | Meaning |
|---|---:|---|
| `experience.meleeXpPerDamage` | `1.0` | Base XP per point of final melee damage. |
| `experience.rangedXpPerShot` | `1.0` | Base XP per successful bow/crossbow release. |
| `experience.toolXpPerBlock` | `1.0` | Base XP per block broken with a tagged tool. |
| `experience.armorXpPerDamage` | `1.0` | Base XP per point of final damage for each tagged armor piece. |

These are initial balancing values and will be tuned as the progression system develops.

## 2. Skill-tree definitions

The server reload listener reads:

`data/<namespace>/imperio/skill_trees/<tree_id>.json`

For example, the sample file `data/imperio_addon/imperio/skill_trees/sword.json` is loaded as resource ID `imperio_addon:sword`. Its JSON `id` field must match that resource ID.

Schema version 1 includes:

- Tree ID and category: `sword`, `armor`, `bow` or `tool`.
- Nodes with unique IDs, kinds, screen positions, icons and translation keys.
- Costs expressed as mastery XP and minimum item level.
- Requirement arrays and allowlisted effect definitions.
- Connections between existing node IDs.
- Exclusive groups with at least two options; special choice groups with exactly two options.

On datapack reload, Imperio validates each tree. Invalid files are skipped and reported in the server log with the resource ID and reason. A bad tree does not crash the world or prevent valid trees from loading.

**Current limit:** validated tree definitions are stored server-side for future menus and unlock logic. Node effects and player choices are not executed yet.

## 3. Resource packs

Resource packs control presentation only: textures, skill icons, GUI art, fonts and translations.

Planned paths:

- `assets/imperio_enchantment_mastery/textures/gui/` — interface panels and frames.
- `assets/imperio_enchantment_mastery/textures/gui/skill_icons/` — node icons.
- `assets/imperio_enchantment_mastery/lang/es_mx.json` — Spanish (Mexico) translations.
- `assets/imperio_enchantment_mastery/lang/en_us.json` — English translations.

A node definition refers to an icon using a resource location such as `imperio_enchantment_mastery:textures/gui/skill_icons/sword_mastery.png`. The example resource pack includes the folder structure and translation samples. Runtime icon rendering will become active when the GUI is implemented.

A resource pack can change appearance and text. It cannot grant progression, alter costs or unlock skills.

## 4. Configuration

Forge creates `config/imperio-common.toml`.

| Section / key | Default | Purpose |
|---|---:|---|
| `mastery.enabled` | `true` | Enable or disable per-item mastery. |
| `mastery.maxItemLevel` | `100` | Maximum level for an individual item. |
| `mastery.xpMultiplier` | `1.0` | Global multiplier applied to all base XP sources. |
| `experience.meleeXpPerDamage` | `1.0` | Base XP per point of direct melee damage. |
| `experience.rangedXpPerShot` | `1.0` | Base XP per successful bow/crossbow release. |
| `experience.toolXpPerBlock` | `1.0` | Base XP per block broken with a tagged tool. |
| `experience.armorXpPerDamage` | `1.0` | Base XP per point of damage for each tagged armor piece. |
| `content.datapackSkillTreesEnabled` | `true` | Enable the datapack skill-tree loader. |
| `content.tagBasedEquipmentEnabled` | `true` | Allow equipment in Imperio tags to use generic mastery. |

Configuration is for global rules. Datapacks are for content (trees, nodes and item groups). Resource packs are for appearance. Keeping those responsibilities separate makes packs easier to maintain.

## 5. Compatibility promise and limits

A modded item placed in a valid Imperio tag can use generic classification and applicable common XP events without Imperio depending on the weapon mod. Specialized attacks, stances, animations, custom damage systems or unusual equipment slots may still need an optional compatibility adapter. A datapack can classify an item and describe data, but it cannot invent hooks that a different mod does not expose.
