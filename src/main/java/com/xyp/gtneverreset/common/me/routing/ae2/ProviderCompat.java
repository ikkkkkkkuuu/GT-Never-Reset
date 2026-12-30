package com.xyp.gtneverreset.common.me.routing.ae2;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.me.routing.machine.Worlds;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;

import appeng.api.networking.IGridNode;
import appeng.api.storage.data.IAEStackType;
import appeng.api.util.DimensionalCoord;
import appeng.api.util.IInterfaceViewable;
import appeng.helpers.ICustomNameObject;
import appeng.me.GridAccessException;
import appeng.parts.p2p.PartP2PInterface;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;

/** AE2's pattern inventory, attachment and capabilities as seen by the routing UI. */
public final class ProviderCompat {

    private ProviderCompat() {}

    public static String rawName(IInterfaceViewable view) {
        String name = view.getRawName();
        return name == null ? "" : name;
    }

    public static IChatComponent nameSuffix(IInterfaceViewable view) {
        return view.getNameSuffix();
    }

    public static ItemStack icon(IInterfaceViewable view) {
        ItemStack icon = view.getDisplayRep();
        return icon == null ? view.getSelfRep() : icon;
    }

    public static int numSlots(IInterfaceViewable view) {
        return view.numSlots();
    }

    public static boolean isCraftingProvider(IInterfaceViewable view) {
        return view.isCraftingPatternProvider();
    }

    public static ChatComponentTranslation packagedCoreProblem(ItemStack core, PackagedRecipeType type) {
        if (PackagedCoreRegistry.get(core) != null && (type == null || type.accepts(core))) return null;
        if (type == PackagedRecipeType.ARCANE_WORKBENCH) {
            // #tr gtnr.terminal.routing.arcane_core
            // # Install an Arcane Workbench Packaged Core in this provider before uploading the pattern.
            // # zh_CN 请先在此供应器中安装奥术工作台封包核心，再上传样板。
            return new ChatComponentTranslation("gtnr.terminal.routing.arcane_core");
        }
        if (type == PackagedRecipeType.ASSEMBLY_LINE) {
            // #tr gtnr.terminal.routing.assembly_core
            // # Install an Assembly Line or Advanced Assembly Line Packaged Core before uploading the pattern.
            // # zh_CN 请先在此供应器中安装装配线封包核心或进阶装配线封包核心，再上传样板。
            return new ChatComponentTranslation("gtnr.terminal.routing.assembly_core");
        }
        if (type != null && type.primaryCore()
            .hasBeenSet()) {
            // #tr gtnr.terminal.routing.required_core
            // # Install %s in this provider before uploading the pattern.
            // # zh_CN 请先在此供应器中安装%s，再上传样板。
            return new ChatComponentTranslation(
                "gtnr.terminal.routing.required_core",
                new ChatComponentTranslation(
                    type.primaryCore()
                        .getItem()
                        .getUnlocalizedName() + ".name"));
        }
        // #tr gtnr.terminal.routing.no_core
        // # Install the appropriate packaged core in this provider before uploading the pattern.
        // # zh_CN 请先在此供应器中安装对应的封包核心，再上传样板。
        return new ChatComponentTranslation("gtnr.terminal.routing.no_core");
    }

    public static boolean isCustomNamed(IInterfaceViewable view) {
        if (view instanceof ICustomNameObject named) return named.hasCustomName();
        return view.getTileEntity() instanceof ICustomNameObject named && named.hasCustomName();
    }

    /** A P2P interface output exposes the input's inventory. List the input once at its own position. */
    public static IInterfaceViewable p2pInputOf(IInterfaceViewable view) {
        try {
            if (view instanceof PartP2PInterface tunnel && tunnel.isOutput()) {
                PartP2PInterface input = tunnel.getInput();
                if (input != null) return input;
            }
        } catch (RuntimeException | LinkageError ignored) {
            // A detached output may no longer have a readable tunnel cache.
        }
        return view;
    }

    public static List<IInterfaceViewable> p2pOutputsOf(IInterfaceViewable view) {
        if (!(view instanceof PartP2PInterface tunnel) || tunnel.isOutput() || tunnel.getFrequency() == 0)
            return List.of();
        try {
            List<IInterfaceViewable> outputs = new ArrayList<>();
            for (PartP2PInterface output : tunnel.getOutputs()) {
                if (output != null && isLoaded(output)) outputs.add(output);
            }
            return outputs;
        } catch (GridAccessException ignored) {
            return List.of();
        }
    }

    public static boolean isUnlinkedP2P(IInterfaceViewable view) {
        return view instanceof PartP2PInterface tunnel
            && (tunnel.getFrequency() == 0 || tunnel.isOutput() || p2pOutputsOf(tunnel).isEmpty());
    }

    public static IGridNode node(IInterfaceViewable view) {
        IGridNode node = view.getGridNode(ForgeDirection.UNKNOWN);
        if (node != null) return node;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            node = view.getGridNode(side);
            if (node != null) return node;
        }
        return null;
    }

    public static boolean isActive(IInterfaceViewable view, IGridNode listed) {
        IGridNode node = view == listed.getMachine() ? listed : node(view);
        return node != null && node.isActive();
    }

    public static boolean acceptsFluidInputs(IInterfaceViewable view, PatternContents contents) {
        if (!contents.hasFluidInputs()) return true;
        // The matrix handles substituted crafting ingredients itself, outside its item-only ME interface.
        return view instanceof AssemblerMatrix ? contents.usesFluidSubstitution() : acceptsFluids(view);
    }

    /** Fluid capability refers to the provider that receives the pattern, including the two GTNR hatch families. */
    public static boolean acceptsFluids(IInterfaceViewable view) {
        if (view instanceof SuperMTEHatchCraftingInputME hatch) return hatch.supportsFluids();
        if (view instanceof MTEHatchCraftingInputME hatch) return hatch.supportsFluids();
        IAEStackType<?>[] types = view.getSupportedStackTypes();
        if (types != null) for (IAEStackType<?> type : types) {
            if (type != null && type.getId() != null
                && type.getId()
                    .toLowerCase(Locale.ROOT)
                    .contains("fluid"))
                return true;
        }
        // Older AE2 Fluid Crafting dual interfaces route fluids outside the native AE2 stack type list.
        return switch (view.getClass()
            .getName()) {
            case "com.glodblock.github.common.parts.PartFluidInterface", "com.glodblock.github.common.parts.PartFluidP2PInterface", "com.glodblock.github.common.tile.TileFluidInterface" -> true;
            default -> false;
        };
    }

    /** Coordinates are used internally to identify providers. */
    public static int[] position(IInterfaceViewable view) {
        DimensionalCoord location = view.getLocation();
        return location == null ? null : new int[] { location.getDimension(), location.x, location.y, location.z };
    }

    public static boolean isLoaded(IInterfaceViewable view) {
        TileEntity tile = view.getTileEntity();
        return Worlds.isLoaded(tile);
    }
}
