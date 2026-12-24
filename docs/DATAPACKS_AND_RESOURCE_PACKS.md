# Datapacks, materials and resource packs

Imperio separates game progression from presentation:

- **Forge code** connects the enchanting table, tree UI, anvil and registered enchantments.
- **Datapacks** define equipment categories, enchantment nodes, progression ranks, requirements and material costs.
- **Resource packs** customize GUI art, icons and localization without changing progression rules.

## 1. Player flow

1. Interact with an enchanting table while holding the compatible item in your main hand. Imperio opens its skill-tree interface for that item.
2. Select a node and unlock it by paying its configured exploration materials. Prerequisites are checked by the server.
3. After unlocking an enchantment node, use **Enchant at Table** to apply its first real rank to the held item. This table action consumes 1 lapis lazuli from the player's inventory and 1 experience level (creative mode is exempt).
4. To earn a higher rank, use the same node again in the tree and pay its configured rank-up materials.
5. Combine an enchanted book with the already-enchanted item in an anvil. Imperio allows the upgrade only if the item's exact node is unlocked and its earned rank covers the target book level. The anvil does not consume exploration materials; it uses vanilla anvil XP and repair-cost behavior.
6. The anvil cannot apply the first copy of an enchantment. The enchanting-table action must apply that enchantment first.

Enchanted books remain vanilla items. A book obtained from a librarian, structure chest, mob drop, fishing or another mod cannot bypass the mastery tree or the table-first rule: the item must already contain the enchantment, its exact node must be unlocked, and the requested rank must have been earned. Normal librarian enchanted-book trades are restricted to master level in the built-in setup. A Forge global loot modifier removes 70% of enchanted-book stacks rolled from loot tables by default, affecting chest and entity loot without replacing each mod's individual loot tables. Its `remove_chance` is configurable in `data/imperio_enchantment_mastery/loot_modifiers/enchanted_book_scarcity.json` or by a datapack override.

Weapon-use experience is no longer a requirement for node unlocks or upgrades. Per-item domain data may still be recorded as secondary information, but exploration materials control the progression loop.

## 2. Add equipment from another mod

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

Guns, staffs, wands and other custom weapon families should be assigned with explicit tags or item profiles. Generic detection cannot infer every mod's custom firing or spell-casting behavior without an adapter.

### Datapack-defined item profiles (custom categories)

A datapack can map individual registered items or item tags to any tree ID. This is how add-ons create new families such as greatswords, firearms, spell staffs or relics without editing Java.

File path:

`data/<namespace>/imperio/item_profiles/<profile>.json`

Example:

```json
{
  "id": "my_addon:greatswords",
  "tree": "my_addon:greatsword",
  "items": [
    "my_weapon_mod:ancient_greatsword"
  ],
  "item_tags": [
    "my_weapon_mod:greatswords"
  ],
  "priority": 20
}
```

- `id` must match the profile resource location.
- `tree` points to a loaded skill tree, which may live in another namespace.
- `items` lists exact item registry IDs.
- `item_tags` lists item tag IDs (without a leading `#`).
- `priority` is optional; higher values are checked first when several profiles match.

The profile's tree is used consistently by the client display, server-side node unlocks, enchanting-table application and anvil book-upgrade checks. Exact item matches and tag matches are evaluated in priority order. If no profile matches, Imperio falls back to its built-in vanilla equipment families.

The linked tree still lives at `data/<tree_namespace>/imperio/skill_trees/<tree_path>.json`. Its top-level `category` is an arbitrary non-empty label used for organization; it is no longer limited to the built-in families.

Built-in equipment is split into distinct trees: `sword`, `axe`, `pickaxe`, `shovel`, `hoe`, `shears`, `fishing_rod`, `armor`, `bow`, `crossbow`, `trident` and `elytra`. The older `tool` tree remains as a compatibility fallback, but no longer contains fishing-rod or axe-combat nodes. The vanilla axe tree contains digger enchantments plus its Java 1.20.1 anvil-compatible combat enchantments; it never contains Luck of the Sea or Lure.

## 3. Skill-tree schema version 2

The server reload listener reads:

`data/<namespace>/imperio/skill_trees/<tree_id>.json`

For example, `data/imperio_addon/imperio/skill_trees/sword.json` is loaded as resource ID `imperio_addon:sword`; its JSON `id` must match.

Schema version 2 supports one node per enchantment, named branches and explicit directional connections. The `category` field is a free-form non-empty label. Built-in trees use `sword`, `axe`, `pickaxe`, `shovel`, `hoe`, `shears`, `fishing_rod`, `armor`, `bow`, `crossbow`, `trident`, `elytra` and the legacy `tool` fallback, while add-ons can define any other category and map equipment to it with an item profile. A node defines the first permitted rank, the maximum rank, prerequisites, and material costs for unlocking and improving that rank. Unlocking a node does not apply the enchantment by itself: the table action applies its first permitted rank, and an enchanted book at the anvil applies a later rank only after it has been earned.

