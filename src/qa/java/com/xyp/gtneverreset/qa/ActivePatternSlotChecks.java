package com.xyp.gtneverreset.qa;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer.CircuitSlot;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME.PatternSlot;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputSlave;
import com.xyp.gtneverreset.common.me.PatternInputScheduler;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternGenerator;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternSlotSuper;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardModelState;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.StringFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEStack;
import appeng.container.ContainerNull;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.common.tileentities.machines.IDualInputInventory;

final class ActivePatternSlotChecks {

    private ActivePatternSlotChecks() {}

    static void verify(World world) throws Exception {
        verify(world, 32, GTNRMachineID.SuperCraftingInputME, GTNRMachineID.SuperCraftingInputSlave);
        verify(world, 36, GTNRMachineID.CircuitMEPatternBuffer, GTNRMachineID.CircuitMEPatternMirror);
        verify(world, 40, GTNRMachineID.CrossRecipeMEPatternBuffer, GTNRMachineID.CrossRecipeMEPatternMirror);
        verifyFullBuffer(world);
    }

    private static void verify(World world, int x, GTNRMachineID hatchId, GTNRMachineID mirrorId) throws Exception {
        var hatch = (SuperMTEHatchCraftingInputME) place(world, x, hatchId).getMetaTileEntity();
        var mirror = (SuperMTEHatchCraftingInputSlave) place(world, x + 1, mirrorId).getMetaTileEntity();
        int last = hatch.getPatternCount() - 1;
        var item = AEItemStack.create(new ItemStack(Items.clay_ball));
        var fluid = AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1_000));
        hatch.setInventorySlotContents(2, pattern(item, new ItemStack(Items.brick)));
        hatch.setInventorySlotContents(200, pattern(item, new ItemStack(Items.stick)));
        hatch.setInventorySlotContents(last, pattern(fluid, new ItemStack(Items.paper)));
        hatch.setInventorySlotContents(hatch.getManualSlotStart(), new ItemStack(Items.diamond));
        var slots = collect(hatch.inventories());
        require(slots.size() == 3, hatchId + " full inventory retains unfilled patterns");
        var first = slots.get(0);
        var end = slots.get(2);
        require(
            !hatch.activeInventories(false)
                .hasNext(),
            hatchId + " empty slots stay inactive with shared items");

        require(mirror.trySetMasterFromCoord(x, 80, 0) == hatch, mirrorId + " bind to master");
        var copied = mirror.getCopiedData(null);
        copied.setBoolean("reverseRecipes", true);
        require(mirror.pasteCopiedData(null, copied), mirrorId + " reverse pattern order");

        require(end.insertItemsAndFluids(delivery(fluid)), hatchId + " accept a fluid delivery");
        require(first.insertItemsAndFluids(delivery(item)), hatchId + " accept an item delivery");
        require(collect(hatch.activeInventories(false)).equals(List.of(first, end)), hatchId + " physical slot order");
        require(
            collect(PatternInputScheduler.activeInventories(mirror)).equals(List.of(end, first)),
            mirrorId + " indexed reverse order");
        verifyScheduler(hatch, mirror);

        first.getItemInputs()[0].stackSize = 0;
        require(
            collect(hatch.activeInventories(false)).equals(List.of(end)),
            hatchId + " consumed slot drops from index");
        require(first.insertItemsAndFluids(delivery(item)), hatchId + " accept delivery after consuming");
        require(
            collect(hatch.activeInventories(false)).equals(List.of(first, end)),
            hatchId + " spent slot reactivates");

        NBTTagCompound saved = new NBTTagCompound();
        hatch.saveNBTData(saved);
        var restored = (SuperMTEHatchCraftingInputME) place(world, x + 2, hatchId).getMetaTileEntity();
        restored.loadNBTData(saved);
        var restoredActive = collect(restored.activeInventories(false));
        require(
            restoredActive.size() == 2 && restoredActive.get(0)
                .getStoredItems()
                .size() == 1
                && restoredActive.get(1)
                    .getStoredFluids()
                    .size() == 1,
            hatchId + " restore item and fluid slots from NBT");

        hatch.setInventorySlotContents(last, null);
        require(
            collect(hatch.activeInventories(false)).equals(List.of(first)),
            hatchId + " removed pattern's buffered refund is not indexed");
        require(
            collect(PatternInputScheduler.activeInventories(mirror)).equals(List.of(first)),
            mirrorId + " removed buffer disappears from mirror");
        require(end.insertItemsAndFluids(delivery(fluid)), hatchId + " late delivery fixture");
        hatch.setInventorySlotContents(last, pattern(fluid, new ItemStack(Items.paper)));
        require(
            collect(hatch.activeInventories(false)).equals(List.of(first)),
            hatchId + " delivery to detached slot does not activate its replacement");

        verifyWildcard(world, hatch, hatchId);
    }

    private static void verifyScheduler(SuperMTEHatchCraftingInputME hatch, SuperMTEHatchCraftingInputSlave mirror) {
        var scheduler = new PatternInputScheduler();
        for (boolean startsWithMaster : new boolean[] { true, false }) {
            scheduler.beginPass(startsWithMaster ? List.of(hatch, mirror) : List.of(mirror, hatch), true);
            int selections = 0;
            while (scheduler.selectNext()) {
                scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
                selections++;
            }
            require(selections == 2, "master and mirror must only enqueue each buffered slot once");
            require(
                scheduler.alreadyChecked(hatch) == startsWithMaster,
                "native fallback must retain master precedence");
            require(
                scheduler.alreadyChecked(mirror) != startsWithMaster,
                "native fallback must skip mirrors whose slots were already checked");
            scheduler.endPass();
        }
        // Simulate a one-attempt budget. The second slice sees a reversed, freshly enumerated mirror.
        scheduler.beginPass(List.of(hatch), true);
        require(scheduler.selectNext(), "first slice selects a pattern");
        scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
        scheduler.yieldPass();
        require(!scheduler.inPass(), "yield releases live pattern inventories");
        scheduler.beginPass(List.of(mirror), true);
        require(scheduler.selectNext(), "second slice selects the remaining attempt");
        scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
        scheduler.yieldPass();
        scheduler.beginPass(List.of(mirror), true);
        require(!scheduler.selectNext(), "failed pattern slices must give native inputs a turn");
        require(!scheduler.alreadyChecked(mirror), "a changed snapshot must remain available to native checking");
        scheduler.yieldPass();

        scheduler.beginPass(List.of(hatch), true);
        require(scheduler.selectNext(), "native turn permits a fresh pattern scan on the next slice");
        scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
        scheduler.yieldPass();
        scheduler.endPass();
        scheduler.beginPass(List.of(hatch), true);
        int freshSelections = 0;
        while (scheduler.selectNext()) {
            scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
            freshSelections++;
        }
        require(freshSelections == 2 && scheduler.alreadyChecked(hatch), "stopping discards the suspended scan");
        scheduler.endPass();

        scheduler.beginPass(List.of(mirror), true);
        require(scheduler.selectNext(), "reversed mirror starts a split scan");
        scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
        scheduler.yieldPass();
        scheduler.beginPass(List.of(mirror), true);
        require(scheduler.selectNext(), "unchanged mirror resumes its split scan");
        scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
        require(!scheduler.selectNext() && scheduler.alreadyChecked(mirror), "no second scan of a stable mirror");
        scheduler.endPass();

        for (int change = 0; change < 4; change++) {
            scheduler.beginPass(List.of(hatch), true, RecipeMaps.compressorRecipes, null, 32);
            require(scheduler.selectNext(), "start invalidation check");
            scheduler.finishSelection(
                false,
                change == 0 ? CheckRecipeResultRegistry.ITEM_OUTPUT_FULL
                    : CheckRecipeResultRegistry.insufficientPower(64));
            scheduler.yieldPass();
            if (change == 1) hatch.setInventorySlotContents(hatch.getManualSlotStart(), new ItemStack(Items.emerald));
            scheduler.beginPass(
                List.of(hatch),
                true,
                change == 2 ? RecipeMaps.extractorRecipes : RecipeMaps.compressorRecipes,
                null,
                change == 3 ? 64 : 32);
            require(scheduler.selectNext(), "resumed scan preserves the remaining attempt");
            scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
            require(
                !scheduler.selectNext() && !scheduler.alreadyChecked(hatch),
                "output blockage or changed shared inputs, mode or power must permit a live retry: " + change);
            scheduler.endPass();
        }
    }

    private static void verifyFullBuffer(World world) {
        var hatch = (SuperMTEHatchCraftingInputME) place(world, 43, GTNRMachineID.CrossRecipeMEPatternBuffer)
            .getMetaTileEntity();
        var item = AEItemStack.create(new ItemStack(Items.clay_ball));
        for (int i = 0; i < hatch.getPatternCount(); i++)
            hatch.setInventorySlotContents(i, pattern(item, new ItemStack(Items.brick)));
        for (var slot : collect(hatch.inventories()))
            require(slot.insertItemsAndFluids(delivery(item)), "fill each cross-recipe slot");

        var scheduler = new PatternInputScheduler();
        var shortage = CheckRecipeResultRegistry.insufficientPower(128);
        int attempts = 0;
        do {
            scheduler.beginPass(List.of(hatch), true, RecipeMaps.compressorRecipes, null, 32);
            for (int i = 0; i < 20; i++) {
                require(scheduler.selectNext(), "resume the next group of live slots");
                scheduler.finishSelection(false, attempts++ == 0 ? shortage : CheckRecipeResultRegistry.NO_RECIPE);
            }
            scheduler.yieldPass();
        } while (attempts < 540);
        scheduler.beginPass(List.of(hatch), true, RecipeMaps.compressorRecipes, null, 32);
        require(
            !scheduler.selectNext() && scheduler.alreadyChecked(hatch)
                && scheduler.nativeInputResult(CheckRecipeResultRegistry.NO_RECIPE) == shortage,
            "540 failed slots must reach ordinary inputs once and retain the first slice's power failure");
        scheduler.endPass();
    }

    private static void verifyWildcard(World world, SuperMTEHatchCraftingInputME hatch, GTNRMachineID hatchId)
        throws Exception {
        ItemStack encoded = GTNRItemList.WildcardPattern.get(1);
        WildcardPatternGenerator.markAsWildcard(encoded);
        WildcardModelState.setInputs(encoded, List.of(new PrefixIOComponent(OrePrefixes.ingot, 1)));
        WildcardModelState.setOutputs(encoded, List.of(new PrefixIOComponent(OrePrefixes.plate, 1)));
        WildcardModelState.setFilters(encoded, List.of(new StringFilterComponent("^(Iron|Copper)$", true)));
        hatch.setInventorySlotContents(77, encoded);
        PatternSlot<?> wildcard = collect(hatch.inventories()).get(1);
        require(
            !collect(hatch.activeInventories(false)).contains(wildcard),
            hatchId + " empty wildcard stays inactive");

        if (wildcard instanceof WildcardPatternSlotSuper ordinary) {
            var variants = ordinary.getExpandedDetails(encoded, world);
            require(variants.size() == 2, hatchId + " expands two ordinary variants");
            for (var variant : variants) {
                require(ordinary.canAcceptPattern(variant), hatchId + " accepts next empty ordinary variant");
                ordinary.setActivePatternDetails(variant);
                require(
                    ordinary.insertItemsAndFluids(delivery(variant.getAEInputs()[0])),
                    hatchId + " inserts ordinary wildcard");
                verifyActiveWildcard(hatch, ordinary, variant, hatchId);
            }
            return;
        }

        var recipes = CircuitSlot.class.getDeclaredMethod("recipes");
        recipes.setAccessible(true);
        var variants = (List<?>) recipes.invoke(wildcard);
        require(variants.size() == 2, hatchId + " expands two circuit variants");
        var variantType = variants.get(0)
            .getClass();
        var details = variantType.getDeclaredField("details");
        details.setAccessible(true);
        var insert = CircuitSlot.class.getDeclaredMethod("insert", variantType, MEInventoryCrafting.class);
        insert.setAccessible(true);
        for (var variant : variants) {
            var active = (ICraftingPatternDetails) details.get(variant);
            require(
                (boolean) insert.invoke(wildcard, variant, delivery(active.getAEInputs()[0])),
                hatchId + " inserts circuit wildcard");
            verifyActiveWildcard(hatch, wildcard, active, hatchId);
        }
    }

    private static void verifyActiveWildcard(SuperMTEHatchCraftingInputME hatch, PatternSlot<?> wildcard,
        ICraftingPatternDetails active, GTNRMachineID hatchId) {
        require(
            collect(hatch.activeInventories(false)).contains(wildcard) && active.equals(wildcard.getPatternDetails()),
            hatchId + " active iterator exposes current wildcard variant");
        wildcard.getItemInputs()[0].stackSize = 0;
        require(
            !collect(hatch.activeInventories(false)).contains(wildcard),
            hatchId + " spent wildcard becomes inactive");
    }

    private static ItemStack pattern(IAEStack<?> input, ItemStack output) {
        ItemStack pattern = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        NBTTagList in = new NBTTagList();
        in.appendTag(input.toNBTGeneric());
        NBTTagList out = new NBTTagList();
        out.appendTag(
            AEItemStack.create(output)
                .toNBTGeneric());
        var tag = new NBTTagCompound();
        tag.setTag("in", in);
        tag.setTag("out", out);
        pattern.setTagCompound(tag);
        return pattern;
    }

    private static MEInventoryCrafting delivery(IAEStack<?> input) {
        var delivery = new MEInventoryCrafting(new ContainerNull(), 1, 1);
        delivery.setInventorySlotContents(0, input.copy());
        return delivery;
    }

    private static <T extends IDualInputInventory> List<T> collect(Iterator<T> slots) {
        List<T> result = new ArrayList<>();
        slots.forEachRemaining(result::add);
        return result;
    }

    private static BaseMetaTileEntity place(World world, int x, GTNRMachineID id) {
        world.setBlock(x, 80, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, 80, 0);
        tile.setInitialValuesAsNBT(null, (short) id.id);
        return tile;
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
