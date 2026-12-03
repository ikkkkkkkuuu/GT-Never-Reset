package com.xyp.gtneverreset.common.crafting.quantum.hooks.ticking;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.world.World;

import com.xyp.gtneverreset.common.crafting.quantum.crafting.CraftingCalculation;

public final class TickHandler {

    private static final TickHandler INSTANCE = new TickHandler();

    private final Set<CraftingCalculation> running = new HashSet<>();
    private long sessionEpoch;
    private boolean accepting = true;

    public static TickHandler instance() {
        return INSTANCE;
    }

    public synchronized long getCraftingSessionEpoch() {
        return this.sessionEpoch;
    }

    public synchronized boolean isCurrentSession(long sessionEpoch) {
        return this.accepting && sessionEpoch == this.sessionEpoch;
    }

    public boolean registerCraftingSimulation(World world, CraftingCalculation calculation, long sessionEpoch) {
        synchronized (this) {
            if (this.accepting && sessionEpoch == this.sessionEpoch) {
                this.running.add(calculation);
                return true;
            }
        }
        calculation.cancel();
        return false;
    }

    public synchronized void unregisterCraftingSimulation(World world, CraftingCalculation calculation) {
        this.running.remove(calculation);
    }

    public synchronized void openSession() {
        this.sessionEpoch++;
        this.accepting = true;
    }

    public void closeSession() {
        CraftingCalculation[] cancelled;
        synchronized (this) {
            this.accepting = false;
            this.sessionEpoch++;
            cancelled = this.running.toArray(new CraftingCalculation[0]);
            this.running.clear();
        }
        for (CraftingCalculation calculation : cancelled) {
            calculation.cancel();
        }
    }
}