```json
{
  "schema_version": 2,
  "id": "imperio_addon:sword",
  "category": "sword",
  "nodes": [
    {
      "id": "imperio_addon:sword/sharpness",
      "kind": "normal",
      "rarity": "common",
      "position": { "x": 0, "y": -3 },
      "icon": "minecraft:textures/item/enchanted_book.png",
      "title": "node.imperio_addon.sword.sharpness.title",
      "description": "node.imperio_addon.sword.sharpness.description",
      "enchantment": "minecraft:sharpness",
      "initial_level": 1,
      "max_level": 5,
      "cost": {
        "materials": [
          { "item": "minecraft:lapis_lazuli", "count": 4 },
          { "item": "minecraft:amethyst_shard", "count": 2 }
        ]
      },
      "upgrade_costs": [
        {
          "level": 2,
          "materials": [
            { "item": "minecraft:lapis_lazuli", "count": 6 },
            { "item": "minecraft:blaze_powder", "count": 2 }
          ]
        }
      ],
      "requirements": []
    }
  ],
  "connections": []
}
```

Fields:

- `enchantment`: registered enchantment ID.
- `initial_level`: first permitted enchantment rank after unlocking the node.
- `max_level`: configured rank ceiling for this tree. Optional Apotheosis support can raise the effective ceiling when Apotheosis is installed and configured.
- `cost.materials`: items consumed to unlock the node.
- `upgrade_costs`: cost to raise the permitted rank to the listed level.
- `application_costs`: legacy schema field accepted for compatibility but ignored. The table's first application uses 1 lapis lazuli and 1 experience level; anvil upgrades consume no mastery materials.
- `requirements`: prerequisite nodes, item tags, exact items or player-level checks. `node_unlocked` requires one exact node; `node_unlocked_any` requires at least one node from its `nodes` array.

Each material entry contains a registered item ID and a positive count. If an Apotheosis-configured rank has no explicit datapack cost, Imperio uses its fallback exploration-material cost. Datapacks should define explicit costs when an add-on needs a different economy.

Progression is sequential when a node requires `node_unlocked`: unlock the preceding node first. After the first rank has actually been applied at the enchanting table, clicking an already unlocked enchantment node improves that item's permitted rank; it does not apply another copy of the enchantment. Nodes in the same `choice_group` are mutually exclusive and must be presented as alternatives, not as prerequisites for one another. Use `node_unlocked_any` when a later node should accept any one of several valid branch endings.

The legacy schema version 1 remains readable for existing add-on datapacks, but its old mastery XP/level costs do not define new material progression. New trees should use version 2.

## 4. Material economy

The built-in trees use exploration resources such as lapis lazuli, amethyst shards, blaze powder, ender pearls and echo shards. Costs rise with rarity and rank. The exact item IDs and counts live in datapack JSON, so a modpack can replace these examples with materials from its own dimensions, biomes, bosses and structures.

The item-specific domain statistic does not block these unlocks. A player does not need to grind hundreds of kills with every weapon.

## 5. Enchanted-book loot rarity

The default global loot modifier is registered in `data/forge/loot_modifiers/global_loot_modifiers.json`. Its implementation uses Forge's Global Loot Modifier system so it can affect vanilla and modded loot tables together. The default 0.70 removal chance keeps 30% of enchanted-book stacks that a loot table generated; set `remove_chance` to a value from 0 to 1 in a datapack to tune the rarity. Librarian trades are separate from loot tables and are kept only at master level by the built-in trade rule. Other mods may add their own villager trades after this event, but every book applied to a supported Imperio item still goes through the table-first, mastery-node and rank check at the anvil.

## 6. Optional Apotheosis support

When Apotheosis is present, Imperio reads its effective maximum enchantment rank through an optional reflective bridge. Without Apotheosis, the registered enchantment maximum is used. There is no Enchantment Library level or shelf-tier requirement in Imperio's progression.

Apotheosis remains optional; the base mod does not require Apotheosis classes at startup.

## 7. Resource packs

Resource packs control presentation only: textures, skill icons, GUI art, fonts and translations.

Recommended paths:

- `assets/imperio_enchantment_mastery/textures/gui/` — interface panels and frames.
- `assets/imperio_enchantment_mastery/textures/gui/skill_icons/` — node icons.
- `assets/imperio_enchantment_mastery/lang/es_mx.json` — Spanish (Mexico).
- `assets/imperio_enchantment_mastery/lang/en_us.json` — English.

A resource pack can change appearance and text. It cannot grant progression, alter costs or unlock skills.

## 8. Compatibility boundaries

Imperio reads enchantments registered by Forge and uses native enchantment storage. This preserves vanilla enchantment effects and supports registered enchantments when an item's category and applicability are defined.

A datapack can describe costs, rank ceilings, requirements and presentation. It cannot invent a new registered enchantment or a new weapon behavior in Minecraft 1.20.1. New enchantment implementations and special item mechanics still require Java code or an optional adapter.

## 9. Validation

