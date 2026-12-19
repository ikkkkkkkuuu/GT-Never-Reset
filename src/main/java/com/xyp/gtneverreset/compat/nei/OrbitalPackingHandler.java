package com.xyp.gtneverreset.compat.nei;

import java.awt.Point;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Mouse;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.gui.recipe.OrbitalPackingFrontend;
import com.xyp.gtneverreset.common.gui.recipe.OrbitalPackingFrontend.Slider;
import com.xyp.gtneverreset.common.machine.orbital.MachinePackage;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import codechicken.nei.PositionedStack;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.IUsageHandler;
import codechicken.nei.recipe.TemplateRecipeHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.tileentity.RecipeMapWorkable;
import gregtech.api.recipe.RecipeMap;

@SideOnly(Side.CLIENT)
public final class OrbitalPackingHandler extends TemplateRecipeHandler {

    public static final String ID = GTNeverReset.MODID + ".orbital_packing";
    private static List<Entry> catalogue;
    private int dragging = -1;
    private int slider;
    private String draggedChannel;

    @Override
    public String getHandlerId() {
        return ID;
    }

    @Override
    public String getOverlayIdentifier() {
        return ID;
    }

    @Override
    public String getRecipeName() {
        // #tr gtnr.nei.orbital.title
        // # Orbital Ring · Structure Packing
        // # zh_CN 星环阵列 · 机器结构封装
        return StatCollector.translateToLocal("gtnr.nei.orbital.title");
    }

    @Override
    public String getGuiTexture() {
        return "gregtech:textures/gui/background/singleblock_default.png";
    }

    @Override
    public TemplateRecipeHandler newInstance() {
        return new OrbitalPackingHandler();
    }

    @Override
    public boolean hasOverlay(GuiContainer gui, Container container, int recipe) {
        return false;
    }

    @Override
    public void loadCraftingRecipes(String outputId, Object... results) {
        if (ID.equals(outputId) || "all".equals(outputId)) loadCatalogue();
        else super.loadCraftingRecipes(outputId, results);
    }

    @Override
    public void loadCraftingRecipes(ItemStack result) {
        if (MachinePackage.sealed(result)) loadModule(result, false);
    }

    @Override
    public IUsageHandler getUsageAndCatalystHandler(String inputId, Object... ingredients) {
        // The ring opens the same catalogue with or without NEI catalyst lookup enabled.
        return getUsageHandler(inputId, ingredients);
    }

    @Override
    public void loadUsageRecipes(ItemStack input) {
        if (input == null) return;
        if (MachinePackage.sealed(input)) {
            loadModule(input, true);
        } else if (MachinePackage.module(input)) {
            loadCatalogue();
        } else if (input.getItem() == Item.getItemFromBlock(GregTechAPI.sBlockMachines)) {
            if (input.getItemDamage() == GTNRMachineID.OrbitalRing.id) {
                loadCatalogue();
                return;
            }
            ItemStack controller = input.copy();
            controller.stackSize = 1;
            MachinePackage design = MachinePackage.inspect(controller, 1);
            if (design != null) arecipes.add(new PackingRecipe(controller, design, null, false));
        }
    }

    private void loadModule(ItemStack module, boolean unpack) {
        var controller = MachinePackage.controller(module);
        if (controller == null || MachinePackage.quantity(module) < 1) return;
        var design = MachinePackage.inspect(module, 1);
        if (design == null && MachinePackage.displayOnly(module)) return;
        arecipes.add(new PackingRecipe(controller, design, module, unpack));
    }

    private void loadCatalogue() {
        for (var entry : entries()) arecipes.add(new PackingRecipe(entry.controller(), entry.design(), null, false));
    }

    static synchronized void invalidateCatalogue() {
        catalogue = null;
    }

    // Discover once per client registry, only when someone actually opens the complete list.
    private static synchronized List<Entry> entries() {
        if (catalogue != null) return catalogue;
        List<Entry> entries = new ArrayList<>();
        for (var candidate : GregTechAPI.METATILEENTITIES) {
            if (!(candidate instanceof RecipeMapWorkable)) continue;
            try {
                ItemStack controller = candidate.getStackForm(1);
                MachinePackage design = MachinePackage.inspect(controller, 1);
                if (design != null) entries.add(new Entry(controller, design));
            } catch (RuntimeException | LinkageError failure) {
                GTNeverReset.LOG.debug(
                    "cannot read orbital NEI candidate {}",
                    candidate.getClass()
                        .getName(),
                    failure);
            }
        }
        catalogue = List.copyOf(entries);
        return catalogue;
    }

    @Override
    public List<String> getSearchText(int recipe) {
        PackingRecipe page = page(recipe);
        List<String> terms = new ArrayList<>();
        terms.add(page.controller.getDisplayName());
        for (var map : page.maps()) terms.add(OrbitalPackingFrontend.mapName(map));
        return terms;
    }

