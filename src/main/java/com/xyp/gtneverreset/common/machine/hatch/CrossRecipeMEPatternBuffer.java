package com.xyp.gtneverreset.common.machine.hatch;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.api.me.RecipeMapPatternInventory;
import com.xyp.gtneverreset.common.gui.modularui.hatch.CrossRecipeMEPatternBufferGui;
import com.xyp.gtneverreset.common.me.PatternMEOutput;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;

import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.common.tileentities.machines.IDualInputHatch;

/** Isolated pattern buffers that select one of the receiving controller's native recipe modes. */
@IMetaTileEntity.SkipGenerateDescription
public final class CrossRecipeMEPatternBuffer extends CircuitMEPatternBuffer {

    private static final String TERMINAL_RECIPE_MAP = "gtnrTerminalRecipeMap";
    private static final Comparator<MetaTileEntity> POSITION_ORDER = Comparator
        .comparingInt(
            (MetaTileEntity machine) -> machine.getBaseMetaTileEntity()
                .getWorld().provider.dimensionId)
        .thenComparingInt(
            machine -> machine.getBaseMetaTileEntity()
                .getXCoord())
        .thenComparingInt(
            machine -> machine.getBaseMetaTileEntity()
                .getYCoord())
        .thenComparingInt(
            machine -> machine.getBaseMetaTileEntity()
                .getZCoord());
    private String terminalRecipeMap = "";

