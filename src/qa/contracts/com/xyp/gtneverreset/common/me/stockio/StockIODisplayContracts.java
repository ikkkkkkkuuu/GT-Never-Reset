package com.xyp.gtneverreset.common.me.stockio;

import java.lang.reflect.Proxy;

import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.me.advancedio.BusTarget;

import appeng.me.helpers.AENetworkProxy;

public final class StockIODisplayContracts {

    private static final int LAST_SLOT = StockIOLogic.SLOT_COUNT - 1;

    public static void main(String[] args) {
        checkStaggering();
        checkMachineTransactions();
        checkOutputFace();
        var network = new TestNetwork();
        StockIOLogic logic = new StockIOLogic(network.host());
        // With empty filters, every display rebuild clears all four sentinel values.
        setAmounts(logic);
        for (int tick = 0; tick <= 40; tick++) {
            network.timer = tick;
            logic.tick();
        }
        checkAmounts(logic, 7, "unobserved tick rebuilt display");
        require(network.targetChecks == 9, "recycling schedule stopped without a viewer");
        logic.refreshDisplayAmounts(true);
        checkAmounts(logic, 0, "first viewer did not refresh");
        setAmounts(logic);
        logic.refreshDisplayAmounts(false);
        logic.refreshDisplayAmounts(true);
        checkAmounts(logic, 7, "second page or simultaneous viewer rebuilt the same snapshot");

        network.timer++;
        logic.refreshDisplayAmounts(false);
        checkAmounts(logic, 7, "early display refresh");
        logic.refreshDisplayAmounts(true);
        checkAmounts(logic, 0, "reopening a panel failed to refresh");
        setAmounts(logic);
        logic.policyChanged();
        logic.tick();
        logic.refreshDisplayAmounts(false);
        checkAmounts(logic, 7, "same-tick policy edit repeated the network scan");
        network.timer++;
        logic.refreshDisplayAmounts(false);
        checkAmounts(logic, 0, "policy changes must refresh the next display");
        setAmounts(logic);
        network.timer += logic.getRefreshTime();
        logic.tick();
        logic.refreshDisplayAmounts(false);
        checkAmounts(logic, 0, "scheduled refresh was missed");

        setAmounts(logic);
        network.active = false;
        logic.tick();
        checkAmounts(logic, 0, "offline tick retained old quantities");
        logic.refreshDisplayAmounts(false);
        checkAmounts(logic, 0, "offline network still offered stock");
        network.active = true;
        setAmounts(logic);
        logic.refreshDisplayAmounts(false);
        checkAmounts(logic, 0, "reconnected network retained stale amounts");
        setAmounts(logic);
        network.timer = 1;
        logic.refreshDisplayAmounts(false);
        checkAmounts(logic, 0, "clock reset left the cache stuck");
        System.out.println("Stock IO display, transaction and output contracts passed");
    }

    private static void checkMachineTransactions() {
        var grid = new TestNetwork();
        var logic = new StockIOLogic(grid.host());
        var item = new ItemStack(new Item(), 3);
        StockIOSnapshot full = logic.startRecipe();
        require(full.items.length == 900 && full.fluids.length == 900, "public slot layout changed");
        full.items[LAST_SLOT] = item;
        require(!logic.endRecipe(full), "accepted an injected stack in a previously empty slot");
        StockIOSnapshot single = logic.startRecipe(false, LAST_SLOT);
        require(single.items.length == 900 && single.slot(LAST_SLOT) == LAST_SLOT, "public fuel slot remapped");
        logic.cancelRecipe(single);
        for (int i = 0; i < 1024; i++) {
            var empty = logic.startMachineRecipe();
            require(empty.items.length == 0 && empty.fluids.length == 0, "empty machine allocated full snapshot");
            require(logic.startMachineRecipe() == null, "overlapping machine transactions");
            require(logic.endRecipe(empty) && !logic.endRecipe(empty), "duplicate commit");
        }
        var fuel = logic.startFuelRecipe(false, LAST_SLOT);
        require(fuel.items.length == 1 && fuel.slot(0) == LAST_SLOT, "wrong compact fuel slot");
        logic.cancelRecipe(fuel);
        require(!logic.endRecipe(fuel), "committed cancelled fuel");

        var marked = new StockIOSnapshot(logic, new int[] { 12, LAST_SLOT });
        marked.items[1] = item.copy();
        var inputs = new StockIORecipeBridge.LocalInputs(marked);
        ItemStack[] current = inputs.items(new ItemStack[] { item, null });
        require(current.length == 3 && current[1] == null && current[2] == marked.items[1], "local input order");
        require(inputs.items(null) == current && current[0] != item, "lookup and consumption lost their shared copy");
        current[0].stackSize--;
        require(inputs.valid() && item.stackSize == 3, "local input consumed before commit");
        inputs.commit();
        require(item.stackSize == 2, "local input not committed");
        current[0].stackSize++;
        require(!inputs.valid(), "local input increased");
        grid.active = false;
        require(logic.startMachineRecipe() == null && logic.startFuelRecipe(true, 0) == null, "offline recipe");
    }

