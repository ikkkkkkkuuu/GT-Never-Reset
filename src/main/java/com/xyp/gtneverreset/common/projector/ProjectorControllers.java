package com.xyp.gtneverreset.common.projector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.alignment.constructable.IMultiblockInfoContainer;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.GTNeverReset;

import cpw.mods.fml.common.registry.GameRegistry;
import it.unimi.dsi.fastutil.ints.IntArrayList;

/** Index of externally registered StructureLib anchors. Only local registry entries are instantiated. */
final class ProjectorControllers {

    static final int EXTERNAL = 1 << 30;
    private static final Map<Integer, ItemStack> ITEMS = new HashMap<>();
    private static final Map<Class<?>, Integer> TILES = new HashMap<>();
    private static final Map<String, Integer> NAMES = new HashMap<>();
    private static final Set<Integer> COLLISIONS = new HashSet<>();
    private static int enchantingCore = -1;
    private static Block hint, plainFlower, luminousFlower, functional;
    private static ProjectorStructure.Choice flowerPalette;

    static {
        for (String type : IMultiblockInfoContainer.MULTIBLOCK_MAP.keySet()) {
            try {
                index(
                    Class.forName(type, false, ProjectorControllers.class.getClassLoader())
                        .asSubclass(TileEntity.class));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                GTNeverReset.LOG.debug("Skipping unsupported StructureLib anchor {}", type, e);
            }
        }
    }

    private ProjectorControllers() {}

    private static void index(Class<? extends TileEntity> type) throws ReflectiveOperationException {
        TileEntity probe = type.getDeclaredConstructor()
            .newInstance();
        if (type.getName()
            .startsWith("mods.railcraft.") && !available(probe)) return;
        ProjectorSimulationWorld scene = new ProjectorSimulationWorld();
        probe.setWorldObj(scene);
        probe.yCoord = scene.controllerHeight;
        IMultiblockInfoContainer<TileEntity> info = IMultiblockInfoContainer.get(type);
        info.construct(new ItemStack(StructureLibAPI.getDefaultHologramItem()), false, probe, ExtendedFacing.DEFAULT);
        if (!type.isInstance(scene.getTileEntity(0, scene.controllerHeight, 0))) return;
        Block anchor = scene.getBlock(0, scene.controllerHeight, 0);
        int meta = scene.getBlockMetadata(0, scene.controllerHeight, 0);
        Item item = Item.getItemFromBlock(anchor);
        if (!(item instanceof ItemBlock)) return;
        ItemStack stack = new ItemStack(
            item,
            1,
            ProjectorStructure.damageOf(scene, anchor, meta, 0, scene.controllerHeight, 0));
        String key = ProjectorPlan.blockKey(stack);
        // Numeric block ids depend on the world. Persist a stable identifier in the existing plan field instead.
        int id = EXTERNAL | (key.hashCode() & (EXTERNAL - 1));
        if (COLLISIONS.contains(id)) return;
        if (ITEMS.containsKey(id)) {
            COLLISIONS.add(id);
            ITEMS.remove(id);
            GTNeverReset.LOG.warn("Ambiguous StructureLib projector anchor {}. Both definitions are disabled.", key);
            return;
        }
        ITEMS.put(id, stack);
        TILES.put(type, id);
        NAMES.put(key, id);
        if (type.getName()
            .equals("vazkii.botania.common.block.tile.TileEnchanter")) {
            enchantingCore = id;
            hint = GameRegistry.findBlock("Botania", "flower_structurelib");
            plainFlower = GameRegistry.findBlock("Botania", "flower");
            luminousFlower = GameRegistry.findBlock("Botania", "shinyFlower");
            functional = GameRegistry.findBlock("Botania", "specialFlower");
            if (plainFlower == null || hint == null) return;
            var palette = new java.util.ArrayList<ItemStack>();
            for (int dye = 0; dye < 16; dye++) {
                palette.add(new ItemStack(plainFlower, 1, dye));
                if (luminousFlower != null) palette.add(new ItemStack(luminousFlower, 1, dye));
            }
            flowerPalette = ProjectorStructure.Choice.of(palette.get(0), palette, false, null, new int[0]);
        }
    }

    private static boolean available(TileEntity machine) throws ReflectiveOperationException {
        Object kind = machine.getClass()
            .getMethod("getMachineType")
            .invoke(machine);
        return kind != null && Boolean.TRUE.equals(
            kind.getClass()
                .getMethod("isAvaliable")
                .invoke(kind));
    }

    static void append(IntArrayList ids) {
        ITEMS.keySet()
            .stream()
            .sorted()
            .forEach(id -> ids.add(id.intValue()));
    }

    static boolean known(int id) {
        return ITEMS.containsKey(id);
    }

    static ItemStack stack(int id) {
        ItemStack value = ITEMS.get(id);
        return value == null ? null : value.copy();
    }

    static int match(ItemStack stack) {
        int id = NAMES.getOrDefault(ProjectorPlan.blockKey(stack), 0);
        return known(id) ? id : 0;
    }

    static int match(TileEntity tile) {
        int id = TILES.getOrDefault(tile.getClass(), 0);
        return known(id) ? id : 0;
    }

    static void normalize(ProjectorSimulationWorld world, TileEntity anchor) {
        if (match(anchor) != enchantingCore) return;
        // The player activates the lapis core after assembly. Never give out the generated controller.
        if (hint != null && plainFlower != null) {
            for (long pos : world.positions.toLongArray()) {
                int x = ProjectorPlan.unpackA(pos), y = ProjectorPlan.unpackB(pos), z = ProjectorPlan.unpackC(pos);
                if (world.getBlock(x, y, z) == hint) world.setBlock(x, y, z, plainFlower, 0, 2);
            }
        }
        world.setBlock(0, world.controllerHeight, 0, Blocks.lapis_block, 0, 2);
    }

    static ProjectorStructure.Choice flowers(int id, Block marker) {
        return id == enchantingCore && marker == hint ? flowerPalette : null;
    }

    static boolean installed(int id, World world, int x, int y, int z, Block expected, Block actual, boolean remove) {
        if (id != enchantingCore) return false;
        if (expected == Blocks.lapis_block) {
            TileEntity core = world.getTileEntity(x, y, z);
            return core != null && match(core) == id;
        }
        if (expected != plainFlower && expected != luminousFlower) return false;
        return actual == plainFlower || actual == luminousFlower || !remove && actual == functional;
    }
}
