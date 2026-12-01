package com.xyp.gtneverreset.mixins.late.neoecoae;

import java.lang.reflect.Field;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.crafting.CraftingCompletionService;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.PlayerSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import cpw.mods.fml.common.registry.GameRegistry;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.platform.ae2.crafting.nativecpu.NativeECOCpu", remap = false)
public abstract class NeoEcoCraftingCompletionMixin {

    @Unique
    private static final String GTNR_FINISH_TRACKING = "finishTracking(ZLcn/dancingsnow/neoecoae/platform/ae2/key/GenericStack;J)V";

    @Unique
    private final Set<String> gtnr$completionOwners = new LinkedHashSet<>();

    @Inject(method = "trackRequester", at = @At("HEAD"), require = 0)
    private void gtnr$rememberRequesters(BaseActionSource source, CallbackInfo callback) {
        // ECO overwrites the native requester on each merge. Preserve the original requester as well.
        gtnr$rememberCurrentRequester();
        if (source instanceof PlayerSource player && player.player != null) {
            gtnr$completionOwners.add(player.player.getCommandSenderName());
        }
    }

    @ModifyExpressionValue(
        method = GTNR_FINISH_TRACKING,
        at = @At(
            value = "INVOKE",
            target = "Lcn/dancingsnow/neoecoae/platform/ae2/key/AEKey;toNative(J)Lappeng/api/storage/data/IAEStack;"),
        require = 0)
    private IAEStack<?> gtnr$recordCompletedItem(IAEStack<?> output) {
        if (!(output instanceof IAEItemStack aeItem)) return output;
        try {
            gtnr$rememberCurrentRequester();
            if (gtnr$completionOwners.isEmpty()) return output;

            ItemStack item = aeItem.getItemStack();
            if (item.getItem() == GameRegistry.findItem(ModList.NeoEcoAEExtension.ID, "temporary_crafting_order")
                || gtnr$isFakeCrafting()) {
                return output;
            }

            IGrid grid = ((CraftingCPUCluster) (Object) this).getGrid();
            for (String owner : gtnr$completionOwners) {
                CraftingCompletionService.completed(grid, owner, item);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            GTNeverReset.LOG.warn("could not record completed ECO crafting item", failure);
        }
        return output;
    }

    @Inject(method = GTNR_FINISH_TRACKING, at = @At("RETURN"), require = 0)
    private void gtnr$forgetRequesters(CallbackInfo callback) {
        gtnr$completionOwners.clear();
    }

    @Unique
    private void gtnr$rememberCurrentRequester() {
        String owner = ((CraftingCPUCluster) (Object) this).getSourcePlayer();
        if (owner != null && !owner.isEmpty()) gtnr$completionOwners.add(owner);
    }

    @Unique
    private boolean gtnr$isFakeCrafting() throws ReflectiveOperationException {
        // Only the real execution runtime has a live job. ECO also uses a placeholder runtime for free CPU slots.
        Object runtime = getClass().getMethod("runtime")
            .invoke(this);
        Class<?> runtimeType = runtime.getClass();
        if (!runtimeType.getName()
            .equals("cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingNativeRuntime")) {
            return false;
        }
        Object cpu = runtimeType.getMethod("cpu")
            .invoke(runtime);
        Object logic = cpu.getClass()
            .getMethod("getLogic")
            .invoke(cpu);
        Object job = logic.getClass()
            .getMethod("getJob")
            .invoke(logic);
        return job != null && (gtnr$readJobFlag(job, "fakeCrafting") || gtnr$readJobFlag(job, "vanillaFakeCrafting"));
    }

    @Unique
    private static boolean gtnr$readJobFlag(Object job, String name) throws ReflectiveOperationException {
        Field flag = job.getClass()
            .getDeclaredField(name);
        flag.setAccessible(true);
        return flag.getBoolean(job);
    }
}
