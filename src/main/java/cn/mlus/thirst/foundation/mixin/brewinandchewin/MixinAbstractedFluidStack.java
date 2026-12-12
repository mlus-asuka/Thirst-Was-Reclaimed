package cn.mlus.thirst.foundation.mixin.brewinandchewin;

import cn.mlus.thirst.content.purity.WaterPurity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import umpaz.brewinandchewin.common.utility.AbstractedFluidStack;

@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.utility.AbstractedFluidStack", remap = false)
public abstract class MixinAbstractedFluidStack {
    @Inject(method = "matches", at = @At("HEAD"), cancellable = true, require = 1)
    private void matchWaterIgnoringPurity(AbstractedFluidStack other, CallbackInfoReturnable<Boolean> cir) {
        AbstractedFluidStack self = (AbstractedFluidStack) (Object) this;
        if (WaterPurity.isEnabled() && !self.isEmpty() && !other.isEmpty()
                && self.fluid() == Fluids.WATER && other.fluid() == Fluids.WATER) {
            // Use Thirst's water comparison, which ignores only the purity component.
            cir.setReturnValue(FluidStack.isSameFluidSameComponents(
                    (FluidStack) self.loaderSpecific(), (FluidStack) other.loaderSpecific()));
        }
    }
}
