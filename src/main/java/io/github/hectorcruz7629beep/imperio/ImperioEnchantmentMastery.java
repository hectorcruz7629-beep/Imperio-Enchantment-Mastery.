package io.github.hectorcruz7629beep.imperio;

import com.mojang.logging.LogUtils;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import io.github.hectorcruz7629beep.imperio.menu.ImperioMenus;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

/**
 * Main entry point for Imperio: Enchantment Mastery.
 * Gameplay systems are registered in dedicated packages as they are implemented.
 */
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

        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ImperioMenus.register(modEventBus);

        LOGGER.info("Imperio: Enchantment Mastery initialized for Minecraft 1.20.1.");
    }
}
