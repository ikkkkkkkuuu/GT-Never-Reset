package com.xyp.gtneverreset.common.gui.container;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.api.mixinHelper.ITerminalVisibilityToggle;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.gui.WirelessTerminalGuiHandler;
import com.xyp.gtneverreset.common.me.InterfaceTerminalLocation;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.CapacityCards;
import com.xyp.gtneverreset.common.me.routing.ProviderScore;
import com.xyp.gtneverreset.common.me.routing.RecipeRoutingSearch;
import com.xyp.gtneverreset.common.me.routing.RecipeRoutingTasks;
import com.xyp.gtneverreset.common.me.routing.RememberedChoices;
import com.xyp.gtneverreset.common.me.routing.ae2.GridAccess;
import com.xyp.gtneverreset.common.me.routing.ae2.Patterns;
import com.xyp.gtneverreset.common.me.routing.ae2.ProviderCompat;
import com.xyp.gtneverreset.common.packet.InterfacePatternTarget;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.RecipeIngredientReplacement;
import com.xyp.gtneverreset.common.packet.RecipeTransferPayload;
import com.xyp.gtneverreset.common.packet.StorageFluidRequest;
import com.xyp.gtneverreset.common.packet.WirelessHighlightPacket;
import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches.Batch;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches.Machine;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches.Query;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches.Status;
import com.xyp.gtneverreset.common.terminal.TerminalFluidTransactions;
import com.xyp.gtneverreset.common.terminal.TerminalPatternState;
import com.xyp.gtneverreset.common.terminal.TerminalPatternUpload;
import com.xyp.gtneverreset.common.terminal.WirelessTerminalSession;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;
import com.xyp.gtneverreset.utils.enums.WirelessTerminalGuiType;

import appeng.api.config.PinsRows;
import appeng.api.config.SecurityPermissions;
import appeng.api.config.Settings;
import appeng.api.config.YesNo;
import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.storage.IBaseMonitor;
import appeng.api.parts.IInterfaceTerminal;
import appeng.api.parts.IPatternTerminalEx;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IAEStackType;
import appeng.api.util.IInterfaceViewable;
import appeng.container.ContainerOpenContext;
import appeng.container.PrimaryGui;
import appeng.container.implementations.ContainerCraftAmount;
import appeng.container.implementations.ContainerInterfaceTerminal;
import appeng.container.implementations.ContainerPatternTerm;
import appeng.container.slot.AppEngSlot;
import appeng.container.slot.SlotPatternTerm;
import appeng.container.slot.SlotRestrictedInput;
import appeng.container.sync.ActionHandler;
import appeng.container.sync.StreamCodecs;
import appeng.container.sync.SyncRegistrar;
import appeng.container.sync.handlers.BooleanSyncHandler;
import appeng.container.sync.handlers.IntSyncHandler;
import appeng.core.AEConfig;
import appeng.core.sync.GuiBridge;
import appeng.helpers.IInterfaceHost;
import appeng.helpers.InventoryAction;
import appeng.helpers.MonitorableAction;
import appeng.items.misc.ItemEncodedPattern;
import appeng.tile.inventory.AppEngInternalInventory;
import appeng.tile.inventory.IAEStackInventory;
import appeng.util.Platform;
import appeng.util.item.AEItemStack;

/**
 * One server container that keeps AE2's storage/pattern terminal active while delegating
 * interface-terminal discovery and clicks to AE2's original implementation.
 */
public final class QuickEncodingTerminalContainer extends ContainerPatternTerm {

    public static final int STORAGE_COLUMNS = 6;
    public static final int VIEW_CELL_SLOT_COUNT = 2;
    private static final Field TRACKED_BY_ID = findTrackedById();
    private static final Field TRACKED = findField(ContainerInterfaceTerminal.class, "tracked");
    private static final Method SYNC_INTERFACE_SLOT = findInterfaceSlotSync();
    private static final Field CRAFTING_MATRIX = findField(ContainerPatternTerm.class, "craftingMatrix");
    private static final Field INTERNAL_SIZE = findField(AppEngInternalInventory.class, "size");
    private static final Field INTERNAL_ITEMS = findField(AppEngInternalInventory.class, "inv");
    private static final Field AE_STACK_INVENTORY_SIZE = findField(IAEStackInventory.class, "size");
    private static final Method NATIVE_ENCODE = findMethod(ContainerPatternTerm.class, "encode");

    private final ContainerInterfaceTerminal interfaceDelegate;
    private final SlotRestrictedInput blankPatternSlot;
    private final SlotRestrictedInput encodedPatternSlot;
    public final BooleanSyncHandler invertedSync;
    public final BooleanSyncHandler arcaneModeSync;
    public final BooleanSyncHandler arcaneWorkbenchViewSync;
    public final BooleanSyncHandler combineSync;
    public final BooleanSyncHandler prioritizeFluidsSync;
    public final BooleanSyncHandler keepNonConsumablesSync;
    public final IntSyncHandler activePageSync;
    public final IntSyncHandler processingGridSizeSync;
    public final IntSyncHandler craftingPinRowsSync;
    public final IntSyncHandler playerPinRowsSync;
    public final ActionHandler<Boolean> setInvertedAction;
    public final ActionHandler<Boolean> setCombineAction;
    public final ActionHandler<Integer> setPrioritizeFluidsAction;
    public final ActionHandler<Boolean> setKeepNonConsumablesAction;
    public final ActionHandler<Integer> setProcessingGridSizeAction;
    public final ActionHandler<Integer> setPinRowsAction;
    public final ActionHandler<Void> refreshPinsAction;
    public final ActionHandler<RecipeTransferPayload> transferRecipeAction;
    public final ActionHandler<RecipeIngredientReplacement> replaceRecipeIngredientAction;
    public final ActionHandler<InterfacePatternTarget> placeEncodedPatternAction;
    public final ActionHandler<Integer> takeBlankPatternAction;
    public final ActionHandler<Integer> takeEncodedPatternAction;
    public final ActionHandler<InterfacePatternTarget> clickInterfacePatternAction;
    public final ActionHandler<InterfacePatternTarget> shiftClickInterfacePatternAction;
    public final ActionHandler<Integer> storeOneFromInventoryAction;
    public final ActionHandler<StorageFluidRequest> fillOneFluidUnitAction;
    public final ActionHandler<StorageFluidRequest> storeOneFluidUnitAction;
    public final ActionHandler<StorageFluidRequest> craftFluidAction;
    public final ActionHandler<Void> quickEncodeAction;
    public final ActionHandler<Boolean> quickEncodeAndMoveToInventoryAction;
    private final ActionHandler<InterfacePatternTarget> encodeAndPlacePatternAction;
    private final ActionHandler<Query> queryRecipePoolMatchesAction;
    private final ActionHandler<Long> uploadRecipePoolMatchAction;
    private final ActionHandler<Long> extractRecipePoolConflictAction;
    private final ActionHandler<Long> highlightRecipePoolProviderAction;
    private final ActionHandler<Batch> recipePoolMatchesAction;
    private final ActionHandler<Long> replaceRecipePoolConflictAction;
    private final ActionHandler<Integer> undoUploadAction;
    private final ActionHandler<Status> undoResultAction;
    private final IntSyncHandler uploadIdSync;
    private final TerminalPatternState patternState;
    private final Runnable syncPatternSlots = super::detectAndSendChanges;
    private TerminalFluidTransactions.EmptyContainerCache emptyContainers;
    private boolean appliedCraftingMode;
    private boolean appliedCraftingModeInitialized;
    private PinsRows nativeCraftingPinRows = PinsRows.DISABLED;
    private PinsRows nativePlayerPinRows = PinsRows.DISABLED;
    private boolean nativePinRowsCaptured;
    private boolean encodingWithLogicalInventorySize;
    private ItemStack pendingRecipeUpload;

    private int recipePoolRequestId;
    private int recipePoolSnapshotId;
    private RecipePoolMatches recipePoolMatches;
    private int incomingRecipePoolSnapshotId;
    private final List<Machine> incomingRecipePoolMatches = new ArrayList<>();
    private RecipePoolSearch recipePoolSearch;
    private TerminalPatternUpload lastUpload;
    private int uploadId;
    private Status undoResult;

