package cn.mlus.thirst.foundation.mixin.brewinandchewin;

import cn.mlus.thirst.content.purity.WaterPurity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.neoforge.container.KegFluidTankNeoForge", remap = false)
public abstract class MixinKegFluidTank extends FluidTank {
    protected MixinKegFluidTank(int capacity) {
        super(capacity);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (WaterPurity.isEnabled() && action.execute() && !fluid.isEmpty()
                && fluid.getFluid() == Fluids.WATER && resource.getFluid() == Fluids.WATER
                && super.fill(resource, FluidAction.SIMULATE) > 0) {
            // The keg's contents-changed callback can immediately bottle the water.
            // Merge before that callback, including when a pipe fills the tank.
            WaterPurity.addPurity(fluid, Math.min(WaterPurity.getPurity(fluid), WaterPurity.getPurity(resource)));
        }
        return super.fill(resource, action);
    }
}