    @Override
    public int getRecipeHeight(int recipe) {
        return page(recipe).height();
    }

    @Override
    public void drawBackground(int recipe) {
        PackingRecipe page = page(recipe);
        OrbitalPackingFrontend.draw(
            page.controller,
            page.sliders,
            page.amounts,
            page.blocks,
            page.maps(),
            page.unpack,
            page.saved(),
            page.pool);
    }

    @Override
    public void drawForeground(int recipe) {}

    @Override
    public boolean mouseClicked(GuiRecipe<?> gui, int button, int recipe) {
        Point mouse = gui.getRecipeMousePosition(recipe);
        PackingRecipe page = page(recipe);
        int row = OrbitalPackingFrontend.sliderAt(mouse, page.sliders.size());
        if (row < 0) return false;
        var control = page.sliders.get(row);
        if (control.locked()) return false;
        if (button == 1 && control.channel() != null) {
            dragging = -1;
            page.change(gui, row, 0);
            return true;
        }
        if (button != 0) return false;
        dragging = recipe;
        slider = row;
        draggedChannel = control.channel();
        page.change(gui, row, control.drag(mouse.x));
        return true;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (dragging < 0) return;
        if (!(Minecraft.getMinecraft().currentScreen instanceof GuiRecipe<?>gui) || gui.getHandler() != this
            || !gui.getRecipeIndices()
                .contains(dragging)) {
            dragging = -1;
            return;
        }
        if (!Mouse.isButtonDown(0)) {
            dragging = -1;
            return;
        }
        PackingRecipe page = page(dragging);
        // A changed structure can expose a different set of channels while dragging.
        if (slider >= page.sliders.size() || !Objects.equals(
            draggedChannel,
            page.sliders.get(slider)
                .channel())) {
            dragging = -1;
            return;
        }
        page.change(
            gui,
            slider,
            page.sliders.get(slider)
                .drag(gui.getRecipeMousePosition(dragging).x));
    }

    @Override
    public boolean mouseScrolled(GuiRecipe<?> gui, int scroll, int recipe) {
        if (scroll == 0) return false;
        Point mouse = gui.getRecipeMousePosition(recipe);
        PackingRecipe page = page(recipe);
        if (page.overPools(mouse)) {
            page.pool = Math.floorMod(
                page.pool - Integer.signum(scroll),
                page.maps()
                    .size());
            return true;
        }
        int row = OrbitalPackingFrontend.sliderAt(mouse, page.sliders.size());
        if (row < 0 || page.sliders.get(row)
            .locked()) return false;
        page.change(
            gui,
            row,
            page.sliders.get(row)
                .scroll(scroll));
        return true;
    }

    @Override
    public List<String> handleTooltip(GuiRecipe<?> gui, List<String> tip, int recipe) {
        var page = page(recipe);
        Point mouse = gui.getRecipeMousePosition(recipe);
        if (page.overPools(mouse)) {
            // #tr gtnr.nei.orbital.maps
            // # Supported recipe maps · scroll to cycle
            // # zh_CN 支持的配方池 · 滚轮切换
            tip.add(StatCollector.translateToLocal("gtnr.nei.orbital.maps"));
            for (var map : page.maps()) tip.add(OrbitalPackingFrontend.mapName(map));
        } else {
            int row = OrbitalPackingFrontend.sliderAt(mouse, page.sliders.size());
            if (row < 0) return tip;
            var control = page.sliders.get(row);
            tip.add(control.caption());
            if (control.locked()) {
                // #tr gtnr.nei.orbital.fixed
                // # Fixed
                // # zh_CN 不可调整
                tip.add(StatCollector.translateToLocal("gtnr.nei.orbital.fixed"));
            } else {
                // #tr gtnr.nei.orbital.adjust
                // # Drag or scroll to adjust (%s–%s)
                // # zh_CN 拖动或滚轮调整（%s–%s）
                tip.add(
                    StatCollector.translateToLocalFormatted("gtnr.nei.orbital.adjust", control.min(), control.max()));
                if (control.channel() != null) {
                    // #tr gtnr.nei.orbital.reset_channel
                    // # Right-click to unset and follow the structure tier
                    // # zh_CN 右键清除设置，恢复跟随结构档位
                    tip.add(StatCollector.translateToLocal("gtnr.nei.orbital.reset_channel"));
                }
            }
        }
        return tip;
    }

    private PackingRecipe page(int recipe) {
        return (PackingRecipe) arecipes.get(recipe);
    }

    private record Entry(ItemStack controller, MachinePackage design) {}

    /** NEI normally abbreviates e.g. 18,406 to 18k. The frontend draws the exact amount beside this slot. */
    private static final class MaterialStack extends PositionedStack {

        private MaterialStack(ItemStack stack, int index, int channels) {
            super(stack, OrbitalPackingFrontend.materialX(index), OrbitalPackingFrontend.materialY(index, channels));
        }

