package com.xyp.gtneverreset.common.me.stockio;

import java.lang.reflect.Proxy;

import appeng.me.helpers.AENetworkProxy;

public final class StockIODisplayContracts {

    private static final int LAST_SLOT = StockIOLogic.SLOT_COUNT - 1;

    public static void main(String[] args) {
        checkStaggering();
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
        System.out.println("Stock IO display contracts passed");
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