    private static void checkOutputFace() {
        int[] calls = new int[2];
        ForgeDirection face = ForgeDirection.SOUTH;
        ISidedInventory tile = (ISidedInventory) Proxy.newProxyInstance(
            ISidedInventory.class.getClassLoader(), new Class<?>[] { ISidedInventory.class }, (proxy, method, args) -> {
                if (method.getName().equals("canExtractItem")) {
                    require((int) args[2] == face.ordinal(), "wrong output side");
                    calls[0]++;
                    return (int) args[0] != 4;
                }
                if (method.getName().equals("getAccessibleSlotsFromSide")) {
                    require((int) args[0] == face.ordinal(), "wrong slot list side");
                    return ++calls[1] == 1 ? new int[] { 3, 4, 6 } : new int[] { 5 };
                }
                throw new AssertionError("unexpected access " + method);
            });
        var outputs = new BusTarget.NativeOutputSlots(tile, face);
        ItemStack item = new ItemStack(new Item());
        require(!outputs.canExtract(3, null) && !outputs.canExtract(4, item) && calls[1] == 0, "early rejection");
        require(outputs.canExtract(3, item) && !outputs.canExtract(5, item) && outputs.canExtract(6, item), "slot mask");
        require(calls[0] == 4 && calls[1] == 1, "per-stack checks and one slot query per output pass");
        outputs = new BusTarget.NativeOutputSlots(tile, face);
        require(!outputs.canExtract(3, item) && outputs.canExtract(5, item) && calls[1] == 2, "stale slot mask");
    }

    private static void checkStaggering() {
        for (int interval : new int[] { 1, 20, 100 }) {
            for (int stride : new int[] { 1, interval }) {
                int[] scans = new int[interval];
                for (int x = -interval; x < 0; x++) {
                    int count = 0;
                    for (int tick = 0; tick < interval; tick++) {
                        if (StockingRefresh.isDue(tick, interval, x * stride, 65, -43)) {
                            scans[tick]++;
                            count++;
                        }
                    }
                    require(count == 1, "port did not refresh exactly once per interval");
                }
                for (int count : scans) require(count == 1, "stocking scans all landed on the same tick");
            }
        }
    }

    private static void setAmounts(StockIOLogic logic) {
        logic.networkItems[0] = logic.offeredItems[0] = 7;
        logic.networkFluids[LAST_SLOT] = logic.offeredFluids[LAST_SLOT] = 7;
    }

    private static void checkAmounts(StockIOLogic logic, long amount, String message) {
        require(
            logic.networkItems[0] == amount && logic.offeredItems[0] == amount
                && logic.networkFluids[LAST_SLOT] == amount
                && logic.offeredFluids[LAST_SLOT] == amount,
            message);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class TestNetwork extends AENetworkProxy {

        private long timer;
        private int targetChecks;
        private boolean active = true;

        private TestNetwork() {
            super(null, "test", null, false);
        }

        @Override
        public boolean isActive() {
            return active;
        }

        private StockIOLogic.Host host() {
            return (StockIOLogic.Host) Proxy.newProxyInstance(
                StockIOLogic.Host.class.getClassLoader(),
                new Class<?>[] { StockIOLogic.Host.class },
                (proxy, method, args) -> switch (method.getName()) {
                case "getProxy" -> this;
                case "getTimer" -> timer;
                case "isServerSide" -> true;
                case "markDirty" -> null;
                case "getTarget" -> {
                targetChecks++;
                yield null;
                }
                default -> throw new AssertionError("Unexpected host method " + method.getName());
                });
        }
    }
}
