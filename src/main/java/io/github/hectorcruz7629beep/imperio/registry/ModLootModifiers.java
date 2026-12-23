package io.github.hectorcruz7629beep.imperio.registry;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.progression.EnchantedBookScarcityModifier;
import net.minecraft.world.level.storage.loot.IGlobalLootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.mojang.serialization.Codec;

/** Forge registry for Imperio's optional global loot modifiers. */
public final class ModLootModifiers {
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> REGISTRY =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ImperioEnchantmentMastery.MOD_ID);

    public static final RegistryObject<Codec<EnchantedBookScarcityModifier>> ENCHANTED_BOOK_SCARCITY =
            REGISTRY.register("enchanted_book_scarcity", () -> EnchantedBookScarcityModifier.CODEC);

    private ModLootModifiers() {
    }

    public static void register(IEventBus modEventBus) {
        REGISTRY.register(modEventBus);
    }
}
