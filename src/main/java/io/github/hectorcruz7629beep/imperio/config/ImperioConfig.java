package io.github.hectorcruz7629beep.imperio.config;

import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Server/common settings for Imperio. These values are global rules;
 * content such as skill trees and equipment membership belongs in datapacks.
 */
public final class ImperioConfig {
    public static final Common COMMON;
    public static final ForgeConfigSpec COMMON_SPEC;

    static {
        Pair<Common, ForgeConfigSpec> pair =
                new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON = pair.getLeft();
        COMMON_SPEC = pair.getRight();
    }

    private ImperioConfig() {
    }

    public static final class Common {
        public final ForgeConfigSpec.BooleanValue itemMasteryEnabled;
        public final ForgeConfigSpec.IntValue maxItemLevel;
        public final ForgeConfigSpec.DoubleValue itemXpMultiplier;
        public final ForgeConfigSpec.BooleanValue datapackSkillTreesEnabled;
        public final ForgeConfigSpec.BooleanValue tagBasedEquipmentEnabled;

        private Common(ForgeConfigSpec.Builder builder) {
            builder.push("mastery");
            itemMasteryEnabled = builder
                    .comment("Enable per-ItemStack mastery progression.")
                    .define("enabled", true);
            maxItemLevel = builder
                    .comment("Maximum mastery level an individual item can reach.")
                    .defineInRange("maxItemLevel", 100, 1, 1000);
            itemXpMultiplier = builder
                    .comment("Multiplier applied to mastery experience earned by eligible items.")
                    .defineInRange("xpMultiplier", 1.0D, 0.0D, 10.0D);
            builder.pop();

            builder.push("content");
            datapackSkillTreesEnabled = builder
                    .comment("Allow datapacks to provide or replace Imperio skill-tree definitions.")
                    .define("datapackSkillTreesEnabled", true);
            tagBasedEquipmentEnabled = builder
                    .comment("Allow equipment in Imperio item tags to use generic item mastery.")
                    .define("tagBasedEquipmentEnabled", true);
            builder.pop();
        }
    }
}
