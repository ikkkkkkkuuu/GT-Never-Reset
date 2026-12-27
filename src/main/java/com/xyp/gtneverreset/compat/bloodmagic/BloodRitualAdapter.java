package com.xyp.gtneverreset.compat.bloodmagic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.xyp.gtneverreset.GTNeverReset;

import WayofTime.alchemicalWizardry.ModBlocks;
import WayofTime.alchemicalWizardry.api.rituals.RitualComponent;
import WayofTime.alchemicalWizardry.api.rituals.Rituals;
import WayofTime.alchemicalWizardry.common.tileEntity.TEMasterStone;

public final class BloodRitualAdapter {

    private static final int NORTH = 1, WEST = 4;
    // Keep synchronous controller lookups bounded for third-party ritual definitions.
    private static final int MAX_STONES = 4096, MAX_RADIUS = 255;

    private BloodRitualAdapter() {}

    public static Block master() {
        return ModBlocks.blockMasterStone;
    }

    public static Block stone() {
        return ModBlocks.ritualStone;
    }

    public static String stoneName(int meta) {
        String element = switch (meta) {
            case RitualComponent.WATER -> "water";
            case RitualComponent.FIRE -> "fire";
            case RitualComponent.EARTH -> "earth";
            case RitualComponent.AIR -> "air";
            case RitualComponent.DUSK -> "dusk";
            case RitualComponent.DAWN -> "dawn";
            default -> "blank";
        };
        String label = StatCollector.translateToLocal("tooltip.ritualdiviner." + element + "stones")
            .trim();
        return label.endsWith(":") || label.endsWith("：") ? label.substring(0, label.length() - 1) : label;
    }

    public static List<Ritual> rituals() {
        return Catalog.RITUALS;
    }

    public static Match identify(TileEntity tile) {
        if (!(tile instanceof TEMasterStone) || tile.isInvalid()) return null;
        World world = tile.getWorldObj();
        int x = tile.xCoord, y = tile.yCoord, z = tile.zCoord;
        if (world == null || !world.blockExists(x, y, z)
            || world.getBlock(x, y, z) != master()
            || world.getTileEntity(x, y, z) != tile) return null;
        Match result = null;
        for (Layout layout : Catalog.LAYOUTS) {
            if (!layout.matches(world, x, y, z)) continue;
            if (result != null) return null;
            result = new Match(layout.ritual.key, layout.direction);
        }
        return result;
    }

    private static List<Layout> loadLayouts() {
        List<Layout> layouts = new ArrayList<>();
        for (String key : new LinkedHashSet<>(Rituals.keyList)) {
            if (key == null || key.isBlank() || key.length() > 128) continue;
            try {
                List<RitualComponent> components = Rituals.getRitualList(key);
                if (!valid(components)) continue;
                // A symmetric ritual can have the same physical layout in several directions.
                Set<Set<Stone>> seen = new HashSet<>();
                for (int direction = NORTH; direction <= WEST; direction++) {
                    Set<Stone> stones = new LinkedHashSet<>();
                    for (RitualComponent c : components) {
                        stones.add(new Stone(c.x(direction), c.y(), c.z(direction), c.stoneType()));
                    }
                    if (seen.add(stones)) layouts.add(new Layout(new Ritual(key, List.copyOf(stones)), direction));
                }
            } catch (RuntimeException | LinkageError e) {
                GTNeverReset.LOG.warn("Skipping unsupported Blood Magic ritual {}", key, e);
            }
        }
        return List.copyOf(layouts);
    }

    private static boolean valid(List<RitualComponent> components) {
        if (components == null || components.isEmpty() || components.size() > MAX_STONES) return false;
        Set<Position> occupied = new HashSet<>();
        occupied.add(new Position(0, 0, 0));
        int bottom = 0, top = 0;
        for (RitualComponent c : components) {
            if (c == null || c.stoneType() < RitualComponent.BLANK
                || c.stoneType() > RitualComponent.DAWN
                || c.x() < -MAX_RADIUS
                || c.x() > MAX_RADIUS
                || c.z() < -MAX_RADIUS
                || c.z() > MAX_RADIUS
                || !occupied.add(new Position(c.x(), c.y(), c.z()))) return false;
            bottom = Math.min(bottom, c.y());
            top = Math.max(top, c.y());
            if ((long) top - bottom >= 256) return false;
        }
        return true;
    }

    public record Ritual(String key, List<Stone> stones) {

        public String identifier() {
            return "AWWayofTime:ritual:" + key;
        }

        public boolean formsFacingNorth(World world, int x, int y, int z) {
            return world.getTileEntity(x, y, z) instanceof TEMasterStone
                && Rituals.checkDirectionOfRitualValid(world, x, y, z, key, NORTH);
        }

        public String name() {
            String translation = "ritual." + key + ".name";
            if (StatCollector.canTranslate(translation)) return StatCollector.translateToLocal(translation);
            String fallback = Rituals.getNameOfRitual(key);
            return fallback == null || fallback.isBlank() ? key : fallback;
        }

        public int maxRune() {
            return stones.stream()
                .mapToInt(Stone::meta)
                .max()
                .orElse(RitualComponent.BLANK);
        }
    }

    public record Stone(int x, int y, int z, int meta) {}

    public record Match(String key, int direction) {}

    private record Position(int x, int y, int z) {}

    private record Layout(Ritual ritual, int direction) {

        boolean matches(World world, int x, int y, int z) {
            for (Stone rune : ritual.stones) {
                int dx = x + rune.x, dy = y + rune.y, dz = z + rune.z;
                if (!world.blockExists(dx, dy, dz) || world.getBlock(dx, dy, dz) != stone()
                    || world.getBlockMetadata(dx, dy, dz) != rune.meta) return false;
            }
            return true;
        }
    }

    // Read the registry after Blood Magic and its addons have registered and disabled rituals.
    private static final class Catalog {

        static final List<Layout> LAYOUTS = loadLayouts();
        static final List<Ritual> RITUALS = LAYOUTS.stream()
            .filter(layout -> layout.direction == NORTH)
            .map(Layout::ritual)
            .toList();
    }
}
