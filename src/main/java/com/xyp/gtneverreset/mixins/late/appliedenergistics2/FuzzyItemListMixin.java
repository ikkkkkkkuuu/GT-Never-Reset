package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import java.util.Collection;
import java.util.List;

import net.minecraftforge.oredict.OreDictionary;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.xyp.gtneverreset.common.crafting.CraftingFuzzySearch;

import appeng.api.config.FuzzyMode;
import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import appeng.util.item.ItemList;

@Mixin(value = ItemList.class, remap = false)
public abstract class FuzzyItemListMixin {

    @Shadow
    private Collection<IAEItemStack> findFuzzyDamage(AEItemStack filter, FuzzyMode mode, boolean ignoreDamage) {
        throw new AssertionError();
    }

    @ModifyExpressionValue(
        method = "findFuzzy(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/config/FuzzyMode;)Ljava/util/Collection;",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/util/item/OreReference;getAEEquivalents()Ljava/util/List;",
            ordinal = 0),
        require = 1,
        allow = 1)
    private List<IAEItemStack> gtnr$captureOreEquivalents(List<IAEItemStack> equivalents,
        @Share("oreEquivalents") LocalRef<List<IAEItemStack>> oreEquivalents) {
        if (CraftingFuzzySearch.isActive()) oreEquivalents.set(equivalents);
        return equivalents;
    }

    @Inject(
        method = "findFuzzy(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/config/FuzzyMode;)Ljava/util/Collection;",
        at = @At(value = "NEW", target = "java/util/LinkedList"),
        cancellable = true,
        require = 1,
        allow = 1)
    private void gtnr$deferOreMatches(IAEItemStack filter, FuzzyMode mode,
        CallbackInfoReturnable<Collection<IAEItemStack>> callback,
        @Share("oreEquivalents") LocalRef<List<IAEItemStack>> oreEquivalents) {
        List<IAEItemStack> equivalents = oreEquivalents.get();
        if (equivalents == null) return;
        callback.setReturnValue(
            CraftingFuzzySearch.lazyMatches(
                equivalents,
                equivalent -> findFuzzyDamage(
                    (AEItemStack) equivalent,
                    mode,
                    equivalent.getItemDamage() == OreDictionary.WILDCARD_VALUE).iterator()));
    }
}
