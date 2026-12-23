package io.github.hectorcruz7629beep.imperio;

import com.mojang.logging.LogUtils;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import io.github.hectorcruz7629beep.imperio.enchantment.ModEnchantments;
import io.github.hectorcruz7629beep.imperio.network.ImperioNetwork;
import io.github.hectorcruz7629beep.imperio.registry.ModLootModifiers;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Main entry point for Imperio: Enchantment Mastery. */
@Mod(ImperioEnchantmentMastery.MOD_ID)
public final class ImperioEnchantmentMastery {
    public static final String MOD_ID = "imperio_enchantment_mastery";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ImperioEnchantmentMastery() {
        ModLoadingContext.get().registerConfig(
                ModConfig.Type.COMMON,
                ImperioConfig.COMMON_SPEC,
                "imperio-common.toml"
        );

        ModEnchantments.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModLootModifiers.register(FMLJavaModLoadingContext.get().getModEventBus());
        ImperioNetwork.register();

        LOGGER.info("Imperio: Enchantment Mastery initialized for Minecraft 1.20.1.");
    }
}
