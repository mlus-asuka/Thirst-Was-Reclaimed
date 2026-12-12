package cn.mlus.thirst.compat.brewinandchewin;

import cn.mlus.thirst.content.purity.WaterPurity;
import cn.mlus.thirst.content.registry.ThirstComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

public final class KegPurity {
    private KegPurity() {}

    public static boolean isWaterContainer(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET) || (stack.is(Items.POTION)
                && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER));
    }

    // Only recipe input matching may ignore purity; output stacks must retain it.
    public static boolean matchesRecipeInput(ItemStack first, ItemStack second) {
        if (!WaterPurity.isEnabled() || !isWaterContainer(first) || !isWaterContainer(second)) {
            return ItemStack.isSameItemSameComponents(first, second);
        }

        ItemStack firstCopy = first.copy();
        ItemStack secondCopy = second.copy();
        firstCopy.remove(ThirstComponent.PURITY);
        secondCopy.remove(ThirstComponent.PURITY);
        return ItemStack.isSameItemSameComponents(firstCopy, secondCopy);
    }
}
