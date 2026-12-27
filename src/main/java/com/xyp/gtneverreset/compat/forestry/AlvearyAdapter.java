package com.xyp.gtneverreset.compat.forestry;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraftforge.oredict.OreDictionary;

import forestry.api.multiblock.IAlvearyComponent;
import forestry.api.multiblock.IAlvearyController;
import forestry.apiculture.blocks.BlockAlveary;
import forestry.apiculture.blocks.BlockAlveary.Type;
import forestry.apiculture.multiblock.TileAlvearyFan;
import forestry.apiculture.multiblock.TileAlvearyHeater;
import forestry.apiculture.multiblock.TileAlvearyHygroregulator;
import forestry.apiculture.multiblock.TileAlvearyPlain;
import forestry.apiculture.multiblock.TileAlvearySieve;
import forestry.apiculture.multiblock.TileAlvearyStabiliser;
import forestry.apiculture.multiblock.TileAlvearySwarmer;
import forestry.core.utils.BlockUtil;
import forestry.plugins.PluginApiculture;

public final class AlvearyAdapter {

    private AlvearyAdapter() {}

    public static ItemStack plain() {
        BlockAlveary block = alveary();
        return block == null ? null : block.get(Type.PLAIN);
    }

    public static List<ItemStack> components() {
        BlockAlveary block = alveary();
        if (block == null) return List.of();
        List<ItemStack> items = new ArrayList<>();
        for (Type type : Type.VALUES) {
            if (type != Type.ENTRANCE) items.add(block.get(type));
        }
        return List.copyOf(items);
    }

