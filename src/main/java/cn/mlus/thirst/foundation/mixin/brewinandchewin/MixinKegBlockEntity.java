package cn.mlus.thirst.foundation.mixin.brewinandchewin;

import cn.mlus.thirst.compat.brewinandchewin.KegPurity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.block.entity.KegBlockEntity", remap = false)
public abstract class MixinKegBlockEntity {
    // In 4.5.0 this lambda selects the pouring recipe. Both calls compare recipe inputs.
    @Redirect(method = "lambda$getPouringRecipe$4", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"),
            require = 2, allow = 2)
    private boolean recognizeWaterRecipe(ItemStack first, ItemStack second) {
        return KegPurity.matchesRecipeInput(first, second);
    }

    // The middle comparison checks the filled input; the other two protect output stacking.
    @Redirect(method = "fluidExtract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z",
            ordinal = 1), require = 1)
    private boolean acceptWaterInput(ItemStack first, ItemStack second) {
        return KegPurity.matchesRecipeInput(first, second);
    }
}
