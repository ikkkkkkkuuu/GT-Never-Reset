package com.xyp.gtneverreset.compat.bloodmagic;

import java.util.List;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.xyp.gtneverreset.common.machine.multiblock.BloodMeteorHarvester;
import com.xyp.gtneverreset.common.world.BloodMeteorSite.PlacementRule;

import WayofTime.alchemicalWizardry.AlchemicalWizardry;
import WayofTime.alchemicalWizardry.ModBlocks;
import WayofTime.alchemicalWizardry.api.soulNetwork.SoulNetworkHandler;
import WayofTime.alchemicalWizardry.common.entity.projectile.EntityMeteor;
import WayofTime.alchemicalWizardry.common.summoning.meteor.Meteor;
import WayofTime.alchemicalWizardry.common.summoning.meteor.MeteorRegistry;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

public final class BloodMeteorAdapter {

    private static final String CONTROLLER_TAG = "GTNRBloodMeteorController";
    private static final ThreadLocal<ControlledImpact> CONTROLLED_IMPACT = new ThreadLocal<>();

    private BloodMeteorAdapter() {}

    public static boolean isRitualEnabled() {
        return !AlchemicalWizardry.ritualDisabledFallingTower;
    }

    public static Block masterRitualStone() {
        return ModBlocks.blockMasterStone;
    }

    public static Block largeBloodstoneBrick() {
        return ModBlocks.largeBloodStoneBrick;
    }

    public static int radius(ItemStack offering) {
        Meteor meteor = findMeteor(offering);
        return meteor == null ? 0 : meteor.radius;
    }

    public static boolean canPay(EntityPlayerMP owner, ItemStack offering) {
        Meteor meteor = findMeteor(offering);
        return meteor != null && owner != null
            && SoulNetworkHandler.canSyphonFromOnlyNetwork(SoulNetworkHandler.getUsername(owner), meteor.cost);
    }

    public static boolean pay(EntityPlayerMP owner, ItemStack offering) {
        Meteor meteor = findMeteor(offering);
        return meteor != null && owner != null
            && SoulNetworkHandler.syphonFromNetwork(SoulNetworkHandler.getUsername(owner), meteor.cost) == meteor.cost;
    }

    public static UUID launch(WorldServer world, int x, int y, int z, int controllerX, int controllerY, int controllerZ,
        ItemStack offering) {
        int meteorId = MeteorRegistry.getMeteorIDForItem(offering);
        if (meteorId < 0 || !world.getChunkProvider()
            .chunkExists(x >> 4, z >> 4)) return null;
        EntityMeteor meteor = new EntityMeteor(world, x + 0.5, y, z + 0.5, meteorId);
        meteor.motionY = -1;
        NBTTagCompound controller = new NBTTagCompound();
        controller.setInteger("x", controllerX);
        controller.setInteger("y", controllerY);
        controller.setInteger("z", controllerZ);
        meteor.getEntityData()
            .setTag(CONTROLLER_TAG, controller);
        return world.spawnEntityInWorld(meteor) ? meteor.getUniqueID() : null;
    }

    public static void place(WorldServer world, int x, int y, int z, ItemStack offering, PlacementRule mayPlace) {
        Meteor meteor = findMeteor(offering);
        if (meteor == null) return;
        ControlledImpact previous = CONTROLLED_IMPACT.get();
        CONTROLLED_IMPACT.set(new ControlledImpact(meteor, world, mayPlace));
        try {
            meteor.createMeteorImpact(world, x, y, z, List.of());
        } finally {
            if (previous == null) CONTROLLED_IMPACT.remove();
            else CONTROLLED_IMPACT.set(previous);
        }
    }

    public static boolean isMachineMeteor(EntityMeteor meteor) {
        return meteor.getEntityData()
            .hasKey(CONTROLLER_TAG);
    }

    public static void notifyMachineImpact(EntityMeteor meteor, int x, int y, int z) {
        if (!(meteor.worldObj instanceof WorldServer world)) return;
        NBTTagCompound controller = meteor.getEntityData()
            .getCompoundTag(CONTROLLER_TAG);
        int controllerX = controller.getInteger("x");
        int controllerY = controller.getInteger("y");
        int controllerZ = controller.getInteger("z");
        if (!world.getChunkProvider()
            .chunkExists(controllerX >> 4, controllerZ >> 4)) return;
        if (world.getTileEntity(controllerX, controllerY, controllerZ) instanceof IGregTechTileEntity tile
            && tile.getMetaTileEntity() instanceof BloodMeteorHarvester harvester) {
            harvester.onMeteorImpact(meteor.getUniqueID(), world, x, y, z);
        }
    }

    public static boolean isControlledImpact(Meteor meteor, World world) {
        ControlledImpact impact = CONTROLLED_IMPACT.get();
        return impact != null && impact.meteor() == meteor && impact.world() == world;
    }

    public static boolean mayPlace(Meteor meteor, World world, int x, int y, int z) {
        ControlledImpact impact = CONTROLLED_IMPACT.get();
        return impact == null || impact.meteor() != meteor
            || impact.world() != world
            || impact.placementRule()
                .test(x, y, z);
    }

    private static Meteor findMeteor(ItemStack offering) {
        int meteorId = MeteorRegistry.getMeteorIDForItem(offering);
        return meteorId < 0 ? null : MeteorRegistry.meteorList.get(meteorId);
    }

    private record ControlledImpact(Meteor meteor, World world, PlacementRule placementRule) {}
}
