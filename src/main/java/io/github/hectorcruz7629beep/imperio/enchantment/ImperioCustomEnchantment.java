package io.github.hectorcruz7629beep.imperio.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/** Generic native enchantment implementation driven by a validated catalogue definition. */
public final class ImperioCustomEnchantment extends Enchantment {
    private final ImperioCustomEnchantments.Definition definition;

    public ImperioCustomEnchantment(
            ImperioCustomEnchantments.Definition definition,
            EnchantmentCategory category,
            EquipmentSlot[] slots
    ) {
        super(
                definition.tradeoff() ? Rarity.VERY_RARE : rarityFor(definition.maxLevel()),
                category,
                slots
        );
        this.definition = definition;
    }

    public ImperioCustomEnchantments.Definition definition() {
        return definition;
    }

    @Override
    public int getMaxLevel() {
        return definition.maxLevel();
    }

    @Override
    public int getMinCost(int level) {
        return 8 + (Math.max(1, level) - 1) * 9;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 18;
    }

    /** Imperio progression, not the vanilla enchanting table, unlocks these. */
    @Override
    public boolean isDiscoverable() {
        return false;
    }

    @Override
    public boolean isTreasureOnly() {
        return true;
    }

    @Override
    public boolean isTradeable() {
        return false;
    }

    private static Rarity rarityFor(int maxLevel) {
        if (maxLevel >= 5) {
            return Rarity.RARE;
        }
        if (maxLevel == 4) {
            return Rarity.UNCOMMON;
        }
        return Rarity.COMMON;
    }
}
