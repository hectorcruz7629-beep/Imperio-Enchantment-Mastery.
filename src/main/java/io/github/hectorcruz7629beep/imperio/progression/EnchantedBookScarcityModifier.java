package io.github.hectorcruz7629beep.imperio.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantedBookItem;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.LootModifier;

/**
 * Makes enchanted books uncommon across chest, mob and other loot tables.
 * The removal probability is data-driven so modpacks can tune the economy.
 */
public final class EnchantedBookScarcityModifier extends LootModifier {
    public static final Codec<EnchantedBookScarcityModifier> CODEC = RecordCodecBuilder.create(instance ->
            LootModifier.codecStart(instance).and(instance.group(
                    Codec.floatRange(0.0F, 1.0F)
                            .fieldOf("remove_chance")
                            .forGetter(modifier -> modifier.removeChance)
            )).apply(instance, EnchantedBookScarcityModifier::new)
    );

    private final float removeChance;

    public EnchantedBookScarcityModifier(LootItemCondition[] conditions, float removeChance) {
        super(conditions);
        this.removeChance = removeChance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        if (removeChance <= 0.0F || generatedLoot.isEmpty()) {
            return generatedLoot;
        }

        var iterator = generatedLoot.iterator();
        while (iterator.hasNext()) {
            ItemStack stack = iterator.next();
            if (!stack.isEmpty()
                    && stack.getItem() instanceof EnchantedBookItem
                    && context.getRandom().nextFloat() < removeChance) {
                iterator.remove();
            }
        }
        return generatedLoot;
    }

    @Override
    public Codec<? extends net.minecraftforge.common.loot.IGlobalLootModifier> codec() {
        return CODEC;
    }
}