        @Override
        public void draw(int mouseX, int mouseY) {
            GuiContainerManager.drawItem(relx, rely, item, false, "");
        }
    }

    private final class PackingRecipe extends CachedRecipe {

        private final ItemStack controller;
        private final ItemStack original;
        private final boolean unpack;
        private MachinePackage design;
        private int setting;
        private int pool;
        private List<PositionedStack> inputs, others;
        private PositionedStack result;
        private long blocks;
        private List<String> amounts;
        private List<Slider> sliders;

        PackingRecipe(ItemStack machine, MachinePackage design, ItemStack module, boolean unpack) {
            controller = machine.copy();
            original = module == null || MachinePackage.displayOnly(module) ? null : module.copy();
            this.design = design;
            this.unpack = unpack;
            setting = module == null ? design.setting() : MachinePackage.size(module);
            controller.stackSize = module == null ? 1 : MachinePackage.quantity(module);
            update();
        }

        boolean saved() {
            return original != null;
        }

        List<RecipeMap<?>> maps() {
            return design == null ? List.of() : design.maps();
        }

        void change(GuiRecipe<?> gui, int row, int target) {
            Slider control = sliders.get(row);
            if (control.locked() || control.value() == target) return;
            int previous = height();
            if (row == 1) {
                controller.stackSize = target;
            } else {
                var channels = new LinkedHashMap<>(design.channelValues());
                if (control.channel() != null) {
                    if (target == 0) channels.remove(control.channel());
                    else channels.put(control.channel(), target);
                }
                MachinePackage next = MachinePackage.inspect(controller, row == 0 ? target : setting, channels);
                if (next == null) return;
                design = next;
                setting = next.setting();
                pool = 0;
            }
            update();
            // A full refresh drops NEI's current search. NEI also re-reads changed groups on its next cycle.
            if (previous != height() && gui.getFilteredRecipes()
                .size() == numRecipes()) gui.forceRefreshPage();
        }

        int height() {
            return OrbitalPackingFrontend.height(amounts.size(), sliders.size() - 2);
        }

        boolean overPools(Point mouse) {
            int top = height() - 38;
            return !maps().isEmpty() && mouse.x >= 6 && mouse.x < 160 && mouse.y >= top && mouse.y < top + 16;
        }

        void update() {
            sliders = OrbitalPackingFrontend.sliders(design, controller, setting, saved() || unpack);
            int count = controller.stackSize;
            var bill = saved() ? MachinePackage.contents(original) : design.missing(null);
            ItemStack packed = saved() ? original.copy() : design.preview(count);
            ItemStack blank = new ItemStack(ItemLoader.sealedMachine);
            int y = OrbitalPackingFrontend.SLOT_Y;
            var parts = new ArrayList<PositionedStack>();
            var carrier = new PositionedStack(unpack ? packed : blank, OrbitalPackingFrontend.MODULE_X, y);
            if (!unpack) parts.add(carrier);
            parts.add(new PositionedStack(controller.copy(), OrbitalPackingFrontend.MACHINE_X, y));
            blocks = 0;
            amounts = new ArrayList<>(bill.size());
            for (int i = 0; i < bill.size(); i++) {
                ItemStack block = bill.get(i);
                long amount = (long) block.stackSize * count;
                blocks += amount;
                block.stackSize = (int) Math.min(Integer.MAX_VALUE, amount);
                amounts.add(String.valueOf(amount));
                var slot = new MaterialStack(block, i, sliders.size() - 2);
                // #tr gtnr.nei.orbital.amount
                // # Total needed: %s
                // # zh_CN 总计需求：%s 个
                slot.setTooltip(
                    List.of(
                        StatCollector
                            .translateToLocalFormatted("gtnr.nei.orbital.amount", String.format("%,d", amount))));
                parts.add(slot);
            }
            // Update existing slots in place while the pointer is over a slider, even if NEI has paused cycling.
            if (inputs != null && inputs.size() == parts.size()) {
                for (int i = 0; i < parts.size(); i++) replace(inputs.get(i), parts.get(i));
            } else inputs = unpack ? List.of(carrier) : parts;
            others = unpack ? parts : List.of();
            var output = new PositionedStack(unpack ? blank : packed, OrbitalPackingFrontend.RESULT_X, y);
            if (result == null) result = output;
            else replace(result, output);
        }

        private void replace(PositionedStack old, PositionedStack next) {
            old.relx = next.relx;
            old.rely = next.rely;
            old.item = next.item;
            old.items = next.items;
            old.setTooltip(next.getTooltip());
        }

        @Override
        public List<PositionedStack> getIngredients() {
            return inputs;
        }

        @Override
        public List<PositionedStack> getOtherStacks() {
            return others;
        }

        @Override
        public PositionedStack getResult() {
            return result;
        }
    }
}
