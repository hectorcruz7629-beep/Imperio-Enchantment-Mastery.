# Vanilla enchantment coverage — Minecraft 1.20.1

## First milestone: vanilla complete

The first complete enchantment implementation targets the **39 enchantments registered by Minecraft 1.20.1**. Imperio will discover them from Forge's enchantment registry rather than maintain duplicate Java copies.

**Important design decision:** vanilla enchantment effects already exist in Minecraft. Imperio must preserve and invoke those native effects, not rewrite them. Our work is to unlock, display, validate and apply the enchantments to the individual ItemStack through the native enchantment APIs. This avoids creating a second, subtly different implementation of Sharpness, Mending, Silk Touch, Riptide, etc.

The source of truth for the registered vanilla enchantment set is the 1.20.1 Forge JavaDocs `net.minecraft.world.item.enchantment.Enchantments`. The list below uses 1.20.1 registry IDs. In particular, Sweeping Edge is `minecraft:sweeping` in this version; it was renamed to `minecraft:sweeping_edge` in 1.20.5.

## Complete vanilla list

| Enchantment | Registry ID in 1.20.1 | Max level | Native behavior retained |
|---|---|---:|---|
| Aqua Affinity | `minecraft:aqua_affinity` | I | Faster underwater mining. |
| Bane of Arthropods | `minecraft:bane_of_arthropods` | V | More damage to arthropods and applies slowness. |
| Blast Protection | `minecraft:blast_protection` | IV | Reduces explosion damage and knockback. |
| Channeling | `minecraft:channeling` | I | Summons lightning on a valid trident hit during a thunderstorm. |
| Curse of Binding | `minecraft:binding_curse` | I | Prevents removal from an armor slot. |
| Curse of Vanishing | `minecraft:vanishing_curse` | I | Causes the item to disappear on death. |
| Depth Strider | `minecraft:depth_strider` | III | Increases underwater movement speed. |
| Efficiency | `minecraft:efficiency` | V | Increases mining speed. |
| Feather Falling | `minecraft:feather_falling` | IV | Reduces fall damage. |
| Fire Aspect | `minecraft:fire_aspect` | II | Sets targets on fire when hit. |
| Fire Protection | `minecraft:fire_protection` | IV | Reduces fire damage and burn duration. |
| Flame | `minecraft:flame` | I | Sets arrows on fire. |
| Fortune | `minecraft:fortune` | III | Increases eligible block drops. |
| Frost Walker | `minecraft:frost_walker` | II | Freezes eligible water around the wearer. |
| Impaling | `minecraft:impaling` | V | Increases trident damage against aquatic targets in Java Edition. |
| Infinity | `minecraft:infinity` | I | Prevents normal arrows from being consumed when a valid arrow is available. |
| Knockback | `minecraft:knockback` | II | Increases melee knockback. |
| Looting | `minecraft:looting` | III | Improves eligible mob drops. |
| Loyalty | `minecraft:loyalty` | III | Returns a thrown trident. |
| Luck of the Sea | `minecraft:luck_of_the_sea` | III | Improves fishing treasure chances. |
| Lure | `minecraft:lure` | III | Reduces the time before a fishing bite. |
| Mending | `minecraft:mending` | I | Uses experience orbs to repair durability. |
| Multishot | `minecraft:multishot` | I | Fires three crossbow projectiles. |
| Piercing | `minecraft:piercing` | IV | Allows crossbow projectiles to pass through targets. |
| Power | `minecraft:power` | V | Increases arrow damage. |
| Projectile Protection | `minecraft:projectile_protection` | IV | Reduces projectile damage. |
| Protection | `minecraft:protection` | IV | Reduces most damage types. |
| Punch | `minecraft:punch` | II | Increases arrow knockback. |
| Quick Charge | `minecraft:quick_charge` | III | Reduces crossbow reload time. |
| Respiration | `minecraft:respiration` | III | Extends underwater breathing time. |
| Riptide | `minecraft:riptide` | III | Propels the user when a trident is used in water or rain. |
| Sharpness | `minecraft:sharpness` | V | Increases general melee damage. |
| Silk Touch | `minecraft:silk_touch` | I | Makes eligible blocks drop themselves. |
| Smite | `minecraft:smite` | V | Increases damage against undead targets. |
| Soul Speed | `minecraft:soul_speed` | III | Increases movement speed on soul sand and soul soil. |
| Sweeping Edge | `minecraft:sweeping` | III | Increases sweep-attack damage. |
| Swift Sneak | `minecraft:swift_sneak` | III | Increases sneaking movement speed. |
| Thorns | `minecraft:thorns` | III | Can damage attackers when the wearer is hit. |
| Unbreaking | `minecraft:unbreaking` | III | Gives a chance to avoid durability loss. |

## How Imperio will handle them

1. **Discovery:** enumerate registered entries in `ForgeRegistries.ENCHANTMENTS`, filter `minecraft:`, and read each enchantment's actual max level, curse and treasure properties.
2. **Progression:** map each enchantment to one or more valid mastery trees and node requirements. General-purpose enchantments such as Unbreaking and Mending can appear in multiple eligible equipment paths.
3. **Application:** validate native item acceptance, max level and mutual exclusions, then apply with native Minecraft enchantment storage.
4. **Effects:** leave all vanilla behavior to Minecraft's original enchantment implementation. Imperio only supplies progression and application.
5. **Presentation:** show translated name, current level, maximum level, cost, requirements, incompatibilities and item restrictions before unlocking.

## Special cases to include in tests

- Incompatible groups: Protection variants, Sharpness/Smite/Bane of Arthropods, Fortune/Silk Touch, Depth Strider/Frost Walker, Infinity/Mending, Multishot/Piercing, Loyalty/Riptide.
- Conditional effects: Channeling needs a thunderstorm and valid target; Frost Walker needs eligible water; Soul Speed needs soul sand/soil; Riptide needs water/rain.
- Broad-use enchantments: Unbreaking, Mending and curses need item-category rules that do not incorrectly restrict them to one skill tree.
- Special item families: tridents, fishing rods and crossbows must not be left out just because the primary tree names are Sword, Armor, Bow and Tool.

## Later milestone: modded enchantments

After the vanilla path is complete and tested, the same interface will expose registered enchantments from other namespaces. Generic metadata can be discovered automatically; a mod-specific adapter is only needed when that enchantment's behavior or restrictions require extra integration.

A data pack may then add progression entries, labels, icons, costs and requirements for a modded enchantment without editing Imperio's JAR. It cannot invent a missing behavior hook inside the other mod.
