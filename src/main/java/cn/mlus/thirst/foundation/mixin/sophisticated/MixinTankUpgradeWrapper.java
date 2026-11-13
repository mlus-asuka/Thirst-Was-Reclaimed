package cn.mlus.thirst.foundation.mixin.sophisticated;

import cn.mlus.thirst.content.purity.WaterPurity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.upgrades.tank.TankUpgradeWrapper", remap = false)
public abstract class MixinTankUpgradeWrapper {
    // Update purity before the tank saves and synchronizes its contents.
    @Redirect(method = "fill", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/FluidStack;setAmount(I)V"), require = 1)
    private void mergeWaterPurity(FluidStack contents, int amount, FluidStack resource,
                                 IFluidHandler.FluidAction action, boolean ignoreInOutLimit) {
        if (WaterPurity.isEnabled() && action.execute() && amount > contents.getAmount()
                && resource.getFluid() == Fluids.WATER && contents.getFluid() == Fluids.WATER) {
            int purity = Math.min(WaterPurity.getPurity(contents), WaterPurity.getPurity(resource));
            if (purity != WaterPurity.getPurity(contents)) {
                WaterPurity.addPurity(contents, purity);
            }
        }
        contents.setAmount(amount);
    }
}
