package com.xyp.gtneverreset.qa;

import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.glodblock.github.loader.ItemAndBlockHolder;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;

import appeng.api.AEApi;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.StorageName;
import appeng.container.implementations.ContainerPatternTermEx;
import appeng.tile.networking.TileWireless;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cn.dancingsnow.neoecoae.crafting.upload.PatternTargetSelector;
import cn.dancingsnow.neoecoae.crafting.upload.PatternUploadSession;
import cn.dancingsnow.neoecoae.crafting.upload.PatternUploadSessions;
import cn.dancingsnow.neoecoae.platform.ae2.upload.Ae2TerminalSource;
import cn.dancingsnow.neoecoae.platform.ae2.upload.Ae2UploadDiscovery;
import cn.dancingsnow.neoecoae.platform.ae2.upload.PatternUploadService;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;

/** Server-side integration checks using a real Neo ECO upload session. */
public final class NeoEcoPatternUploadChecks {

    private static final int CIRCUIT = 4;
    private static final FluidStack WATER = new FluidStack(FluidRegistry.WATER, 250);
    private static final FluidStack LAVA = new FluidStack(FluidRegistry.LAVA, 125);

    private NeoEcoPatternUploadChecks() {}

    public static void verify(EntityPlayerMP player, TileWireless access, CircuitMEPatternBuffer hatch,
        CrossRecipeMEPatternBuffer cross) throws ReflectiveOperationException {
        GTRecipeBuilder.builder()
            .itemInputs(GTUtility.getIntegratedCircuit(CIRCUIT))
            .fluidInputs(WATER.copy(), LAVA.copy())
            .itemOutputs(new ItemStack(Items.paper, 3))
            .duration(20)
            .eut(8)
            .addTo(RecipeMaps.mixerNonCellRecipes);

        var item = ItemAndBlockHolder.WIRELESS_PATTERN_TERM;
        var stack = new ItemStack(item);
        item.setEncryptionKey(stack, String.valueOf(access.getLocatableSerial()), "Neo ECO QA");
        item.injectAEPower(stack, 100000);
        player.inventory.setInventorySlotContents(0, stack);
        var host = (ITerminalHost) item.getGuiObject(stack, player.worldObj, player, 0, 2, 0);
        var container = new ContainerPatternTermEx(player.inventory, host);
        var previous = player.openContainer;
        player.openContainer = container;
        try {
            var source = Ae2TerminalSource.of(container);
            if (source == null || source.grid() == null || !source.canEdit(player)) {
                throw new AssertionError("extended pattern terminal has no editable network");
            }
            var session = PatternUploadSessions
                .open(new PatternUploadSession(player, source, container, Ae2UploadDiscovery::discover));
            check(session, container, source, hatch, false);
            check(session, container, source, hatch, true);
            var selector = GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(CIRCUIT));
            check(session, container, source, hatch, false, selector);
            if (Boolean.getBoolean("gtnr.circuit.pattern.programmable")) {
                var wrap = Class.forName("reobf.proghatches.item.ItemProgrammingCircuit")
                    .getMethod("wrap", ItemStack.class);
                check(session, container, source, hatch, false, (ItemStack) wrap.invoke(null, selector));
                System.out.println("[neoeco-upload-qa] PASS wrapped programming circuit");
            }
            check(
                session,
                container,
                source,
                hatch,
                false,
                selector,
                GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(CIRCUIT + 1)));
            hatch.toggleTerminalVisibility();
            cross.toggleTerminalVisibility();
            var factory = (UniversalJointFactory) cross.getConnectedControllers()
                .get(0);
            factory.setMachineMode(
                factory.getAvailableRecipeMaps()
                    .indexOf(RecipeMaps.maceratorRecipes));
            check(session, container, source, cross, true);
            System.out.println("[neoeco-upload-qa] PASS assigned mixer pool while controller is in macerator mode");
        } finally {
            PatternUploadSessions.logout(player);
            player.openContainer = previous;
            container.onContainerClosed(player);
        }
    }

    private static void check(PatternUploadSession session, ContainerPatternTermEx container, Ae2TerminalSource source,
        CircuitMEPatternBuffer hatch, boolean hint, ItemStack... circuits) {
        var player = session.player();
        var terminal = container.getPatternTerminal();
        var slots = source.slots();
        slots.set(source.slot(), null);
        slots.set(
            0,
            AEApi.instance()
                .definitions()
                .materials()
                .blankPattern()
                .maybeStack(1)
                .get());
        var inputs = terminal.getAEInventoryByName(StorageName.CRAFTING_INPUT);
        inputs.putAEStackInSlot(0, AEFluidStack.create(WATER.copy()));
        inputs.putAEStackInSlot(1, AEFluidStack.create(LAVA.copy()));
        inputs.putAEStackInSlot(2, null);
        inputs.putAEStackInSlot(3, null);
        for (int index = 0; index < circuits.length; index++)
            inputs.putAEStackInSlot(index + 2, AEItemStack.create(circuits[index]));
        terminal.getAEInventoryByName(StorageName.CRAFTING_OUTPUT)
            .putAEStackInSlot(0, AEItemStack.create(new ItemStack(Items.paper, 3)));
        if (hint) {
            String map = RecipeMaps.mixerNonCellRecipes.unlocalizedName;
            PatternUploadService.hint(
                player,
                container.windowId,
                map,
                GTUtility.getIntegratedCircuit(CIRCUIT),
                "Mixer",
                "gt:" + map,
                List.of());
        } else PatternUploadSessions.setHint(player, null);
        PatternUploadService.beforeEncoded(container, player);
        try {
            if (!terminal.encode(null, null, null, "QA", player.worldObj)) throw new AssertionError("encoding failed");
        } finally {
            PatternUploadService.afterEncoded(player);
        }
        var original = slots.get(source.slot())
            .copy();
        if (hint) {
            original.stackSize = 2;
            slots.set(source.slot(), original.copy());
        }
        if (CircuitPatternCodec.storedCircuit(original) != -1 || hint != (session.hint() != null)) {
            throw new AssertionError("unexpected circuit metadata or route hint before upload");
        }
        var targets = session.refresh();
        var choice = session.autoChoice();
        if (circuits.length > 1) {
            if (choice.selected != null || targets.size() != 1
                || targets.get(0).match.allowsAuto()
                || !ItemStack.areItemStacksEqual(original, slots.get(source.slot()))) {
                throw new AssertionError("conflicting circuits were accepted or changed the source");
            }
            System.out.println("[neoeco-upload-qa] PASS conflicting circuits rejected");
            return;
        }
        if (choice.selected == null || choice.selected.storageIdentity != hatch.getPatterns()
            || !choice.selected.match.allowsAuto()) {
            throw new AssertionError(
                "circuit hatch not selected: " + choice.reason
                    + " "
                    + targets.stream()
                        .map(target -> target.state + "/" + target.match.reason)
                        .toList());
        }
        var context = session.context();
        var result = session.upload(choice.selected.target, true);
        var stored = hatch.getPatterns()
            .getStackInSlot(choice.selected.freeSlot);
        ItemStack remaining = hint ? original.copy() : null;
        if (remaining != null) remaining.stackSize--;
        if (!result.succeeded() || !ItemStack.areItemStacksEqual(remaining, slots.get(source.slot()))
            || stored == null
            || stored.stackSize != 1
            || CircuitPatternCodec.circuit(CircuitPatternCodec.decode(stored, player.worldObj)) != CIRCUIT) {
            throw new AssertionError("automatic upload lost the selected circuit: " + result.reason);
        }
        var runtime = ((CircuitMEPatternBuffer.CircuitSlot) hatch.inventories()
            .next()).getPatternDetails();
        if (hatch instanceof CrossRecipeMEPatternBuffer
            && !RecipeMaps.mixerNonCellRecipes.unlocalizedName.equals(PatternRecipeMap.name(runtime.getPattern()))) {
            throw new AssertionError("ECO upload lost the verified recipe map");
        }
        if (CircuitPatternCodec.circuit(runtime) != CIRCUIT || runtime.getCondensedAEInputs().length != 2) {
            throw new AssertionError("hatch must request only the two fluids from AE");
        }
        if (PatternTargetSelector.evaluate(choice.selected.target, context, source.grid()).state
            != PatternTargetSelector.SlotState.DUPLICATE) {
            throw new AssertionError("the same source pattern was not detected as a duplicate after upload");
        }
        if (hint) {
            var replacement = original.copy();
            replacement.stackSize = 1;
            hatch.getPatterns()
                .setInventorySlotContents(choice.selected.freeSlot, replacement);
            if (session.undo()
                .succeeded() || !ItemStack.areItemStacksEqual(remaining, slots.get(source.slot()))) {
                throw new AssertionError("undo moved a replacement pattern");
            }
            hatch.getPatterns()
                .setInventorySlotContents(choice.selected.freeSlot, stored);
        }
        var undo = session.undo();
        var restored = slots.get(source.slot());
        if (!undo.succeeded() || hatch.getPatterns()
            .getStackInSlot(choice.selected.freeSlot) != null || !ItemStack.areItemStacksEqual(original, restored)) {
            throw new AssertionError("undo did not restore the terminal pattern: " + undo.reason);
        }
        System.out
            .println("[neoeco-upload-qa] PASS auto upload and undo, hint=" + hint + ", circuits=" + circuits.length);
    }
}