    public QuickEncodingTerminalContainer(InventoryPlayer inventoryPlayer, ITerminalHost host) {
        super(inventoryPlayer, host, true);
        ContainerOpenContext context = new ContainerOpenContext(host);
        context.setWorld(inventoryPlayer.player.worldObj);
        context.setX(getDualTerminal().getInventorySlot());
        context.setY(0);
        context.setZ(0);
        context.setSide(ForgeDirection.UNKNOWN);
        setOpenContext(context);
        expandCraftingMatrix();
        blankPatternSlot = findPatternSlot(SlotRestrictedInput.PlacableItemType.BLANK_PATTERN);
        encodedPatternSlot = findPatternSlot(SlotRestrictedInput.PlacableItemType.ENCODED_PATTERN);
        patternState = new TerminalPatternState(getDualTerminal(), inputsSync::get, outputsSync::get);
        patternState.loadPatternSnapshots(isCraftingMode());
        appliedCraftingMode = isCraftingMode();
        appliedCraftingModeInitialized = true;

        SyncRegistrar sync = syncRegistrar();
        uploadIdSync = sync.intSync("patternUploadId");
        arcaneModeSync = sync.booleanSync("arcaneMode");
        arcaneWorkbenchViewSync = sync.booleanSync("arcaneWorkbenchView")
            .onServerChange((oldValue, newValue) -> getDualTerminal().setArcaneWorkbenchView(newValue));
        invertedSync = sync.booleanSync("inverted")
            .onServerChange((oldValue, newValue) -> getExtendedPatternTerminal().setInverted(newValue));
        combineSync = sync.booleanSync("combine");
        prioritizeFluidsSync = sync.booleanSync("prioritizeFluids");
        keepNonConsumablesSync = sync.booleanSync("keepNonConsumables");
        activePageSync = sync.intSync("activePage")
            .onServerChange((oldValue, newValue) -> getExtendedPatternTerminal().setActivePage(newValue));
        processingGridSizeSync = sync.intSync("processingGridSize");
        craftingPinRowsSync = sync.intSync("craftingPinRows");
        playerPinRowsSync = sync.intSync("playerPinRows");
        setInvertedAction = sync.actionC2S("setInverted", StreamCodecs.booleanValue())
            .onServerAction(this::applyInverted);
        setCombineAction = sync.actionC2S("setCombine", StreamCodecs.booleanValue())
            .onServerAction(this::applyCombine);
        setPrioritizeFluidsAction = sync.actionC2S("setPrioritizeFluids", StreamCodecs.intValue())
            .onServerAction(this::applyPrioritizeFluids);
        setKeepNonConsumablesAction = sync.actionC2S("setKeepNonConsumables", StreamCodecs.booleanValue())
            .onServerAction(this::applyKeepNonConsumables);
        setProcessingGridSizeAction = sync.actionC2S("setProcessingGridSize", StreamCodecs.intValue())
            .onServerAction(this::applyProcessingGridSize);
        setPinRowsAction = sync.actionC2S("setPinRows", StreamCodecs.intValue())
            .onServerAction(this::applyPinRows);
        refreshPinsAction = sync.actionC2S("refreshPins")
            .onServerAction(() -> updatePins(true));
        transferRecipeAction = sync.actionC2S("transferRecipe", RecipeTransferPayload.CODEC)
            .onServerAction(this::applyRecipeTransfer);
        replaceRecipeIngredientAction = sync.actionC2S("replaceRecipeIngredient", RecipeIngredientReplacement.CODEC)
            .onServerAction(this::applyRecipeIngredient);
        placeEncodedPatternAction = sync.actionC2S("placeEncodedPattern", InterfacePatternTarget.CODEC)
            .onServerAction(this::placeEncodedPattern);
        takeBlankPatternAction = sync.actionC2S("takeBlankPattern", StreamCodecs.intValue())
            .onServerAction(action -> clickPatternSlot(blankPatternSlot, action));
        takeEncodedPatternAction = sync.actionC2S("takeEncodedPattern", StreamCodecs.intValue())
            .onServerAction(action -> {
                pendingRecipeUpload = null;
                clickPatternSlot(encodedPatternSlot, action);
            });
        clickInterfacePatternAction = sync.actionC2S("clickInterfacePattern", InterfacePatternTarget.CODEC)
            .onServerAction(target -> performInterfacePatternAction(target, InventoryAction.PICKUP_OR_SET_DOWN));
        shiftClickInterfacePatternAction = sync.actionC2S("shiftClickInterfacePattern", InterfacePatternTarget.CODEC)
            .onServerAction(target -> performInterfacePatternAction(target, InventoryAction.SHIFT_CLICK));
        storeOneFromInventoryAction = sync.actionC2S("storeOneFromInventory", StreamCodecs.intValue())
            .onServerAction(this::storeOneFromInventory);
        fillOneFluidUnitAction = sync.actionC2S("fillOneFluidUnit", StorageFluidRequest.CODEC)
            .onServerAction(this::fillOneFluidUnit);
        storeOneFluidUnitAction = sync.actionC2S("storeOneFluidUnit", StorageFluidRequest.CODEC)
            .onServerAction(this::storeOneFluidUnit);
        craftFluidAction = sync.actionC2S("craftFluid", StorageFluidRequest.CODEC)
            .onServerAction(this::openFluidCraftAmount);
        quickEncodeAction = sync.actionC2S("quickEncode")
            .onServerAction(this::quickEncode);
        quickEncodeAndMoveToInventoryAction = sync.actionC2S("quickEncodeAndMove", StreamCodecs.booleanValue())
            .onServerAction(this::quickEncodeAndMoveToInventory);
        encodeAndPlacePatternAction = sync.actionC2S("encodeAndPlacePattern", InterfacePatternTarget.CODEC)
            .onServerAction(target -> placeEncodedPattern(target, quickEncode()));
        if (Platform.isServer()) {
            nativeCraftingPinRows = getCraftingPinsRows();
            nativePlayerPinRows = getPlayerPinsRows();
            nativePinRowsCaptured = true;
            getExtendedPatternTerminal().setInverted(false);
            getExtendedPatternTerminal().setActivePage(0);
            invertedSync.set(false);
            combineSync.set(getDualTerminal().shouldCombine());
            prioritizeFluidsSync.set(getDualTerminal().shouldPrioritizeFluids());
            keepNonConsumablesSync.set(getDualTerminal().shouldKeepNonConsumables());
            activePageSync.set(0);
            processingGridSizeSync.set(getDualTerminal().getProcessingGridSize());
            int craftingPinRows = getDualTerminal().getCraftingPinRows(getCraftingPinsRows().ordinal());
            int playerPinRows = getDualTerminal().getPlayerPinRows(getPlayerPinsRows().ordinal());
            applyPinRows(packPinRows(craftingPinRows, playerPinRows));
        }

        queryRecipePoolMatchesAction = sync.actionC2S("queryRecipePoolMatches", Query.CODEC)
            .onServerAction(query -> queueRecipePoolMatches(query, Status.READY));
        uploadRecipePoolMatchAction = sync.actionC2S("uploadRecipePoolMatch", StreamCodecs.longValue())
            .onServerAction(this::uploadRecipePoolMatch);
        extractRecipePoolConflictAction = sync.actionC2S("extractRecipePoolConflict", StreamCodecs.longValue())
            .onServerAction(this::extractRecipePoolConflict);
        highlightRecipePoolProviderAction = sync.actionC2S("highlightRecipePoolProvider", StreamCodecs.longValue())
            .onServerAction(this::highlightRecipePoolProvider);
        recipePoolMatchesAction = sync.actionS2C("recipePoolMatches", Batch.CODEC)
            .onClientAction(this::receiveRecipePoolMatches);
        replaceRecipePoolConflictAction = sync.actionC2S("replaceRecipePoolConflict", StreamCodecs.longValue())
            .onServerAction(this::replaceRecipePoolConflict);
        undoUploadAction = sync.actionC2S("undoPatternUpload", StreamCodecs.intValue())
            .onServerAction(this::undoPatternUpload);
        undoResultAction = sync.actionS2C("patternUndoResult", StreamCodecs.enumValue(Status.class))
            .onClientAction(status -> undoResult = status);

        interfaceDelegate = new ContainerInterfaceTerminal(inventoryPlayer, (IInterfaceTerminal) host);
    }

    public ContainerInterfaceTerminal getInterfaceDelegate() {
        return interfaceDelegate;
    }

    @Override
    public void detectAndSendChanges() {
        // ContainerPatternTerm.encode() synchronizes while encodeWithInventorySizes
        // temporarily exposes only the logical recipe slots. Allowing that sync
        // would shrink AE2's tracked snapshot and make its next full diff walk
        // beyond the snapshot array.
        if (encodingWithLogicalInventorySize) return;
        if (Platform.isServer()) {
            if (lastUpload != null && lastUpload.expired((EntityPlayerMP) getPlayerInv().player)) lastUpload = null;
            uploadIdSync.set(lastUpload == null ? 0 : uploadId);
            IPatternTerminalEx terminal = getExtendedPatternTerminal();
            arcaneModeSync.set(!isCraftingMode() && getDualTerminal().hasArcaneLayout());
            arcaneWorkbenchViewSync.set(getDualTerminal().isArcaneWorkbenchView());
            invertedSync.set(terminal.isInverted());
            combineSync.set(getDualTerminal().shouldCombine());
            prioritizeFluidsSync.set(getDualTerminal().shouldPrioritizeFluids());
            keepNonConsumablesSync.set(getDualTerminal().shouldKeepNonConsumables());
            activePageSync.set(terminal.getActivePage());
            processingGridSizeSync.set(getDualTerminal().getProcessingGridSize());
            craftingPinRowsSync.set(getDualTerminal().getCraftingPinRows(getCraftingPinsRows().ordinal()));
            playerPinRowsSync.set(getDualTerminal().getPlayerPinRows(getPlayerPinsRows().ordinal()));
        }
        // AE2 also rebuilds the entire matrix on first sync and after loading or encoding a pattern.
        getDualTerminal().batchPatternChanges(syncPatternSlots);
        // AE2's interface-terminal container assumes its actionable node can
        // never disappear after construction. A wireless terminal can lose
        // that node while this combined GUI is still open (for example after
        // disconnecting or moving out of range), so do not tick the delegate
        // until the node exists again.
        if (Platform.isServer() && getDualTerminal().getActionableNode() != null) {
            interfaceDelegate.detectAndSendChanges();
        }
    }

    @Override
    public boolean isValidForSlot(Slot slot, ItemStack stack) {
        // Keep AE2's original slots and their stored cells available for extraction.
        return !isLegacyViewCellSlot(slot) && super.isValidForSlot(slot, stack);
    }

    public static boolean isLegacyViewCellSlot(Slot slot) {
        return slot instanceof SlotRestrictedInput restricted
            && restricted.getItemType() == SlotRestrictedInput.PlacableItemType.VIEW_CELL
            && restricted.getSlotIndex() >= VIEW_CELL_SLOT_COUNT;
    }

    @Override
    public int getPatternInputsWidth() {
        return 4;
    }

    @Override
    public int getPatternInputsHeigh() {
        return DualTerminalGuiObject.PATTERN_SLOT_COUNT / 4;
    }

    @Override
    public int getPatternInputPages() {
        return 1;
    }

    @Override
    public int getPatternOutputsWidth() {
        return 4;
    }

    @Override
    public int getPatternOutputsHeigh() {
        return DualTerminalGuiObject.PATTERN_SLOT_COUNT / 4;
    }

    @Override
    public int getPatternOutputPages() {
        return 1;
    }

    /**
     * AE2 cannot map this FML-owned container class back through GuiBridge.
     * Preserve the terminal item slot explicitly so crafting amount/confirm
     * sub-screens can return to this exact combined terminal.
     */
    @Override
    public PrimaryGui createPrimaryGui() {
        return new QuickTerminalPrimaryGui(getDualTerminal().getPrimaryGuiIcon(), getDualTerminal().getInventorySlot());
    }

    public void requestInverted(boolean inverted) {
        invertedSync.setLocalValue(inverted);
        setInvertedAction.send(inverted);
    }

    public boolean isCombineEnabled() {
        return combineSync.get();
    }

    public void requestCombine(boolean combine) {
        combineSync.setLocalValue(combine);
        setCombineAction.send(combine);
    }

    public boolean isPrioritizeFluidsEnabled() {
        return prioritizeFluidsSync.get();
    }

    public boolean isKeepNonConsumablesEnabled() {
        return keepNonConsumablesSync.get();
    }

    public void requestKeepNonConsumables(boolean keep) {
        keepNonConsumablesSync.setLocalValue(keep);
        setKeepNonConsumablesAction.send(keep);
    }

