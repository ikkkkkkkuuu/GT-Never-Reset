package com.xyp.gtneverreset.common.me.routing.machine;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;

import com.xyp.gtneverreset.common.wireless.WirelessHatchOwner;
import com.xyp.gtneverreset.mixins.late.gregtech.CraftingMonitorHatchAccessor;

import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;

/** Finds formed controllers that actually have the hatch in one of their input lists. */
public final class HatchOwners {

    private static final Field CRAFTING_ICON_OWNER = craftingIconOwnerField();
    private static final ThreadLocal<Map<World, Map<IMetaTileEntity, List<MTEMultiBlockBase>>>> LOOKUP_SCANS = new ThreadLocal<>();

    private HatchOwners() {}

    static void beginLookup() {
        LOOKUP_SCANS.set(new IdentityHashMap<>());
    }

    static void endLookup() {
        LOOKUP_SCANS.remove();
    }

    public static ChunkCoordinates ownerOf(IMetaTileEntity hatch, World world) {
        if (hatch == null || !(hatch.getBaseMetaTileEntity() instanceof TileEntity tile) || tile.getWorldObj() != world)
            return null;
        TileEntity controller = controllerTile(hatch, tile);
        return controller == null ? null
            : new ChunkCoordinates(controller.xCoord, controller.yCoord, controller.zCoord);
    }

    public static TileEntity controllerTile(IMetaTileEntity hatch, TileEntity hatchTile) {
        List<MTEMultiBlockBase> owners = controllers(hatch, hatchTile);
        return owners.isEmpty() ? null
            : (TileEntity) owners.get(0)
                .getBaseMetaTileEntity();
    }

    public static List<MTEMultiBlockBase> controllers(IMetaTileEntity hatch, TileEntity hatchTile) {
        if (!(hatch instanceof MTEHatch actualHatch) || !actualHatch.isValid()
            || !Worlds.isLoaded(hatchTile)
            || hatch.getBaseMetaTileEntity() != hatchTile) return List.of();
        World world = hatchTile.getWorldObj();
        Set<MTEMultiBlockBase> owners = new LinkedHashSet<>();
        if (actualHatch instanceof WirelessHatchOwner tracked) {
            for (var controller : tracked.wirelessFrequency$getControllers()) {
                if (owns(controller, hatch, world)) owners.add(controller);
            }
        }
        if (actualHatch instanceof CraftingMonitorHatchAccessor accessor) {
            for (var watcher : accessor.gtnr$getWatchers()) {
                if (watcher instanceof MTEMultiBlockBase controller && owns(controller, hatch, world))
                    owners.add(controller);
            }
        }
        TileEntity iconOwner = Worlds.loadedTile(world, craftingIconOwner(actualHatch));
        if (iconOwner instanceof IGregTechTileEntity gt
            && gt.getMetaTileEntity() instanceof MTEMultiBlockBase controller
            && owns(controller, hatch, world)) owners.add(controller);
        if (!owners.isEmpty()) return List.copyOf(owners);
        // Some addon hatches set only their display icon. Index loaded controllers once in this lookup.
        Map<World, Map<IMetaTileEntity, List<MTEMultiBlockBase>>> scans = LOOKUP_SCANS.get();
        Map<IMetaTileEntity, List<MTEMultiBlockBase>> index = scans == null ? index(world)
            : scans.computeIfAbsent(world, HatchOwners::index);
        List<MTEMultiBlockBase> candidates = index.get(hatch);
        return candidates == null ? List.of()
            : candidates.stream()
                .filter(candidate -> owns(candidate, hatch, world))
                .toList();
    }

    private static boolean owns(MTEMultiBlockBase controller, IMetaTileEntity hatch, World world) {
        if (!controller.mMachine || !(controller.getBaseMetaTileEntity() instanceof TileEntity tile)
            || tile.getWorldObj() != world
            || !Worlds.isLoaded(tile)
            || controller.getBaseMetaTileEntity()
                .getMetaTileEntity() != controller)
            return false;
        return controller.mInputHatches.contains(hatch) || controller.mInputBusses.contains(hatch)
            || controller.mDualInputHatches.contains(hatch);
    }

    private static Map<IMetaTileEntity, List<MTEMultiBlockBase>> index(World world) {
        Map<IMetaTileEntity, List<MTEMultiBlockBase>> owners = new IdentityHashMap<>();
        for (Object entry : world.loadedTileEntityList) {
            if (!(entry instanceof IGregTechTileEntity tile)
                || !(tile.getMetaTileEntity() instanceof MTEMultiBlockBase controller)
                || !controller.mMachine) continue;
            indexHatches(owners, controller.mInputBusses, controller);
            indexHatches(owners, controller.mInputHatches, controller);
            indexHatches(owners, controller.mDualInputHatches, controller);
        }
        return owners;
    }

    private static void indexHatches(Map<IMetaTileEntity, List<MTEMultiBlockBase>> owners, Collection<?> hatches,
        MTEMultiBlockBase controller) {
        for (Object hatch : hatches) {
            if (hatch instanceof IMetaTileEntity meta) owners.computeIfAbsent(meta, ignored -> new ArrayList<>())
                .add(controller);
        }
    }

    private static Field craftingIconOwnerField() {
        try {
            Field field = MTEHatch.class.getDeclaredField("ae2CraftingIconOwner");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | SecurityException ignored) {
            return null;
        }
    }

    private static ChunkCoordinates craftingIconOwner(MTEHatch hatch) {
        if (CRAFTING_ICON_OWNER == null) return null;
        try {
            return CRAFTING_ICON_OWNER.get(hatch) instanceof ChunkCoordinates owner ? owner : null;
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }
}
