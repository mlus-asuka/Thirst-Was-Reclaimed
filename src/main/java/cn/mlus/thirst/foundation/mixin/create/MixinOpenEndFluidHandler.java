package cn.mlus.thirst.foundation.mixin.create;

import cn.mlus.thirst.content.purity.WaterPurity;
import cn.mlus.thirst.foundation.mixin.accessors.create.OpenEndedPipeAccessor;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.simibubi.create.foundation.fluid.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler", remap = false)
public class MixinOpenEndFluidHandler
{
    @Redirect(
            method = "drainInner",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/OpenEndedPipe;removeFluidFromSpace(Z)Lnet/minecraftforge/fluids/FluidStack;")
    )
    private FluidStack thirst$addPurityToDrainedWater(OpenEndedPipe pipe, boolean simulate)
    {
        OpenEndedPipeAccessor accessor = (OpenEndedPipeAccessor) pipe;
        if (!WaterPurity.isEnabled())
            return accessor.thirst$removeFluidFromSpace(simulate);

        Level world = pipe.getWorld();
        BlockPos intake = pipe.getOutputPos();
        if (world == null || !world.isLoaded(intake))
            return accessor.thirst$removeFluidFromSpace(simulate);

        // Execution may remove the intake water or change its level.
        int purity = WaterPurity.getBlockPurity(world, intake);
        FluidStack drained = accessor.thirst$removeFluidFromSpace(simulate);
        if (drained.isEmpty() || !FluidHelper.isWater(drained.getFluid()) || WaterPurity.hasPurity(drained))
            return drained;

        if (purity < WaterPurity.MIN_PURITY || purity == WaterPurity.MAX_PURITY)
            return drained;

        return WaterPurity.addPurity(drained.copy(), purity);
    }
}
