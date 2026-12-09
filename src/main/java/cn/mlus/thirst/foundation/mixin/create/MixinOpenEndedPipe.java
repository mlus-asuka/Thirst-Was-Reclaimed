package cn.mlus.thirst.foundation.mixin.create;

import cn.mlus.thirst.content.purity.WaterPurity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.simibubi.create.foundation.fluid.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = OpenEndedPipe.class, remap = false)
public class MixinOpenEndedPipe
{
    @WrapMethod(method = "removeFluidFromSpace", remap = false)
    private FluidStack thirst$addPurityToDrainedWater(boolean simulate, Operation<FluidStack> original)
    {
        if (!WaterPurity.isEnabled())
            return original.call(simulate);

        OpenEndedPipe pipe = (OpenEndedPipe) (Object) this;
        Level world = pipe.getWorld();
        BlockPos intake = pipe.getOutputPos();
        if (world == null || !world.isLoaded(intake))
            return original.call(simulate);

        // Execution may remove the intake water or change its level.
        int purity = WaterPurity.getBlockPurity(world, intake);
        FluidStack drained = original.call(simulate);
        if (drained.isEmpty() || !FluidHelper.isWater(drained.getFluid()) || WaterPurity.hasPurity(drained))
            return drained;

        if (purity == WaterPurity.MISSING_COMPONENT_PURITY)
            return drained;

        return WaterPurity.addPurity(drained.copy(), purity);
    }
}
