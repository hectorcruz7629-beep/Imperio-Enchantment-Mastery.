package io.github.hectorcruz7629beep.imperio.menu;

import io.github.hectorcruz7629beep.imperio.ImperioEnchantmentMastery;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Menu types used by Imperio's server-authoritative workstations. */
public final class ImperioMenus {
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ImperioEnchantmentMastery.MOD_ID);

    public static final RegistryObject<MenuType<MasteryMenu>> MASTERY =
            MENUS.register("mastery", () -> IForgeMenuType.create(MasteryMenu::new));

    private ImperioMenus() {
    }

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