    public void requestPrioritizeFluids(boolean prioritizeFluids, boolean sortOnly) {
        if (!sortOnly) prioritizeFluidsSync.setLocalValue(prioritizeFluids);
        setPrioritizeFluidsAction.send(sortOnly ? 2 : prioritizeFluids ? 1 : 0);
    }

    public void requestProcessingGridSize(int gridSize) {
        processingGridSizeSync.setLocalValue(4);
        setProcessingGridSizeAction.send(4);
    }

    public int visibleCraftingPinRows() {
        return clampVisualPinRows(craftingPinRowsSync.get(), AEConfig.instance.maxCraftingPinRows);
    }

    public int visiblePlayerPinRows() {
        return clampVisualPinRows(playerPinRowsSync.get(), AEConfig.instance.maxPlayerPinRows);
    }

    public void requestPinRows(int craftingRows, int playerRows) {
        // A lower local display limit must not shrink the other section on the server.
        int normalizedCrafting = clampVisualPinRows(craftingRows, AEConfig.instance.maxCraftingPinRows);
        int normalizedPlayer = clampVisualPinRows(playerRows, AEConfig.instance.maxPlayerPinRows);
        if (normalizedCrafting == visibleCraftingPinRows()) normalizedCrafting = craftingPinRowsSync.get();
        if (normalizedPlayer == visiblePlayerPinRows()) normalizedPlayer = playerPinRowsSync.get();
        craftingPinRowsSync.setLocalValue(normalizedCrafting);
        playerPinRowsSync.setLocalValue(normalizedPlayer);
        setPinRowsAction.send(packPinRows(normalizedCrafting, normalizedPlayer));
    }

    /**
     * Craft confirmation and other sub-screens can receive pin updates while this terminal is not the active client
     * screen. Ask the server for the authoritative pin list again when the combined terminal is restored.
     */
    public void requestPinRefresh() {
        refreshPinsAction.send();
    }

    /** Updates the visible tab immediately; authoritative slot contents arrive from the server action. */
    public void requestRecipeTransfer(RecipeTransferPayload payload) {
        boolean arcane = payload.hasArcaneLayout();
        arcaneModeSync.setLocalValue(arcane);
        arcaneWorkbenchViewSync.setLocalValue(true);
        craftingModeSync.setLocalValue(payload.isCrafting());
        if (!payload.isCrafting()) {
            processingGridSizeSync.setLocalValue(4);
            invertedSync.setLocalValue(payload.isInverted());
        }
        activePageSync.setLocalValue(0);
        replaceRecipeSlots(payload);
        transferRecipeAction.send(payload);
    }

    public void requestRecipeIngredientReplacement(IAEStack<?> from, IAEStack<?> to) {
        RecipeIngredientReplacement replacement = new RecipeIngredientReplacement(from, to);
        // AE flushes dirty inventories before actions; send before prediction so the server still sees the old input.
        replaceRecipeIngredientAction.send(replacement);
        applyRecipeIngredientToInputs(replacement, isCraftingMode());
    }

    public void requestPlaceEncodedPattern(InterfacePatternTarget target) {
        if (target != null) placeEncodedPatternAction.send(target);
    }

    public void requestEncodeAndPlacePattern(InterfacePatternTarget target) {
        encodeAndPlacePatternAction.send(target);
    }

    public ItemStack getEncodedPatternOutput() {
        return encodedPatternSlot.getStack();
    }

    public void requestRecipePoolMatches(String poolId, String localizedCategory) {
        recipePoolMatches = null;
        incomingRecipePoolMatches.clear();
        queryRecipePoolMatchesAction.send(new Query(++recipePoolRequestId, poolId, localizedCategory));
    }

    public RecipePoolMatches getRecipePoolMatches() {
        return recipePoolMatches;
    }

    public boolean requestRecipePoolMatchUpload(int row, boolean extractDuplicates) {
        if (recipePoolMatches == null || row < 0
            || row >= recipePoolMatches.machines()
                .size()
            || !recipePoolMatches.machines()
                .get(row)
                .available())
            return false;
        recipePoolMatches = null;
        incomingRecipePoolMatches.clear();
        uploadRecipePoolMatchAction.send(recipePoolSelection(extractDuplicates ? row | Integer.MIN_VALUE : row));
        return true;
    }

    public boolean requestExtractRecipePoolConflict(int conflict) {
        if (recipePoolMatches == null || conflict < 0
            || conflict >= recipePoolMatches.conflicts()
                .size())
            return false;
        recipePoolMatches = null;
        incomingRecipePoolMatches.clear();
        extractRecipePoolConflictAction.send(recipePoolSelection(conflict));
        return true;
    }

    public boolean requestReplaceRecipePoolConflict(int conflict) {
        if (recipePoolMatches == null || conflict < 0
            || conflict >= recipePoolMatches.conflicts()
                .size()
            || !recipePoolMatches.conflicts()
                .get(conflict)
                .replaceable())
            return false;
        recipePoolMatches = null;
        incomingRecipePoolMatches.clear();
        replaceRecipePoolConflictAction.send(recipePoolSelection(conflict));
        return true;
    }

    public boolean canUndoPatternUpload() {
        return uploadIdSync.get() != 0;
    }

    public void requestUndoPatternUpload() {
        if (canUndoPatternUpload()) undoUploadAction.send(uploadIdSync.get());
    }

    public Status consumePatternUndoResult() {
        Status result = undoResult;
        undoResult = null;
        return result;
    }

    public void requestHighlightRecipePoolProvider(int row, boolean conflict) {
        if (recipePoolMatches == null || row < 0) return;
        highlightRecipePoolProviderAction.send(recipePoolSelection(conflict ? row | Integer.MIN_VALUE : row));
    }

    private long recipePoolSelection(int row) {
        return (long) recipePoolSnapshotId << 32 | Integer.toUnsignedLong(row);
    }

    private void receiveRecipePoolMatches(Batch batch) {
        if (batch.requestId() != recipePoolRequestId) return;
        if (incomingRecipePoolSnapshotId != batch.snapshotId()) {
            incomingRecipePoolMatches.clear();
            incomingRecipePoolSnapshotId = batch.snapshotId();
        }
        RecipePoolMatches result = batch.result();
        incomingRecipePoolMatches.addAll(result.machines());
        if (batch.last()) {
            recipePoolSnapshotId = batch.snapshotId();
            recipePoolMatches = new RecipePoolMatches(
                result.poolId(),
                List.copyOf(incomingRecipePoolMatches),
                result.conflicts(),
                result.truncated(),
                result.status());
            incomingRecipePoolMatches.clear();
        }
    }

    public void requestTakeEncodedPattern(boolean shiftToInventory) {
        takeEncodedPatternAction.send(shiftToInventory ? 2 : 0);
    }

    public void requestInterfacePatternClick(InterfacePatternTarget target, boolean shiftClick) {
        if (target == null) return;
        if (shiftClick) {
            shiftClickInterfacePatternAction.send(target);
        } else {
            clickInterfacePatternAction.send(target);
        }
    }

    public void requestStoreOneFromInventory(int slotNumber) {
        storeOneFromInventoryAction.send(slotNumber);
    }

    public void requestFillOneFluidUnit(StorageFluidRequest request) {
        fillOneFluidUnitAction.send(request);
    }

    public void requestStoreOneFluidUnit(StorageFluidRequest request) {
        storeOneFluidUnitAction.send(request);
    }

    public void requestCraftFluid(StorageFluidRequest request) {
        craftFluidAction.send(request);
    }

    @Override
    public void setCraftingMode(boolean craftingMode) {
        // BooleanSyncHandler installs the received value before invoking its
        // server callback. isCraftingMode() therefore already reports the new
        // value here and cannot be used to discover the mode being left.
        boolean wasCrafting = appliedCraftingModeInitialized ? appliedCraftingMode : isCraftingMode();
        if (patternState == null || !Platform.isServer()) {
            applyNativeMode(craftingMode);
            return;
        }

        getDualTerminal().batchPatternChanges(() -> {
            // AE2 has already restored the shaped grid when an inserted pattern changes the terminal mode.
            // Converting it again as a manual page switch would compact gaps between its ingredients.
            if (wasCrafting != craftingMode && getDualTerminal().isCraftingRecipe() == craftingMode
                && isCraftingMode() != craftingMode
                && encodedPatternSlot.getHasStack()) {
                applyNativeMode(craftingMode);
                inputsSync.markDirty();
                outputsSync.markDirty();
                patternState.invalidateLink();
                patternState.rememberActivePattern(craftingMode);
                return;
            }
            if (wasCrafting != craftingMode) {
                IAEStack<?> craftingResult = wasCrafting ? getCraftingResult() : null;
                boolean canRestoreLinkedView = patternState.rememberBeforeSwitch(wasCrafting);
                patternState.restoreMode(craftingMode, craftingResult, canRestoreLinkedView);
                inputsSync.markDirty();
                outputsSync.markDirty();
            }
            applyNativeMode(craftingMode);
            if (wasCrafting != craftingMode) patternState.linkAndPersist();
        });
    }

    private void applyNativeMode(boolean craftingMode) {
        // In crafting mode AE2 copies the finished grid into SlotPatternTerm's matrix and matches it once.
        super.setCraftingMode(craftingMode);
        appliedCraftingMode = craftingMode;
        appliedCraftingModeInitialized = true;
    }

    @Override
    public void onContainerClosed(EntityPlayer player) {
        emptyContainers = null;
        lastUpload = null;
        if (Platform.isServer()) {
            rememberArcaneLayout();
            boolean activeMode = appliedCraftingModeInitialized ? appliedCraftingMode : isCraftingMode();
            patternState.saveActive(activeMode);
            restoreNativePinRows();
        }
        interfaceDelegate.onContainerClosed(player);
        super.onContainerClosed(player);
        if (Platform.isServer()) {
            DualTerminalGuiObject terminal = getDualTerminal();
            int nativeSlot = terminal.getInventorySlot();
            if (nativeSlot >= Platform.baublesSlotsOffset) {
                int slot = WirelessTerminalSession.BAUBLE_SLOT_OFFSET + nativeSlot - Platform.baublesSlotsOffset;
                WirelessTerminalSession.writeBackTerminal(player, slot, terminal.getItemStack());
            }
        }
    }

    /**
     * This GUI temporarily maps its visual pin rows onto AE2's native
     * nine-wide pin sections. Restore the crafting terminal's independent row
     * settings before another container reads the shared terminal item NBT.
     */
    public void restoreNativePinRows() {
        if (!Platform.isServer() || !nativePinRowsCaptured) return;
        nativePinRowsCaptured = false;
        super.setPinsRows(nativeCraftingPinRows, nativePlayerPinRows);
    }

