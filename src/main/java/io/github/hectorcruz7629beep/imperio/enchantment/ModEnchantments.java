package io.github.hectorcruz7629beep.imperio.enchantment;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.eventbus.api.IEventBus;

/** Original Imperio enchantments reserved for late-tree specializations. */
public final class ModEnchantments {
    public static final DeferredRegister<Enchantment> REGISTRY =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, ImperioEnchantmentMastery.MOD_ID);

    public static final RegistryObject<Enchantment> VOID_ECHO = REGISTRY.register(
            "void_echo",
            () -> new ImperioSpecialEnchantment(Enchantment.Rarity.VERY_RARE)
    );

    public static final RegistryObject<Enchantment> EXECUTIONERS_MARK = REGISTRY.register(
            "executioners_mark",
            () -> new ImperioSpecialEnchantment(Enchantment.Rarity.VERY_RARE)
    );

    private ModEnchantments() {
    }

    public static void register(IEventBus modEventBus) {
        REGISTRY.register(modEventBus);
    }

    private static final class ImperioSpecialEnchantment extends Enchantment {
        private ImperioSpecialEnchantment(Rarity rarity) {
            super(rarity, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
        }

        @Override
        public int getMaxLevel() {
            return 1;
        }

        @Override
        public boolean isTreasureOnly() {
            return true;
        }

        @Override
        public boolean isDiscoverable() {
            return false;
        }

        @Override
        public boolean isTradeable() {
            return false;
        }
    }
}