    public static boolean componentItem(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemBlock)) return false;
        int meta = stack.getItemDamage();
        return Block.getBlockFromItem(stack.getItem()) == alveary() && meta >= 0
            && meta < Type.VALUES.length
            && meta != Type.ENTRANCE.ordinal();
    }

    public static boolean component(TileEntity tile) {
        return tile instanceof IAlvearyComponent<?> && !tile.isInvalid();
    }

    public static boolean moduleSlot(int x, int y, int z) {
        return x >= -1 && x <= 1 && z >= -1 && z <= 1 && (y == -1 || y == 0 && (x != 0 || z != 0));
    }

    public static boolean plainBlock(Block block, int meta) {
        return block != null && block == alveary() && (meta == Type.PLAIN.ordinal() || meta == Type.ENTRANCE.ordinal());
    }

    public static boolean matches(Block actual, int actualMeta, Block expected, int expectedMeta) {
        if (actual == null || actual != expected || actual != alveary()) return false;
        return actualMeta == expectedMeta && actualMeta >= 0 && actualMeta < Type.VALUES.length
            || plainBlock(actual, actualMeta) && plainBlock(expected, expectedMeta);
    }

    private static BlockAlveary alveary() {
        return PluginApiculture.blocks == null ? null : PluginApiculture.blocks.alveary;
    }

    public static List<ItemStack> roofs() {
        return Roofs.ITEMS.stream()
            .map(ItemStack::copy)
            .toList();
    }

    public static boolean roof(Block block, int meta) {
        if (meta < 0 || meta >= 8 || !(block instanceof BlockSlab)) return false;
        for (ItemStack stack : Roofs.ITEMS) {
            if (stack.getItemDamage() == meta && Block.getBlockFromItem(stack.getItem()) == block) return true;
        }
        return false;
    }

    private static List<ItemStack> roofItems() {
        List<ItemStack> slabs = new ArrayList<>();
        if (BlockUtil.isWoodSlabBlock(Blocks.wooden_slab)) {
            for (int meta = 0; meta < 6; meta++) slabs.add(new ItemStack(Blocks.wooden_slab, 1, meta));
        }
        Map<String, ItemStack> others = new TreeMap<>();
        for (ItemStack stack : OreDictionary.getOres("slabWood", false)) {
            if (stack == null || stack.hasTagCompound() || !(stack.getItem() instanceof ItemBlock item)) continue;
            Block block = Block.getBlockFromItem(item);
            if (block == Blocks.wooden_slab || !(block instanceof BlockSlab) || block.isOpaqueCube()) continue;
            int meta = stack.getItemDamage() == OreDictionary.WILDCARD_VALUE ? 0 : stack.getItemDamage();
            // Forestry's own wood variants use a tile and item NBT. Block id and damage cannot reproduce those.
            if (meta < 0 || meta >= 8
                || block.hasTileEntity(meta)
                || item.getMetadata(meta) != meta
                || block.damageDropped(meta) != meta
                || Item.getItemFromBlock(block) != item
                || !BlockUtil.isWoodSlabBlock(block)) continue;
            String key = Item.itemRegistry.getNameForObject(item) + "@" + meta;
            others.put(key, new ItemStack(item, 1, meta));
        }
        slabs.addAll(others.values());
        return List.copyOf(slabs);
    }

    public static TileEntity origin(TileEntity tile) {
        IAlvearyController controller = controller(tile);
        if (controller == null || !controller.isAssembled()
            || controller.getComponents()
                .size() != 27)
            return null;
        World world = tile.getWorldObj();
        if (world == null || world != controller.getWorld()
            || tileAt(world, tile.xCoord, tile.yCoord, tile.zCoord) != tile) return null;
        // Forestry reports the center of the entrance layer, one block above the fixed plain interior.
        ChunkCoordinates top = controller.getCoordinates();
        if (top == null || Math.abs(tile.xCoord - top.posX) > 1
            || Math.abs(tile.zCoord - top.posZ) > 1
            || tile.yCoord < top.posY - 2
            || tile.yCoord > top.posY) return null;
        TileEntity center = tileAt(world, top.posX, top.posY - 1, top.posZ);
        if (!(center instanceof TileAlvearyPlain) || controller(center) != controller) return null;
        return plainBlock(
            world.getBlock(top.posX, top.posY - 1, top.posZ),
            world.getBlockMetadata(top.posX, top.posY - 1, top.posZ)) ? center : null;
    }

    public static Match identify(TileEntity tile) {
        TileEntity center = origin(tile);
        if (center == null) return null;
        World world = center.getWorldObj();
        int x = center.xCoord, y = center.yCoord, z = center.zCoord;
        IAlvearyController controller = controller(center);
        List<ItemStack> components = new ArrayList<>(27);
        List<ItemStack> roofs = new ArrayList<>(9);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int px = x + dx, py = y + dy, pz = z + dz;
                    TileEntity part = tileAt(world, px, py, pz);
                    if (part == null || controller(part) != controller || world.getBlock(px, py, pz) != alveary())
                        return null;
                    int meta = world.getBlockMetadata(px, py, pz);
                    if (meta < 0 || meta >= Type.VALUES.length || !nativePart(part, Type.VALUES[meta])) return null;
                    if (meta == Type.ENTRANCE.ordinal()) meta = Type.PLAIN.ordinal();
                    if (!moduleSlot(dx, dy, dz) && meta != Type.PLAIN.ordinal()) return null;
                    components.add(new ItemStack(alveary(), 1, meta));
                }
            }
        }
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                int px = x + dx, pz = z + dz;
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    if (!world.blockExists(px, y + 1, pz) || world.getBlock(px, y + 1, pz)
                        .isOpaqueCube()) return null;
                    continue;
                }
                if (!world.blockExists(px, y + 2, pz)) return null;
                Block block = world.getBlock(px, y + 2, pz);
                int meta = world.getBlockMetadata(px, y + 2, pz);
                if (!roof(block, meta)) return null;
                roofs.add(new ItemStack(block, 1, meta));
            }
        }
        return new Match(x, y, z, List.copyOf(components), List.copyOf(roofs));
    }

    private static boolean nativePart(TileEntity part, Type type) {
        return switch (type) {
            case PLAIN, ENTRANCE -> part instanceof TileAlvearyPlain;
            case SWARMER -> part instanceof TileAlvearySwarmer;
            case FAN -> part instanceof TileAlvearyFan;
            case HEATER -> part instanceof TileAlvearyHeater;
            case HYGRO -> part instanceof TileAlvearyHygroregulator;
            case STABILIZER -> part instanceof TileAlvearyStabiliser;
            case SIEVE -> part instanceof TileAlvearySieve;
        };
    }

    private static IAlvearyController controller(TileEntity tile) {
        if (!(tile instanceof IAlvearyComponent<?>part) || tile.isInvalid()) return null;
        var logic = part.getMultiblockLogic();
        return logic != null && logic.isConnected() ? logic.getController() : null;
    }

    private static TileEntity tileAt(World world, int x, int y, int z) {
        if (!world.blockExists(x, y, z)) return null;
        Chunk chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
        if (chunk == null || chunk instanceof EmptyChunk || !chunk.isChunkLoaded) return null;
        Object found = chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
        return found instanceof TileEntity tile && !tile.isInvalid() ? tile : null;
    }

    /** The fixed interior is the origin. Components and roof slabs are ordered by increasing Y, then Z, then X. */
    public record Match(int x, int y, int z, List<ItemStack> components, List<ItemStack> roofs) {}

    private static final class Roofs {

        static final List<ItemStack> ITEMS = roofItems();
    }
}
