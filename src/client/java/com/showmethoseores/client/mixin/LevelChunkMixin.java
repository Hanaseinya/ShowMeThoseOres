package com.showmethoseores.client.mixin;

import com.showmethoseores.client.render.TargetBlockIndex;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void showmethoseores$afterSetBlockState(BlockPos pos, BlockState newState, int flags,
                                                    CallbackInfoReturnable<BlockState> cir) {
        Level level = ((LevelChunk) (Object) this).getLevel();
        if (level instanceof ClientLevel clientLevel) {
            TargetBlockIndex.onBlockChanged(clientLevel, pos, cir.getReturnValue(), newState);
        }
    }
}