Run `python tools/validate_content.py` before distributing a datapack. The validator checks both legacy schema version 1 and material-based schema version 2, resource IDs, rank costs, item costs, node references and choice groups.

## 10. Cursed sacrifices and superior branches

Curses are not decorative end nodes. In selected equipment trees, they are deliberate sacrifices that must be accepted before a powerful follow-up enchantment becomes available. The Vanishing Curse makes the item disappear when its holder dies instead of dropping it. The drawback is real and must be stated clearly in the node description.

Built-in examples:
- **Sword:** Unbreaking → Mending → Vanishing Curse → Ascension. The curse is part of the commitment required for the legendary sword specializations.
- **Axe, pickaxe, shovel, hoe and generic tools:** Efficiency and Vanishing Curse are both required for Fortune. Silk Touch remains the alternative to Fortune and does not require the curse.
- **Bow:** Vanishing Curse is required for Infinity; Infinity remains mutually exclusive with Mending.
- **Crossbow:** Quick Charge and Vanishing Curse are required for Multishot.
- **Trident:** Loyalty and Vanishing Curse are required for Channeling.
- **Armor:** Vanishing Curse opens the Swift Sneak route; Binding Curse opens the Thorns retaliation route.
- **Elytra:** Unbreaking → Vanishing Curse → Mending.
- **Shears:** Vanishing Curse opens Efficiency.
- **Fishing rod:** Vanishing Curse opens Luck of the Sea, followed by Lure.

Binding Curse remains an explicit drawback: it prevents removing the worn armor piece until death or item breakage. These curse requirements are intentional progression costs, not accidental gates. Do not add a curse to an unrelated branch merely to make that branch harder; every curse should have a clear thematic relationship to the superior reward it unlocks. The node detail panel should show the curse effect and all required preceding nodes.

## 11. Automatic discovery of external enchantments

After registered items and enchantments are available, Imperio scans the active registries and the equipment families it already recognizes. A third-party enchantment is added to a compatible built-in tree when its own `canEnchant` check or the item's Forge `canApplyAtEnchantingTable` check accepts at least one item in that family. An absent mod contributes no registry entries, so its enchantments are not added.

The automatic layer does not recreate or replace an enchantment's effect. The original mod continues to execute it. Imperio only supplies a progression node, the registered maximum rank, a conservative default rarity and material/experience costs. The registered enchantment rarity, treasure/curse flags and maximum rank provide the baseline cost tier; the direct damage probe is only one signal and is not treated as a complete measure of power. Explicit rank costs are generated for the first 12 upgrades. Higher registered ranks remain available and use the progression fallback formula unless a datapack supplies explicit costs.

### Automatic branch assignment

The fallback branch classifier is deterministic, not random. It checks the enchantment's curse flag, probes Minecraft's direct damage-bonus API, and recognizes common words in the enchantment registry path. It can place a recognizable enchantment in offense, defense, control, mobility, utility or curses. An ID whose purpose cannot be inferred safely goes into **Other enchantments**. This is only a first-pass organization: registry IDs do not reveal the complete gameplay behavior, so known mods should receive specific adapters and semantic branch assignments after their effects are reviewed.

Native enchantment conflicts are checked through both enchantments' own `isCompatibleWith` implementations. Imperio's explicit specializations are layered on top of that rule. If an external mod does not implement its compatibility rules correctly, a specific adapter will be required.

### Datapack metadata overrides

A datapack can tune automatically discovered metadata without replacing an entire skill tree. Add one file under:

`data/<namespace>/imperio/enchantment_overrides/<name>.json`

Example:

```json
{
  "enchantment": "examplemod:heavy_impact",
  "category": "sword",
  "branch": "control",
  "branch_title": "branch.my_pack.sword.heavy_impact",
  "rarity": "epic",
  "title": "enchantment.examplemod.heavy_impact",
  "description": "node.my_pack.heavy_impact.description",
  "max_level": 3,
  "cost": {
    "materials": [
      { "item": "minecraft:lapis_lazuli", "count": 12 },
      { "item": "minecraft:amethyst_shard", "count": 4 }
    ],
    "experience_levels": 6
  },
  "upgrade_costs": [
    {
      "level": 2,
      "materials": [
        { "item": "minecraft:lapis_lazuli", "count": 8 }
      ],
      "experience_levels": 4
    },
    {
      "level": 3,
      "materials": [
        { "item": "minecraft:lapis_lazuli", "count": 10 },
        { "item": "minecraft:amethyst_shard", "count": 2 }
      ],
      "experience_levels": 5
    }
  ]
}
```

Supported override fields are `branch`, `branch_title`, `rarity`, `title`, `description`, `icon`, `max_level`, `initial_level`, `cost`, `upgrade_costs` and `requirements`. The optional `category` scopes the override to one equipment tree; omit it to apply the metadata to every automatically generated occurrence of that enchantment. Item costs are validated against the active registries when the tree is rebuilt.

Overrides customize Imperio's progression metadata; they cannot add a registry enchantment, change its original effect, or force it onto equipment rejected by the original enchantment/item compatibility checks.