    /**
     * This terminal configures its six-column pin rows exclusively via {@link #setPinRowsAction}.
     * Ignoring native nine-column {@code PacketPinsUpdate} requests prevents AE2's pattern-terminal
     * height cap from shrinking the server's pin rows behind {@link #craftingPinRowsSync} and
     * {@link #playerPinRowsSync}, which would drop crafting pins and ping-pong GUI reinitializations.
     */
    @Override
    public void setPinsRows(PinsRows craftingRows, PinsRows playerRows) {}

    /** Clearing the visible recipe also discards its workbench layout and recipe type. */
    @Override
    public void clear() {
        getDualTerminal().setArcaneLayout(null);
        getDualTerminal().setRecipeMapName(null);
        getDualTerminal().batchPatternChanges(super::clear);
    }

    @Override
    public void doAction(EntityPlayerMP player, InventoryAction action, int slot, long id) {
        if (isInterfaceEntry(id)) {
            if (action == InventoryAction.PICKUP_OR_SET_DOWN
                && Patterns.hasDuplicatePattern(trackedPatterns(id), player.inventory.getItemStack())) return;
            interfaceDelegate.doAction(player, action, slot, id);
        } else {
            super.doAction(player, action, slot, id);
        }
    }

    @Override
    public void doMonitorableAction(MonitorableAction action, int custom, EntityPlayerMP player) {
        if (action == MonitorableAction.FILL_SINGLE_CONTAINER && !prepareSingleContainerFill(player)) return;
        super.doMonitorableAction(action, custom, player);
    }

