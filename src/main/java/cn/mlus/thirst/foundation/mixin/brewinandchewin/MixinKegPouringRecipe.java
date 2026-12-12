package cn.mlus.thirst.foundation.mixin.brewinandchewin;

import cn.mlus.thirst.compat.brewinandchewin.KegPurity;
import cn.mlus.thirst.content.purity.WaterPurity;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import umpaz.brewinandchewin.common.utility.AbstractedFluidStack;
import umpaz.brewinandchewin.common.utility.KegRecipeWrapper;

@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.crafting.KegPouringRecipe", remap = false)
public abstract class MixinKegPouringRecipe {
    @Inject(method = "getFluid", at = @At("RETURN"), cancellable = true, require = 1)
    private void transferInputPurity(ItemStack container, CallbackInfoReturnable<AbstractedFluidStack> cir) {
        AbstractedFluidStack fluid = cir.getReturnValue();
        if (!WaterPurity.isEnabled() || fluid.isEmpty() || fluid.fluid() != Fluids.WATER
                || !KegPurity.isWaterContainer(container)) {
            return;
        }

        // Copy the loader stack so the shared recipe definition is never mutated.
        FluidStack water = (FluidStack) fluid.loaderSpecific();
        WaterPurity.addPurity(water, WaterPurity.getPurity(container));
        cir.setReturnValue(new AbstractedFluidStack(fluid.fluid(), fluid.amount(), water.getComponents(), fluid.unit(), water));
    }

    @Inject(method = "assemble(Lumpaz/brewinandchewin/common/utility/KegRecipeWrapper;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"), require = 1)
    private void transferOutputPurity(KegRecipeWrapper inventory, HolderLookup.Provider provider,
                                      CallbackInfoReturnable<ItemStack> cir) {
        if (!WaterPurity.isEnabled() || !KegPurity.isWaterContainer(cir.getReturnValue())) {
            return;
        }

        AbstractedFluidStack fluid = inventory.getFluid();
        if (!fluid.isEmpty() && fluid.fluid() == Fluids.WATER) {
            WaterPurity.addPurity(cir.getReturnValue(), WaterPurity.getPurity((FluidStack) fluid.loaderSpecific()));
        }
    }
}
