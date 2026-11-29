package com.xyp.gtneverreset.mixins.late.appliedenergistics2.compact;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.xyp.gtneverreset.api.mixinHelper.LargeInventoryCrafting;

import appeng.util.inv.MEInventoryCrafting;

@Mixin(value = MEInventoryCrafting.class, remap = false)
public class MixinInventoryCrafting implements LargeInventoryCrafting {

    @Unique
    private long gtnr$assembler = 1L;

    @Unique
    private boolean gtnr$matrixRemaindersHandledByCpu;

    @Override
    public void gtnr$setAssemblerSize(long value) {
        gtnr$assembler = value;
    }

    @Override
    public long gtnr$getAssemblerSize() {
        return gtnr$assembler;
    }

    @Override
    public void gtnr$setMatrixRemaindersHandledByCpu(boolean handledByCpu) {
        gtnr$matrixRemaindersHandledByCpu = handledByCpu;
    }

    @Override
    public boolean gtnr$areMatrixRemaindersHandledByCpu() {
        return gtnr$matrixRemaindersHandledByCpu;
    }
}