    public CrossRecipeMEPatternBuffer(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private CrossRecipeMEPatternBuffer(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new CrossRecipeMEPatternBuffer(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    protected PatternSlot<SuperMTEHatchCraftingInputME> createPatternSlot(ItemStack pattern, NBTTagCompound saved) {
        return new RecipeMapSlot(pattern, saved, this);
    }

    @Override
    protected int patternTypesPerChannel() {
        return 128;
    }

    public List<String> getControllerRecipeMaps() {
        return getConnectedControllers().stream()
            .flatMap(
                controller -> controller.getAvailableRecipeMaps()
                    .stream())
            .filter(Objects::nonNull)
            .map(map -> map.unlocalizedName)
            .distinct()
            .toList();
    }

    public List<MTEMultiBlockBase> getConnectedControllers() {
        var controllers = new LinkedHashSet<MTEMultiBlockBase>();
        for (var watcher : watchers) {
            if (watcher instanceof MTEMultiBlockBase controller && controller.isValid()
                && controller.mDualInputHatches.contains(this)) {
                controllers.add(controller);
            }
        }
        for (var proxy : getProxyHatches()) {
            if (proxy instanceof CrossRecipeMEPatternMirror mirror && mirror.isValid() && mirror.getMaster() == this)
                controllers.addAll(mirror.getConnectedControllers());
        }
        return List.copyOf(controllers);
    }

    public String getTerminalRecipeMap() {
        List<String> maps = getControllerRecipeMaps();
        if (maps.contains(terminalRecipeMap)) return terminalRecipeMap;
        String currentCategory = super.getRecipeMapNameKey();
        for (String name : maps) {
            RecipeMap<?> map = PatternRecipeMap.resolve(name);
            if (map != null && Objects.equals(currentCategory, map.getDefaultRecipeCategory().unlocalizedName))
                return name;
        }
        return maps.isEmpty() ? "" : maps.get(0);
    }

    /** The saved assignment, or an empty string when the chamber still uses its default name. */
    public String getAssignedTerminalRecipeMap() {
        return terminalRecipeMap;
    }

    public void setTerminalRecipeMap(String name) {
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide()
            || !getControllerRecipeMaps().contains(name)) return;
        terminalRecipeMap = name;
        setCustomName(null);
        getBaseMetaTileEntity().markDirty();
    }

    /** Names each distinct ME provider once, even when several attached mirrors share it. */
    public int autoAssignRecipeMapNames() {
        if (!isValid() || !getBaseMetaTileEntity().isServerSide()) return 0;
        var assigned = new HashSet<CrossRecipeMEPatternBuffer>();
        for (var controller : getConnectedControllers().stream()
            .sorted(POSITION_ORDER)
            .toList()) {
            List<String> maps = controller.getAvailableRecipeMaps()
                .stream()
                .filter(Objects::nonNull)
                .map(map -> map.unlocalizedName)
                .distinct()
                .toList();
            if (maps.isEmpty()) continue;
            List<CrossRecipeMEPatternBuffer> targets = controller.mDualInputHatches.stream()
                .map(CrossRecipeMEPatternBuffer::namingTarget)
                .filter(Objects::nonNull)
                .filter(
                    target -> target.isValid() && target.getConnectedControllers()
                        .contains(controller))
                .distinct()
                .sorted(POSITION_ORDER)
                .toList();
            int[] usage = new int[maps.size()];
            for (var target : targets) {
                int index = maps.indexOf(target.getTerminalRecipeMap());
                if (assigned.contains(target) && index >= 0) usage[index]++;
            }
            for (var target : targets) {
                if (!assigned.add(target)) continue;
                int next = 0;
                for (int index = 1; index < usage.length; index++) {
                    if (usage[index] < usage[next]) next = index;
                }
                target.setTerminalRecipeMap(maps.get(next));
                usage[next]++;
            }
        }
        return assigned.size();
    }

    private static CrossRecipeMEPatternBuffer namingTarget(IDualInputHatch input) {
        if (input instanceof CrossRecipeMEPatternBuffer buffer) return buffer;
        if (input instanceof CrossRecipeMEPatternMirror mirror && mirror.isValid()
            && mirror.getMaster() instanceof CrossRecipeMEPatternBuffer buffer) return buffer;
        return null;
    }

    @Override
    protected String getRecipeMapNameKey() {
        RecipeMap<?> selected = PatternRecipeMap.resolve(getTerminalRecipeMap());
        return selected == null ? super.getRecipeMapNameKey() : selected.getDefaultRecipeCategory().unlocalizedName;
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager syncManager, UISettings uiSettings) {
        return new CrossRecipeMEPatternBufferGui(this).build(data, syncManager, uiSettings);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        if (!terminalRecipeMap.isEmpty()) tag.setString(TERMINAL_RECIPE_MAP, terminalRecipeMap);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        terminalRecipeMap = tag.getString(TERMINAL_RECIPE_MAP);
    }

    @Override
    public String[] getDescription() {
        // #tr gtnr.tooltip.gtneverreset.cross_recipe_buffer.inherits
        // # All {\\AQUA}Circuit Pattern Input Buffer{\\RESET} features (%s slots, shared supply, 1 ME channel)
        // # zh_CN 具备{\\AQUA}电路样板输入总成{\\RESET}的全部功能（%s个样板槽、独立电路/模具、共享供料与超大缓存，消耗1个ME频道）
        String inherits = StatCollector
            .translateToLocalFormatted("gtnr.tooltip.gtneverreset.cross_recipe_buffer.inherits", getPatternCount());
        // #tr gtnr.tooltip.gtneverreset.cross_recipe_buffer.capacity
        // # Per pattern: up to {\\GOLD}%s item types + %s fluid types{\\RESET}
        // # zh_CN 单张样板最多缓存{\\GOLD}%s 种物品和 %s 种流体{\\RESET}
        String capacity = StatCollector.translateToLocalFormatted(
            "gtnr.tooltip.gtneverreset.cross_recipe_buffer.capacity",
            patternTypesPerChannel(),
            patternTypesPerChannel());
        // #tr gtnr.tooltip.gtneverreset.cross_recipe_buffer.routing
        // # {\\GOLD}Cross-recipe routing{\\RESET}: switches the controller to the NEI-saved recipe mode
        // # zh_CN {\\GOLD}跨模式自动切换{\\RESET}：按NEI编码记录的配方类型自动切换控制器模式
        String routing = StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.cross_recipe_buffer.routing");
        // #tr gtnr.tooltip.gtneverreset.cross_recipe_buffer.support
        // # Only uses modes supported by the controller; standard machine requirements still apply
        // # zh_CN 仅切换至控制器支持的模式，原有机器运行条件不变
        String support = StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.cross_recipe_buffer.support");
        // #tr gtnr.tooltip.gtneverreset.cross_recipe_buffer.fallback
        // # Patterns without a saved type use the current mode; unsupported types keep their buffered inputs
        // # zh_CN 未记录类型的样板沿用当前模式；不支持的类型会保留缓存不消耗
        String fallback = StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.cross_recipe_buffer.fallback");
        // #tr gtnr.tooltip.cross_recipe_buffer.mirror
        // # Link Super Cross-Recipe Pattern Input Mirror (ME) via Data Stick (left-click master, right-click mirror).
        // # zh_CN 可使用闪存连接超级跨配方类型样板输入镜像 (ME)（左键主仓，再右键镜像）。
        String mirror = StatCollector.translateToLocal("gtnr.tooltip.cross_recipe_buffer.mirror");
        return new String[] { getMachineTypeDescription(), getRoleDescription(), getTierDescription(), inherits,
            capacity, routing, support, fallback, PatternMEOutput.getDescriptionLine(), getWireCutterDescription(),
            mirror };
    }

    private static final class RecipeMapSlot extends CircuitSlot implements RecipeMapPatternInventory {

        private RecipeMapSlot(ItemStack pattern, NBTTagCompound saved, CrossRecipeMEPatternBuffer parent) {
            super(pattern, saved, parent);
        }

        @Override
        public String getRecipeMapName() {
            var details = getPatternDetails();
            return details == null ? null : PatternRecipeMap.name(details.getPattern());
        }
    }
}
