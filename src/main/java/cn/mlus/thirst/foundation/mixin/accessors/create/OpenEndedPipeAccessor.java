package cn.mlus.thirst.foundation.mixin.accessors.create;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = OpenEndedPipe.class, remap = false)
public interface OpenEndedPipeAccessor
{
    @Invoker("removeFluidFromSpace")
    FluidStack thirst$removeFluidFromSpace(boolean simulate);
}
