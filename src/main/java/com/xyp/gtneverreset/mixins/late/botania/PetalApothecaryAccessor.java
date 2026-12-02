package com.xyp.gtneverreset.mixins.late.botania;

import java.util.regex.Pattern;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import vazkii.botania.common.block.tile.TileAltar;

@Mixin(value = TileAltar.class, remap = false)
public interface PetalApothecaryAccessor {

    @Accessor("SEED_PATTERN")
    static Pattern gtnr$getSeedPattern() {
        throw new AssertionError();
    }

    @Invoker("canGoInAltar")
    boolean gtnr$canGoInAltar(ItemStack stack, TileAltar altar);
}