    /** Resolves only entries currently tracked by this open terminal, preventing arbitrary client-supplied targets. */
    public InterfaceTerminalLocation getTrackedInterfaceLocation(long id) {
        if (TRACKED_BY_ID == null || getDualTerminal().getActionableNode() == null) return null;
        try {
            Object tracker = ((Map<?, ?>) TRACKED_BY_ID.get(interfaceDelegate)).get(id);
            if (tracker == null || !readBooleanField(tracker, "online", false)
                || !readBooleanField(tracker, "shouldDisplay", false)) return null;
            ForgeDirection side = readField(tracker, "side") instanceof ForgeDirection direction ? direction
                : ForgeDirection.UNKNOWN;
            int y = readIntField(tracker, "y", -1);
            int dimension = readIntField(tracker, "dim", Integer.MIN_VALUE);
            if (y < 0 || dimension == Integer.MIN_VALUE) return null;
            return new InterfaceTerminalLocation(
                readIntField(tracker, "x", 0),
                y,
                readIntField(tracker, "z", 0),
                dimension,
                side);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    /** Toggles visibility for an interface selected from this container's server-owned tracker. */
    public boolean toggleTrackedInterfaceVisibility(long id) {
        if (TRACKED == null || TRACKED_BY_ID == null || getDualTerminal().getActionableNode() == null) return false;
        try {
            Object tracker = ((Map<?, ?>) TRACKED_BY_ID.get(interfaceDelegate)).get(id);
            if (tracker == null) return false;
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) TRACKED.get(interfaceDelegate)).entrySet()) {
                if (entry.getValue() != tracker) continue;
                if (entry.getKey() instanceof IInterfaceHost host) {
                    var config = host.getInterfaceDuality()
                        .getConfigManager();
                    YesNo current = (YesNo) config.getSetting(Settings.INTERFACE_TERMINAL);
                    config.putSetting(Settings.INTERFACE_TERMINAL, current == YesNo.YES ? YesNo.NO : YesNo.YES);
                    host.saveChanges();
                } else if (entry.getKey() instanceof ITerminalVisibilityToggle toggle) {
                    toggle.toggleTerminalVisibility();
                } else {
                    return false;
                }
                interfaceDelegate.scheduleUpdate();
                return true;
            }
        } catch (IllegalAccessException ignored) {}
        return false;
    }

    private IPatternTerminalEx getExtendedPatternTerminal() {
        return (IPatternTerminalEx) getPatternTerminal();
    }

    private DualTerminalGuiObject getDualTerminal() {
        return (DualTerminalGuiObject) getPatternTerminal();
    }

    private void storeOneFromInventory(int slotNumber) {
        if (slotNumber < 0 || slotNumber >= inventorySlots.size()) return;
        if (!(getSlot(slotNumber) instanceof AppEngSlot playerSlot) || !playerSlot.isPlayerSide()) return;
        ItemStack stored = playerSlot.getStack();
        if (stored == null || stored.stackSize <= 0) return;

        ItemStack single = stored.copy();
        single.stackSize = 1;
        ItemStack leftover = shiftStoreItem(single);
        if (leftover != null && leftover.stackSize > 0) return;

        playerSlot.decrStackSize(1);
        playerSlot.onSlotChanged();
        detectAndSendChanges();
    }

    @Override
    public void postChange(IBaseMonitor<IAEStack<?>> monitor, Iterable<IAEStack<?>> changes, BaseActionSource source) {
        emptyContainers = null;
        super.postChange(monitor, changes, source);
    }

    @Override
    public void onListUpdate() {
        emptyContainers = null;
        super.onListUpdate();
    }

    private void fillOneFluidUnit(StorageFluidRequest request) {
        IAEStack<?> requested = request == null ? null : request.getFluid();
        if (!(requested instanceof IAEFluidStack fluid)) return;
        if (emptyContainers == null) emptyContainers = new TerminalFluidTransactions.EmptyContainerCache();
        if (fluidTransactions().fill(fluid, request.isFullStack(), emptyContainers)) detectAndSendChanges();
    }

    private void storeOneFluidUnit(StorageFluidRequest request) {
        IAEStack<?> requested = request == null ? null : request.getFluid();
        if (!(requested instanceof IAEFluidStack fluid)) return;
        if (fluidTransactions().store(fluid, request.isFullStack())) detectAndSendChanges();
    }

    private TerminalFluidTransactions fluidTransactions() {
        return new TerminalFluidTransactions(
            getPlayerInv(),
            getItemMonitor(),
            getDualTerminal().getFluidInventory(),
            getPowerSource(),
            getActionSource());
    }

    private void openFluidCraftAmount(StorageFluidRequest request) {
        IAEStack<?> requested = request == null ? null : request.getFluid();
        if (!(requested instanceof IAEFluidStack fluid)) return;
        IGridNode node = getDualTerminal().getActionableNode();
        if (node == null || node.getGrid() == null
            || !isCraftableFluid(
                node.getGrid()
                    .getCache(ICraftingGrid.class),
                fluid))
            return;

        setTargetStack(fluid);
        PrimaryGui primaryGui = createPrimaryGui();
        ContainerOpenContext context = getOpenContext();
        if (context == null || !(getPlayerInv().player instanceof EntityPlayerMP player)) return;

        Platform
            .openGUI(player, context.getTile(), context.getSide(), GuiBridge.GUI_CRAFTING_AMOUNT, getTargetSlotIndex());
        if (player.openContainer instanceof ContainerCraftAmount amount) {
            amount.setPrimaryGui(primaryGui);
            amount.setItemToCraft(fluid);
            amount.setInitialCraftAmount(1);
            amount.detectAndSendChanges();
        }
    }

    private boolean isCraftableFluid(ICraftingGrid crafting, IAEFluidStack target) {
        if (crafting == null) return false;
        try {
            if (!crafting.getCraftingFor(target, null, 0, getPlayerInv().player.worldObj)
                .isEmpty()) {
                return true;
            }
            // AE2's direct query is item-biased on this baseline. Fluid outputs
            // remain authoritative in the generic multi-pattern output map.
            for (Map.Entry<IAEStack<?>, ? extends List<ICraftingPatternDetails>> entry : crafting
                .getCraftingMultiPatterns()
                .entrySet()) {
                IAEStack<?> output = entry.getKey();
                if (output != null && output.isSameType(target)
                    && !entry.getValue()
                        .isEmpty()) {
                    return true;
                }
            }
        } catch (RuntimeException | LinkageError ignored) {}
        return false;
    }

    private void applyInverted(boolean inverted) {
        getExtendedPatternTerminal().setInverted(inverted);
        invertedSync.set(inverted);
    }

    private void applyCombine(boolean combine) {
        getDualTerminal().setCombine(combine);
        combineSync.set(combine);
    }

    private void applyKeepNonConsumables(boolean keep) {
        getDualTerminal().setKeepNonConsumables(keep);
        keepNonConsumablesSync.set(keep);
    }

    private void applyPrioritizeFluids(int action) {
        if (action != 2) {
            boolean prioritizeFluids = action != 0;
            getDualTerminal().setPrioritizeFluids(prioritizeFluids);
            prioritizeFluidsSync.set(prioritizeFluids);
            return;
        }

        if (getDualTerminal().hasArcaneLayout()) return;
        IAEStackInventory inputInventory = inputsSync.get();
        List<IAEStack<?>> fluids = new ArrayList<>();
        List<IAEStack<?>> items = new ArrayList<>();
        for (int slot = 0; slot < inputInventory.getSizeInventory(); slot++) {
            IAEStack<?> stack = inputInventory.getAEStackInSlot(slot);
            if (stack == null) continue;
            (stack instanceof IAEFluidStack ? fluids : items).add(stack.copy());
        }

        List<IAEStack<?>> ordered = new ArrayList<>(fluids.size() + items.size());
        if (getDualTerminal().shouldPrioritizeFluids()) {
            ordered.addAll(fluids);
            ordered.addAll(items);
        } else {
            ordered.addAll(items);
            ordered.addAll(fluids);
        }
        getDualTerminal().batchPatternChanges(
            () -> TerminalPatternState.restoreInventory(inputInventory, ordered.toArray(new IAEStack<?>[0])));
        inputsSync.markDirty();
        patternState.rememberActivePattern(false);
        saveChanges();
    }

    private void applyProcessingGridSize(int gridSize) {
        int previous = getDualTerminal().getProcessingGridSize();
        getDualTerminal().setProcessingGridSize(4);
        processingGridSizeSync.set(4);
        boolean currentlyCrafting = appliedCraftingModeInitialized ? appliedCraftingMode : isCraftingMode();
        if (Platform.isServer() && !currentlyCrafting && previous != 4) {
            // A 3x3 processing view may intentionally retain the holes of a
            // shaped crafting recipe. The 4x4 view is an unordered processing
            // list, so compact it when that view becomes active. Updating the
            // linked processing snapshot keeps the exact crafting layout in
            // its own representation for a later switch back.
            TerminalPatternState.compactInventory(inputsSync.get());
            TerminalPatternState.compactInventory(outputsSync.get());
            patternState.rememberActivePattern(false);
        }
    }

    private void applyPinRows(int packedRows) {
        int craftingRows = clampVisualPinRows(packedRows & 0xFFFF, AEConfig.instance.maxCraftingPinRows);
        int playerRows = clampVisualPinRows(packedRows >>> 16, AEConfig.instance.maxPlayerPinRows);
        int craftingGroups = groupsForVisualPinRows(craftingRows);
        int playerGroups = groupsForVisualPinRows(playerRows);

        getDualTerminal().setPinRows(craftingRows, playerRows);
        craftingPinRowsSync.set(craftingRows);
        playerPinRowsSync.set(playerRows);
        super.setPinsRows(PinsRows.fromOrdinal(craftingGroups), PinsRows.fromOrdinal(playerGroups));
    }

    private static int clampVisualPinRows(int rows, int maxNativeGroups) {
        return Math.max(0, Math.min(rows, maxNativeGroups * 9 / STORAGE_COLUMNS));
    }

    private static int groupsForVisualPinRows(int rows) {
        return (rows * STORAGE_COLUMNS + 8) / 9;
    }

    private static int packPinRows(int craftingRows, int playerRows) {
        return craftingRows & 0xFFFF | (playerRows & 0xFFFF) << 16;
    }

    private IAEStack<?> getCraftingResult() {
        for (Object value : inventorySlots) {
            if (!(value instanceof SlotPatternTerm slot)) continue;
            ItemStack result = slot.getStack();
            return result == null ? null : AEItemStack.create(result.copy());
        }
        return null;
    }

    private void applyRecipeTransfer(RecipeTransferPayload payload) {
        pendingRecipeUpload = null;
        // A full transfer supersedes the destination snapshot. Preserve only the grid we are leaving.
        if (appliedCraftingMode != payload.isCrafting()) patternState.rememberActivePattern(appliedCraftingMode);
        if (!payload.isCrafting()) {
            applyProcessingGridSize(payload.getProcessingGridSize());
            applyInverted(payload.isInverted());
        }
        getExtendedPatternTerminal().setActivePage(0);
        activePageSync.set(0);

        getDualTerminal().batchPatternChanges(() -> {
            replaceRecipeSlots(payload);
            applyNativeMode(payload.isCrafting());
        });
        getDualTerminal().setArcaneLayout(payload.getArcaneLayout());
        getDualTerminal().setRecipeSource(payload.getRecipeMapName(), payload.getPackagedRecipe());
        getDualTerminal().setArcaneWorkbenchView(true);
        patternState.rememberActivePattern(payload.isCrafting());
        // A NEI transfer establishes a new authoritative recipe. The other
        // representation is regenerated from it on the next mode switch.
        patternState.invalidateLink();
        saveChanges();
        if (payload.shouldEncode()) pendingRecipeUpload = quickEncode();
    }

    private void replaceRecipeSlots(RecipeTransferPayload payload) {
        IAEStackInventory inputs = inputsSync.get();
        IAEStackInventory outputs = outputsSync.get();
        // updateVirtualSlot would match and synchronize a partial crafting grid for every slot, even empty ones.
        for (int slot = 0; slot < RecipeTransferPayload.SLOT_COUNT; slot++) {
            IAEStack<?> input = payload.getInput(slot);
            if (payload.isCrafting() && input != null) input.setStackSize(1);
            inputs.putAEStackInSlot(slot, input);
            outputs.putAEStackInSlot(slot, payload.getOutput(slot));
        }
        inputsSync.markDirty();
        outputsSync.markDirty();
    }

    private void applyRecipeIngredient(RecipeIngredientReplacement replacement) {
        boolean crafting = appliedCraftingModeInitialized ? appliedCraftingMode : isCraftingMode();
        String recipeMapName = getDualTerminal().getRecipeMapName();
        var packagedRecipe = getDualTerminal().getPackagedRecipe();
        getDualTerminal().batchPatternChanges(() -> {
            if (!applyRecipeIngredientToInputs(replacement, crafting)) return;
            if (crafting) applyNativeMode(true);
            else getDualTerminal().replaceArcaneIngredient(replacement.getFrom(), replacement.getTo());
            // Cycling a NEI alternative keeps the imported recipe's source, including cutter coolant variants.
            getDualTerminal().setRecipeSource(recipeMapName, packagedRecipe);
            patternState.rememberActivePattern(crafting);
            patternState.invalidateLink();
            saveChanges();
        });
    }

    private boolean applyRecipeIngredientToInputs(RecipeIngredientReplacement replacement, boolean crafting) {
        IAEStack<?> from = replacement.getFrom();
        IAEStack<?> to = replacement.getTo();
        if (from == null || to == null || from.getStackSize() <= 0 || to.getStackSize() <= 0) return false;
        if (crafting && (!(from instanceof IAEItemStack) || !(to instanceof IAEItemStack))) return false;
        if (from.getStackType() != to.getStackType()) return false;

        IAEStackInventory inputInventory = inputsSync.get();
        boolean changed = false;
        for (int slot = 0; slot < inputInventory.getSizeInventory(); slot++) {
            IAEStack<?> current = inputInventory.getAEStackInSlot(slot);
            if (!sameIngredientType(current, from)) continue;
            IAEStack<?> replacementStack = to.copy();
            // Keep the selected NEI alternative's quantity in both local prediction and server application.
            if (crafting) replacementStack.setStackSize(1);
            else if (getDualTerminal().hasArcaneLayout()) {
                replacementStack.setStackSize(current.getStackSize());
            }
            inputInventory.putAEStackInSlot(slot, replacementStack);
            changed = true;
        }
        if (changed) inputsSync.markDirty();
        return changed;
    }

    private static boolean sameIngredientType(IAEStack<?> first, IAEStack<?> second) {
        return first != null && second != null
            && first.getStackType() == second.getStackType()
            && first.isSameType((Object) second);
    }

    private void queueRecipePoolMatches(Query query, Status outcome) {
        if (!(getPlayerInv().player instanceof EntityPlayerMP player)) return;
        recipePoolSearch = null;
        var lookup = new PendingRecipePoolSearch(player, query, outcome, ++recipePoolSnapshotId);
        RecipeRoutingTasks.submit(player, lookup::advance);
    }

    private final class PendingRecipePoolSearch {

        private final EntityPlayerMP player;
        private final Query query;
        private final Status outcome;
        private final int snapshotId;
        private IGrid grid;
        private ItemStack pattern;
        private ItemStack snapshot;
        private RecipeRoutingSearch.Search search;
        private RecipeRoutingSearch.Result result;
        private int offset;

        private PendingRecipePoolSearch(EntityPlayerMP player, Query query, Status outcome, int snapshotId) {
            this.player = player;
            this.query = query;
            this.outcome = outcome;
            this.snapshotId = snapshotId;
        }

        private boolean advance(long deadline) {
            if (player.openContainer != QuickEncodingTerminalContainer.this || snapshotId != recipePoolSnapshotId)
                return true;
            ItemStack current = encodedPatternSlot.getStack();
            IGrid currentGrid = recipePoolGrid();
            if (outcome.isUploaded() || currentGrid == null
                || current == null
                || !(current.getItem() instanceof ItemEncodedPattern)
                || search != null && (grid != currentGrid || pattern != current
                    || !ItemStack.areItemStacksEqual(current, snapshot))) {
                Status status = outcome.isUploaded() ? outcome
                    : current == null ? Status.NO_PATTERN : Status.TARGET_UNAVAILABLE;
                sendEmpty(status);
                return true;
            }
            if (search == null) {
                pattern = current;
                snapshot = pattern.copy();
                grid = currentGrid;
                String category = query.localizedCategory()
                    .length() <= 256 && query.poolId()
                        .equals(PatternRecipeMap.name(pattern)) ? query.localizedCategory() : "";
                RecipeRoutingTasks.record(player, grid, pattern, category);
                search = new RecipeRoutingSearch.Search(
                    player,
                    grid,
                    snapshot,
                    category,
                    getDualTerminal(),
                    RecipePoolMatches.MAX_CONFLICTS);
            }
            if (result == null) {
                result = search.advance(deadline);
                if (result == null || System.nanoTime() >= deadline) return false;
            }
            var permitted = GridAccess.permittedNetworks(GridAccess.linkedGrids(grid), player);
            do {
                int end = Math.min(
                    offset + Batch.SIZE,
                    result.rows()
                        .size());
                List<Machine> rows = new ArrayList<>(end - offset);
                for (; offset < end; offset++) {
                    var row = result.rows()
                        .get(offset);
                    if (!GridAccess.activeOn(row.provider(), permitted)) {
                        sendEmpty(Status.TARGET_UNAVAILABLE);
                        return true;
                    }
                    rows.add(
                        new Machine(
                            row.name(),
                            row.providerName(),
                            row.icon(),
                            row.voltage(),
                            row.dimension(),
                            row.x(),
                            row.y(),
                            row.z(),
                            row.available(),
                            row.full(),
                            row.freeSlots(),
                            row.flags(),
                            row.reason(),
                            row.setup()));
                }
                boolean last = offset == result.rows()
                    .size();
                List<RecipePoolMatches.Conflict> conflictRows = List.of();
                if (last) {
                    var conflicts = result.conflicts()
                        .stream()
                        .limit(RecipePoolMatches.MAX_CONFLICTS)
                        .filter(conflict -> GridAccess.activeOn(conflict.provider(), permitted))
                        .toList();
                    conflictRows = conflicts.stream()
                        .map(
                            conflict -> new RecipePoolMatches.Conflict(
                                conflict.name(),
                                conflict.icon(),
                                conflict.samePattern(),
                                conflict.replaceable(),
                                conflict.slot()))
                        .toList();
                    recipePoolSearch = new RecipePoolSearch(
                        query,
                        snapshotId,
                        pattern,
                        snapshot,
                        grid,
                        result,
                        conflicts);
                }
                Status status = outcome == Status.READY && result.rows()
                    .isEmpty() && result.unformed() ? Status.UNFORMED : outcome;
                var batch = new RecipePoolMatches(result.pool(), rows, conflictRows, result.truncated(), status);
                recipePoolMatchesAction.send(new Batch(query.requestId(), snapshotId, batch, last));
                if (last) return true;
            } while (System.nanoTime() < deadline);
            return false;
        }

        private void sendEmpty(Status status) {
            var empty = new RecipePoolMatches("", List.of(), false, status);
            // Discard any batches already received for a result that was invalidated during transmission.
            recipePoolMatchesAction.send(new Batch(query.requestId(), ++recipePoolSnapshotId, empty, true));
        }
    }

    private void uploadRecipePoolMatch(long selection) {
        RecipePoolSearch search = recipePoolSearchFor(selection);
        int rowIndex = (int) selection & Integer.MAX_VALUE;
        if (search == null || rowIndex >= search.result()
            .rows()
            .size()) {
            refreshStaleRecipePoolSearch();
            return;
        }
        var row = search.result()
            .rows()
            .get(rowIndex);
        EntityPlayerMP player = (EntityPlayerMP) getPlayerInv().player;
        var duplicates = (int) selection < 0 ? search.conflicts()
            .stream()
            .filter(RecipeRoutingSearch.Conflict::samePattern)
            .toList() : List.<RecipeRoutingSearch.Conflict>of();
        if (!duplicates.isEmpty() && !hasRoomForPatterns(
            player.inventory,
            duplicates.stream()
                .map(RecipeRoutingSearch.Conflict::pattern)
                .toList())) {
            queueRecipePoolMatches(search.query(), Status.EXTRACT_FAILED);
            return;
        }
        boolean sent = (row.flags() & ProviderScore.SETUP_CONFLICTS) == 0
            && GridAccess.isReachableProvider(row.provider(), search.grid(), player)
            && RecipeRoutingSearch.canPlace(player, search.grid(), search.pattern(), row)
            && uploadRecipePoolRow(row.provider(), search.pattern(), search.grid(), player);
        Status outcome = Status.TARGET_UNAVAILABLE;
        if (sent) {
            outcome = Status.UPLOADED;
            RememberedChoices.remember(
                player,
                search.result()
                    .preferenceKey(),
                row.provider());
            for (RecipeRoutingSearch.Conflict conflict : duplicates) {
                if (!extractRecipePoolConflict(player, search.grid(), conflict)) {
                    outcome = Status.UPLOADED_WITH_EXTRACTION_FAILURE;
                }
            }
        }
        queueRecipePoolMatches(search.query(), outcome);
    }

    private RecipePoolSearch recipePoolSearchFor(long selection) {
        RecipePoolSearch search = recipePoolSearch;
        if (search == null || search.snapshotId() != (int) (selection >>> 32) || recipePoolGrid() != search.grid())
            return null;
        ItemStack pattern = encodedPatternSlot.getStack();
        return pattern == search.pattern() && ItemStack.areItemStacksEqual(pattern, search.snapshot()) ? search : null;
    }

    private void refreshStaleRecipePoolSearch() {
        // A search that was already invalidated has a replacement queued for the client.
        if (recipePoolSearch != null) queueRecipePoolMatches(recipePoolSearch.query(), Status.TARGET_UNAVAILABLE);
    }

    private boolean uploadRecipePoolRow(IInterfaceViewable provider, ItemStack pattern, IGrid grid,
        EntityPlayerMP player) {
        int slot = firstAvailablePatternSlot(provider, pattern);
        if (slot < 0 && provider.getPatterns() != null
            && !Patterns.hasDuplicatePattern(provider.getPatterns(), pattern)
            && CapacityCards.install(provider, grid, getDualTerminal(), player) == CapacityCards.Result.INSTALLED) {
            slot = firstAvailablePatternSlot(provider, pattern);
        }
        if (slot < 0) return false;
        IInventory inventory = provider.getPatterns();
        ItemStack inserted = pattern.copy();
        inserted.stackSize = 1;
        ItemStack remaining = pattern.stackSize > 1 ? pattern.copy() : null;
        if (remaining != null) remaining.stackSize--;
        encodedPatternSlot.putStack(remaining);
        boolean placed;
        try {
            inventory.setInventorySlotContents(slot, inserted);
        } finally {
            placed = ItemStack.areItemStacksEqual(inserted, inventory.getStackInSlot(slot));
            if (!placed) encodedPatternSlot.putStack(pattern);
        }
        if (placed) {
            rememberUpload(
                TerminalPatternUpload.uploaded(player, grid, provider, slot, inventory.getStackInSlot(slot)));
            updateRecipePoolInventory(provider, inventory, slot, pattern);
        }
        return placed;
    }

    private void replaceRecipePoolConflict(long selection) {
        RecipePoolSearch search = recipePoolSearchFor(selection);
        int index = (int) selection;
        if (search == null || index < 0
            || index >= search.conflicts()
                .size()) {
            refreshStaleRecipePoolSearch();
            return;
        }
        var conflict = search.conflicts()
            .get(index);
        var player = (EntityPlayerMP) getPlayerInv().player;
        var provider = conflict.provider();
        var row = search.result()
            .rows()
            .stream()
            .filter(candidate -> candidate.provider() == provider)
            .findFirst()
            .orElse(null);
        if (row == null || !conflict.replaceable()
            || !GridAccess.isReachableProvider(provider, search.grid(), player)
            || !RecipeRoutingSearch.canPlace(player, search.grid(), search.pattern(), row)) {
            queueRecipePoolMatches(search.query(), Status.TARGET_UNAVAILABLE);
            return;
        }
        if (!hasRoomForPatterns(player.inventory, List.of(conflict.pattern()))) {
            queueRecipePoolMatches(search.query(), Status.EXTRACT_FAILED);
            return;
        }
        var receipt = TerminalPatternUpload.replace(player, search.grid(), conflict, encodedPatternSlot);
        if (receipt == null) {
            queueRecipePoolMatches(search.query(), Status.TARGET_UNAVAILABLE);
            return;
        }
        rememberUpload(receipt);
        RememberedChoices.remember(
            player,
            search.result()
                .preferenceKey(),
            provider);
        player.inventoryContainer.detectAndSendChanges();
        updateRecipePoolInventory(provider, provider.getPatterns(), conflict.slot(), search.pattern());
        queueRecipePoolMatches(search.query(), Status.REPLACED);
    }

    private void rememberUpload(TerminalPatternUpload upload) {
        lastUpload = upload;
        if (++uploadId == 0) uploadId++;
    }

    private void undoPatternUpload(int id) {
        var receipt = lastUpload;
        if (receipt == null || id != uploadId) {
            undoResultAction.send(Status.TARGET_UNAVAILABLE);
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) getPlayerInv().player;
        lastUpload = null;
        Status status = receipt.undo(player, recipePoolGrid());
        if (status == Status.EXTRACT_FAILED) lastUpload = receipt;
        if (status == Status.UNDONE) {
            player.inventoryContainer.detectAndSendChanges();
            updateRecipePoolInventory(
                receipt.provider(),
                receipt.provider()
                    .getPatterns(),
                receipt.slot(),
                receipt.pattern());
            if (recipePoolSearch != null) queueRecipePoolMatches(recipePoolSearch.query(), Status.READY);
        } else detectAndSendChanges();
        undoResultAction.send(status);
    }

    private void extractRecipePoolConflict(long selection) {
        RecipePoolSearch search = recipePoolSearchFor(selection);
        int index = (int) selection;
        if (search == null || index < 0
            || index >= search.conflicts()
                .size()) {
            refreshStaleRecipePoolSearch();
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) getPlayerInv().player;
        boolean extracted = extractRecipePoolConflict(
            player,
            search.grid(),
            search.conflicts()
                .get(index));
        queueRecipePoolMatches(search.query(), extracted ? Status.READY : Status.EXTRACT_FAILED);
    }

    private boolean extractRecipePoolConflict(EntityPlayerMP player, IGrid grid,
        RecipeRoutingSearch.Conflict conflict) {
        var provider = conflict.provider();
        if (!GridAccess.isReachableProvider(provider, grid, player)) return false;
        IInventory inventory = provider.getPatterns();
        if (inventory == null || conflict.slot() < 0 || conflict.slot() >= inventory.getSizeInventory()) return false;
        ItemStack existing = inventory.getStackInSlot(conflict.slot());
        if (!conflict.unchanged(existing)) return false;
        if (!hasRoomForPatterns(player.inventory, List.of(existing))) return false;
        ItemStack remaining = existing.copy();
        inventory.setInventorySlotContents(conflict.slot(), null);
        if (inventory.getStackInSlot(conflict.slot()) != null) return false;
        try {
            player.inventory.addItemStackToInventory(remaining);
        } finally {
            if (remaining.stackSize > 0) inventory.setInventorySlotContents(conflict.slot(), remaining);
        }
        player.inventoryContainer.detectAndSendChanges();
        updateRecipePoolInventory(provider, inventory, conflict.slot(), existing);
        return remaining.stackSize <= 0;
    }

    private static boolean hasRoomForPatterns(InventoryPlayer inventory, List<ItemStack> patterns) {
        ItemStack[] slots = new ItemStack[inventory.mainInventory.length];
        for (int index = 0; index < slots.length; index++) {
            ItemStack existing = inventory.mainInventory[index];
            if (existing != null) slots[index] = existing.copy();
        }
        for (ItemStack pattern : patterns) {
            int remaining = pattern.stackSize;
            int limit = Math.min(inventory.getInventoryStackLimit(), pattern.getMaxStackSize());
            for (ItemStack slot : slots) {
                if (remaining == 0) break;
                if (slot == null || !Platform.isSameItemPrecise(slot, pattern)) continue;
                int moved = Math.min(remaining, Math.max(0, limit - slot.stackSize));
                slot.stackSize += moved;
                remaining -= moved;
            }
            for (int index = 0; remaining > 0 && index < slots.length; index++) {
                if (slots[index] != null) continue;
                ItemStack entry = pattern.copy();
                entry.stackSize = Math.min(remaining, limit);
                slots[index] = entry;
                remaining -= entry.stackSize;
            }
            if (remaining > 0) return false;
        }
        return true;
    }

    private void highlightRecipePoolProvider(long selection) {
        RecipePoolSearch search = recipePoolSearchFor(selection);
        if (search == null) return;
        EntityPlayerMP player = (EntityPlayerMP) getPlayerInv().player;
        int index = (int) selection;
        IInterfaceViewable provider;
        if (index < 0) {
            index &= Integer.MAX_VALUE;
            if (index >= search.conflicts()
                .size()) return;
            provider = search.conflicts()
                .get(index)
                .provider();
        } else {
            if (index >= search.result()
                .rows()
                .size()) return;
            provider = search.result()
                .rows()
                .get(index)
                .provider();
        }
        if (!GridAccess.isReachableProvider(provider, search.grid(), player)) return;
        TileEntity tile = provider.getTileEntity();
        if (tile != null) NetWorkHandler.sendTo(
            new WirelessHighlightPacket(tile.getWorldObj().provider.dimensionId, tile.xCoord, tile.yCoord, tile.zCoord),
            player);
    }

    private void updateRecipePoolInventory(IInterfaceViewable provider, IInventory inventory, int slot,
        ItemStack pattern) {
        if (provider instanceof IInterfaceHost host) host.getInterfaceDuality()
            .updateCraftingList();
        syncRecipePoolSlot(provider, inventory, slot);
        interfaceDelegate.scheduleUpdate();
        queuePatternOutputs(pattern);
        detectAndSendChanges();
    }

    private void syncRecipePoolSlot(IInterfaceViewable provider, IInventory inventory, int slot) {
        if (TRACKED == null || SYNC_INTERFACE_SLOT == null) return;
        try {
            var tracked = (Map<?, ?>) TRACKED.get(interfaceDelegate);
            for (var entry : tracked.entrySet()) {
                if (!(entry.getKey() instanceof IInterfaceViewable view)) continue;
                Object tracker = entry.getValue();
                if (view != provider && readField(tracker, "patterns") != inventory) continue;
                int slots = readIntField(tracker, "numSlots", -1);
                // A changed inventory layout needs the native full-row update before the client can receive slots.
                if (slot >= slots || slots != view.numSlots()
                    || readIntField(tracker, "rows", -1) != view.rows()
                    || readIntField(tracker, "rowSize", -1) != view.rowSize()) continue;
                if (readField(tracker, "id") instanceof Long id) {
                    SYNC_INTERFACE_SLOT.invoke(interfaceDelegate, tracker, id, slot, inventory.getStackInSlot(slot));
                }
            }
        } catch (ReflectiveOperationException ignored) {}
    }

    private IGrid recipePoolGrid() {
        if (!(getPlayerInv().player instanceof EntityPlayerMP player) || player.openContainer != this
            || !isValidContainer()
            || !getDualTerminal().rangeCheck()) return null;
        IGridNode node = getDualTerminal().getActionableNode();
        if (node == null || !node.isActive()) return null;
        IGrid grid = node.getGrid();
        if (grid == null) return null;
        ISecurityGrid security = grid.getCache(ISecurityGrid.class);
        return security.hasPermission(player, SecurityPermissions.BUILD)
            && security.hasPermission(player, SecurityPermissions.CRAFT) ? grid : null;
    }

    private static int firstAvailablePatternSlot(IInterfaceViewable provider, ItemStack pattern) {
        IInventory patterns = provider.getPatterns();
        if (patterns == null || Patterns.hasDuplicatePattern(patterns, pattern)) return -1;
        int slots = Math.min(provider.numSlots(), patterns.getSizeInventory());
        for (int slot = 0; slot < slots; slot++) {
            if (patterns.getStackInSlot(slot) == null && patterns.isItemValidForSlot(slot, pattern)) return slot;
        }
        return -1;
    }

    private void placeEncodedPattern(InterfacePatternTarget target) {
        ItemStack pattern = pendingRecipeUpload;
        pendingRecipeUpload = null;
        placeEncodedPattern(target, pattern);
    }

    /**
     * Moves the freshly encoded pattern straight into the highlighted interface
     * slot. The target id comes from this delegate's own synchronized entry list,
     * so no world-coordinate lookup or cross-dimensional tile access is needed.
     */
    private boolean placeEncodedPattern(InterfacePatternTarget target, ItemStack pattern) {
        return placeEncodedPattern(target, pattern, false);
    }

    private boolean placeEncodedPattern(InterfacePatternTarget target, ItemStack pattern, boolean preserveCursor) {
        if (pattern == null || pattern.stackSize <= 0 || encodedPatternSlot.getStack() != pattern) return false;
        IInventory patterns = trackedPatterns(target.getEntryId());
        int slot = target.getSlot();
        if (patterns == null || slot < 0
            || slot >= patterns.getSizeInventory()
            || patterns.getStackInSlot(slot) != null
            || !patterns.isItemValidForSlot(slot, pattern)
            || Patterns.hasDuplicatePattern(patterns, pattern)) return false;

        InventoryPlayer playerInventory = getPlayerInv();
        if (!(playerInventory.player instanceof EntityPlayerMP player)) return false;
        ItemStack held = playerInventory.getItemStack();
        if (held != null && !preserveCursor) return false;

        var provider = trackedProvider(target);
        var type = PackagedRecipeType.fromPattern(pattern);
        if (provider instanceof TileEntityPackagedProvider packaged) {
            var problem = ProviderCompat
                .packagedCoreProblem(packaged.getStackInSlot(TileEntityPackagedProvider.CORE), type);
            if (problem != null) {
                player.addChatMessage(problem);
                return false;
            }
        } else if (type != null && type.requiresPackagedProvider()) {
            // A legacy name search can highlight an unrelated interface before the routing panel opens.
            return false;
        }

        // AE2 updates the real inventory, the tracker's NBT cache and the client slot together.
        ItemStack inserted = pattern.copy();
        inserted.stackSize = 1;
        ItemStack remaining = pattern.stackSize > 1 ? pattern.copy() : null;
        if (remaining != null) remaining.stackSize--;
        encodedPatternSlot.putStack(remaining);
        playerInventory.setItemStack(inserted);
        boolean placed;
        try {
            interfaceDelegate.doAction(player, InventoryAction.PICKUP_OR_SET_DOWN, slot, target.getEntryId());
        } finally {
            placed = patterns.getStackInSlot(slot) != null;
            if (!placed) encodedPatternSlot.putStack(pattern);
            playerInventory.setItemStack(held);
            if (!placed || held != null) updateHeld(player);
        }
        if (!placed) return false;
        interfaceDelegate.scheduleUpdate();
        queuePatternOutputs(pattern);
        refreshCraftingAvailability(provider);
        ItemStack stored = patterns.getStackInSlot(slot);
        rememberUpload(
            provider != null && ItemStack.areItemStacksEqual(stored, inserted)
                ? TerminalPatternUpload.uploaded(player, recipePoolGrid(), provider, slot, stored)
                : null);
        detectAndSendChanges();
        return true;
    }

    /**
     * These slots are outside GuiContainer's native rectangle. Send one explicit
     * action, but let AE2/Minecraft perform the real click so item validation,
     * right-click splitting and shift transfer remain identical to the original
     * pattern terminal.
     */
    private void clickPatternSlot(SlotRestrictedInput patternSlot, int action) {
        if (patternSlot == null || !(getPlayerInv().player instanceof EntityPlayerMP player)) return;
        int mouseButton = action & 1;
        int clickMode = (action & 2) == 0 ? 0 : 1;
        super.slotClick(patternSlot.slotNumber, mouseButton, clickMode, player);
        updateHeld(player);
        detectAndSendChanges();
    }

    private void performInterfacePatternAction(InterfacePatternTarget target, InventoryAction action) {
        if (!(getPlayerInv().player instanceof EntityPlayerMP player) || !isInterfaceEntry(target.getEntryId())) return;
        IInventory patterns = trackedPatterns(target.getEntryId());
        if (action == InventoryAction.PICKUP_OR_SET_DOWN
            && Patterns.hasDuplicatePattern(patterns, player.inventory.getItemStack())) return;
        ItemStack previous = stackAt(patterns, target.getSlot());
        interfaceDelegate.doAction(player, action, target.getSlot(), target.getEntryId());
        interfaceDelegate.scheduleUpdate();
        refreshCraftingAvailability(trackedProvider(target));
        queuePatternOutputs(previous);
        queuePatternOutputs(stackAt(patterns, target.getSlot()));
        detectAndSendChanges();
    }

    private IInventory trackedPatterns(long entryId) {
        if (TRACKED_BY_ID == null) return null;
        try {
            Object tracker = ((Map<?, ?>) TRACKED_BY_ID.get(interfaceDelegate)).get(entryId);
            if (tracker == null) return null;
            Field patternsField = findField(tracker.getClass(), "patterns");
            Object patterns = patternsField == null ? null : patternsField.get(tracker);
            return patterns instanceof IInventory inventory ? inventory : null;
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private static ItemStack stackAt(IInventory inventory, int slot) {
        if (inventory == null || slot < 0 || slot >= inventory.getSizeInventory()) return null;
        ItemStack stack = inventory.getStackInSlot(slot);
        return stack == null ? null : stack.copy();
    }

    /**
     * Crafting-cache rebuilds do not necessarily include products which just
     * disappeared. Queue the affected products explicitly so the monitor sends
     * either their new state or a zero-sized removal to the embedded storage UI.
     */
    private void queuePatternOutputs(ItemStack pattern) {
        if (pattern == null || !(pattern.getItem() instanceof ICraftingPatternItem patternItem)) return;
        ICraftingPatternDetails details = patternItem.getPatternForItem(pattern, getPlayerInv().player.worldObj);
        if (details == null) return;
        List<IAEStack<?>> changed = new ArrayList<>();
        for (IAEStack<?> output : details.getAEOutputs()) {
            if (output != null) changed.add(
                output.copy()
                    .reset());
        }
        if (!changed.isEmpty()) postChange(null, changed, getActionSource());
    }

    private IInterfaceViewable trackedProvider(InterfacePatternTarget target) {
        if (TRACKED == null || TRACKED_BY_ID == null || getDualTerminal().getActionableNode() == null) return null;
        try {
            Object tracker = ((Map<?, ?>) TRACKED_BY_ID.get(interfaceDelegate)).get(target.getEntryId());
            if (tracker == null) return null;
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) TRACKED.get(interfaceDelegate)).entrySet()) {
                if (entry.getValue() == tracker && entry.getKey() instanceof IInterfaceViewable viewable)
                    return viewable;
            }
        } catch (IllegalAccessException ignored) {}
        return null;
    }

    private void refreshCraftingAvailability(IInterfaceViewable viewable) {
        if (viewable == null || getDualTerminal().getActionableNode() == null) return;
        if (viewable instanceof IInterfaceHost interfaceHost) {
            interfaceHost.getInterfaceDuality()
                .updateCraftingList();
        }
        IGridNode node = interfaceNode(viewable);
        ICraftingProvider provider = viewable instanceof ICraftingProvider craftingProvider ? craftingProvider : null;
        (node == null ? getDualTerminal().getActionableNode()
            .getGrid() : node.getGrid()).postEvent(new MENetworkCraftingPatternChange(provider, node));
    }

    private static IGridNode interfaceNode(IInterfaceViewable viewable) {
        for (ForgeDirection side : ForgeDirection.values()) {
            IGridNode node = viewable.getGridNode(side);
            if (node != null) return node;
        }
        return null;
    }

    private SlotRestrictedInput findPatternSlot(SlotRestrictedInput.PlacableItemType type) {
        for (Object value : inventorySlots) {
            if (value instanceof SlotRestrictedInput slot && slot.getItemType() == type) {
                return slot;
            }
        }
        return null;
    }

    /** Saves edits to the nine workbench cells before encoding or closing, without accepting hidden extra inputs. */
    private boolean rememberArcaneLayout() {
        if (!isCraftingMode() && getDualTerminal().hasArcaneLayout()) {
            NBTTagList layout = new NBTTagList();
            for (int i = 0; i < DualTerminalGuiObject.PATTERN_SLOT_COUNT; i++) {
                IAEStack<?> stack = inputsSync.get()
                    .getAEStackInSlot(i);
                if (stack != null && (i >= 9 || !(stack instanceof IAEItemStack) || stack.getStackSize() != 1))
                    return false;
                if (i < 9) layout.appendTag(
                    stack == null ? new NBTTagCompound()
                        : ((IAEItemStack) stack).getItemStack()
                            .writeToNBT(new NBTTagCompound()));
            }
            getDualTerminal().setArcaneLayout(layout);
        }
        return true;
    }

    private ItemStack quickEncode() {
        pendingRecipeUpload = null;
        if (!rememberArcaneLayout()) return null;
        ItemStack previous = encodedPatternSlot.getStack();
        if (isCraftingMode()) {
            encodeWithInventorySizes(9, -1);
        } else {
            encodeWithInventorySizes(processingInputSize(), DualTerminalGuiObject.PATTERN_SLOT_COUNT);
        }
        // AE2 replaces the stack on success and leaves the original stack in place on failure.
        ItemStack encoded = encodedPatternSlot.getStack();
        return encoded == previous ? null : encoded;
    }

    /** Keeps occupied high slots and interior gaps, but avoids serializing hundreds of empty trailing NBT tags. */
    private int processingInputSize() {
        IAEStackInventory inputs = inputsSync.get();
        for (int slot = inputs.getSizeInventory() - 1; slot >= 0; slot--) {
            if (inputs.getAEStackInSlot(slot) != null) return slot + 1;
        }
        return 1;
    }

    private void quickEncodeAndMoveToInventory(boolean encodeWholeStack) {
        ItemStack output = quickEncode();
        if (output == null) return;
        if (encodeWholeStack) {
            ItemStack blanks = blankPatternSlot.getStack();
            blankPatternSlot.putStack(null);
            if (blanks != null) output.stackSize += blanks.stackSize;
        }
        if (!getPlayerInv().addItemStackToInventory(output)) {
            getPlayerInv().player.entityDropItem(output, 0);
        }
        encodedPatternSlot.putStack(null);
    }

    /**
     * PatternEncodingHelper serializes every slot reported by the backing AE
     * inventories. A crafting pattern must contain exactly the visible 3x3 input
     * grid, while processing includes every slot behind both scrollable grids.
     * Temporarily expose those logical sizes
     * while encoding without reallocating the backing inventories.
     */
    private void encodeWithInventorySizes(int inputSize, int outputSize) {
        if (AE_STACK_INVENTORY_SIZE == null) {
            throw new IllegalStateException("Unable to access AE2 pattern inventory size");
        }
        IAEStackInventory inputs = inputsSync.get();
        IAEStackInventory outputs = outputsSync.get();
        int oldInputSize = -1;
        int oldOutputSize = -1;
        encodingWithLogicalInventorySize = true;
        try {
            oldInputSize = AE_STACK_INVENTORY_SIZE.getInt(inputs);
            oldOutputSize = AE_STACK_INVENTORY_SIZE.getInt(outputs);
            AE_STACK_INVENTORY_SIZE.setInt(inputs, inputSize);
            if (outputSize >= 0) AE_STACK_INVENTORY_SIZE.setInt(outputs, outputSize);
            invokeNativeEncode();
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Unable to resize AE2 pattern inventory for encoding", exception);
        } finally {
            try {
                if (oldInputSize >= 0) AE_STACK_INVENTORY_SIZE.setInt(inputs, oldInputSize);
                if (oldOutputSize >= 0 && outputSize >= 0) AE_STACK_INVENTORY_SIZE.setInt(outputs, oldOutputSize);
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException("Unable to restore AE2 pattern inventory size", exception);
            } finally {
                encodingWithLogicalInventorySize = false;
            }
        }
        // The native encode-time sync above was deliberately suppressed. Send
        // the encoded output slot and the restored full inventories together.
        if (Platform.isServer()) detectAndSendChanges();
    }

    /**
     * AE2's hybrid container assumes the backing crafting matrix has exactly the
     * same size as its input inventory while its recipe calculation still uses
     * only the first 3x3 cells. Expand that existing object (which is also held by
     * SlotPatternTerm) so switching between 3x3 crafting and 4x4 processing is safe.
     */
    private void expandCraftingMatrix() {
        if (CRAFTING_MATRIX == null || INTERNAL_SIZE == null || INTERNAL_ITEMS == null) {
            throw new IllegalStateException("Unable to access AE2 crafting matrix fields");
        }
        try {
            IInventory matrix = (IInventory) CRAFTING_MATRIX.get(this);
            int size = getPatternInputsWidth() * getPatternInputsHeigh() * getPatternInputPages();
            INTERNAL_SIZE.setInt(matrix, size);
            INTERNAL_ITEMS.set(matrix, new ItemStack[size]);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Unable to expand AE2 crafting matrix", exception);
        }
    }

    /** Keeps one filled cursor container while returning the remaining empty containers to the player inventory. */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private boolean prepareSingleContainerFill(EntityPlayerMP player) {
        ItemStack hand = player.inventory.getItemStack();
        IAEStack<?> target = getTargetStack();
        if (hand == null || hand.stackSize <= 1 || target == null) return true;

        IAEStackType type = target.getStackType();
        if (!type.isContainerItemForType(hand)) return true;
        ItemStack singleContainer = hand.copy();
        singleContainer.stackSize = 1;
        var simulatedFill = type.fillContainer(singleContainer.copy(), target);
        if (simulatedFill.left() == null || simulatedFill.rightLong() <= 0) return true;

        ItemStack unusedContainers = hand.copy();
        unusedContainers.stackSize--;
        if (!canFullyStore(player.inventory, unusedContainers)) {
            // #tr gtnr.gui.gtneverreset.quick_terminal.container_inventory_full
            // # No inventory space for the remaining empty containers.
            // # zh_CN 物品栏没有空间存放剩余的空容器。
            player.addChatMessage(
                new ChatComponentTranslation("gtnr.gui.gtneverreset.quick_terminal.container_inventory_full"));
            return false;
        }

        player.inventory.addItemStackToInventory(unusedContainers);
        player.inventory.setItemStack(singleContainer);
        player.inventory.markDirty();
        return true;
    }

    private static boolean canFullyStore(InventoryPlayer inventory, ItemStack incoming) {
        int remaining = incoming.stackSize;
        for (ItemStack existing : inventory.mainInventory) {
            if (existing == null || existing.getItem() != incoming.getItem()
                || existing.getItemDamage() != incoming.getItemDamage()
                || !ItemStack.areItemStackTagsEqual(existing, incoming)) continue;
            int limit = Math.min(existing.getMaxStackSize(), inventory.getInventoryStackLimit());
            remaining -= Math.max(0, limit - existing.stackSize);
            if (remaining <= 0) return true;
        }
        for (ItemStack existing : inventory.mainInventory) {
            if (existing != null) continue;
            remaining -= Math.min(incoming.getMaxStackSize(), inventory.getInventoryStackLimit());
            if (remaining <= 0) return true;
        }
        return false;
    }

    private boolean isInterfaceEntry(long id) {
        if (TRACKED_BY_ID == null) return false;
        try {
            return ((Map<?, ?>) TRACKED_BY_ID.get(interfaceDelegate)).containsKey(id);
        } catch (IllegalAccessException ignored) {
            return false;
        }
    }

    private static Object readField(Object owner, String name) {
        Field field = findField(owner.getClass(), name);
        if (field == null) return null;
        try {
            return field.get(owner);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private static int readIntField(Object owner, String name, int fallback) {
        Field field = findField(owner.getClass(), name);
        if (field == null) return fallback;
        try {
            return field.getInt(owner);
        } catch (IllegalAccessException ignored) {
            return fallback;
        }
    }

    private static boolean readBooleanField(Object owner, String name, boolean fallback) {
        Field field = findField(owner.getClass(), name);
        if (field == null) return fallback;
        try {
            return field.getBoolean(owner);
        } catch (IllegalAccessException ignored) {
            return fallback;
        }
    }

    private static Field findTrackedById() {
        return findField(ContainerInterfaceTerminal.class, "trackedById");
    }

    private static Method findInterfaceSlotSync() {
        for (Class<?> type : ContainerInterfaceTerminal.class.getDeclaredClasses()) {
            if (type.getSimpleName()
                .equals("InvTracker")) {
                return findMethod(
                    ContainerInterfaceTerminal.class,
                    "syncIfaceSlot",
                    type,
                    long.class,
                    int.class,
                    ItemStack.class);
            }
        }
        return null;
    }

    private static Field findField(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            Method method = owner.getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private void invokeNativeEncode() {
        if (NATIVE_ENCODE == null) throw new IllegalStateException("Unable to access AE2 pattern encoder");
        try {
            NATIVE_ENCODE.invoke(this);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to invoke AE2 pattern encoder", exception);
        }
    }

    private record RecipePoolSearch(Query query, int snapshotId, ItemStack pattern, ItemStack snapshot, IGrid grid,
        RecipeRoutingSearch.Result result, List<RecipeRoutingSearch.Conflict> conflicts) {}

    private static final class QuickTerminalPrimaryGui extends PrimaryGui {

        private QuickTerminalPrimaryGui(ItemStack icon, int terminalSlot) {
            super(null, icon, null, ForgeDirection.UNKNOWN);
            setSlotIndex(terminalSlot);
        }

        @Override
        public void open(EntityPlayer player) {
            int terminalSlot = slotIndex;
            if (slotIndex >= Platform.baublesSlotsOffset) {
                terminalSlot = WirelessTerminalSession.BAUBLE_SLOT_OFFSET + (slotIndex - Platform.baublesSlotsOffset);
            }
            WirelessTerminalGuiHandler
                .openGui(player, terminalSlot, WirelessTerminalGuiType.WirelessDualInterfaceTerminal);
        }
    }
}
