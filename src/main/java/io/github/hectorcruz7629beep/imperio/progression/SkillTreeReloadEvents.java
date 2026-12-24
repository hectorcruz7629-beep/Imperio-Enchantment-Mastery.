package io.github.hectorcruz7629beep.imperio.progression;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import io.github.hectorcruz7629beep.imperio.config.ImperioConfig;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Registers Imperio's server-side datapack loader on every resource reload. */
@Mod.EventBusSubscriber(
        modid = ImperioEnchantmentMastery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class SkillTreeReloadEvents {
    private SkillTreeReloadEvents() {
    }

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        if (!ImperioConfig.COMMON.datapackSkillTreesEnabled.get()) {
            ImperioEnchantmentMastery.LOGGER.warn(
                    "[Imperio] Datapack skill-tree listener is disabled by imperio-common.toml."
            );
            return;
        }

        ImperioEnchantmentMastery.LOGGER.info(
                "[Imperio] Registering server datapack listener for data/*/imperio/skill_trees/*.json."
        );
        // Item profiles must be applied first; automatic enchantment discovery
        // reads them to classify modded equipment during the same resource reload.
        event.addListener(new SkillTreeReloadListener.ItemProfiles());
        event.addListener(new SkillTreeReloadListener());
        ImperioEnchantmentMastery.LOGGER.info(
                "[Imperio] Registered datapack item profiles under data/*/imperio/item_profiles/*.json."
        );
    }
}
