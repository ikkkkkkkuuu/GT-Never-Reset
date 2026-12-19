package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlockAnyMeta;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.alignment.enumerable.Rotation;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.PrimitiveMobFarmGui;
import com.xyp.gtneverreset.common.machine.hatch.MobFarmOutputBus;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.compat.mobsinfo.MobFarmDrops;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.enums.VoidingMode;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.items.MetaGeneratedTool;
import gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchSteamBusOutput;

@IMetaTileEntity.SkipGenerateDescription
public final class PrimitiveMobFarmController extends MTEEnhancedMultiBlockBase<PrimitiveMobFarmController>
    implements ISurvivalConstructable, MultiblockTooltipSource, ICasingTextureProvider {

    // #tr gtnr.machine.primitive_mob_farm.name
    // # Primitive Mob Farm
    // # zh_CN 原始刷怪塔模拟器
    public static final String NAME_KEY = "gtnr.machine.primitive_mob_farm.name";
    public static final int WEAPON_SLOT = 0;
    public static final int CURSED_SECONDS = 1;
    private static final String MAIN = "main";
    private static final int X = 2, Y = 4, Z = 0;
    private static final int NORMAL_SECONDS = 5, XP_PER_CYCLE = 120;
    private static final String FILTER_KEY = "discardEquipment";

    private static IStructureDefinition<PrimitiveMobFarmController> createStructure() {
        int texture = Casings.PrimitiveWoodenCasing.getTextureId();
        return StructureDefinition.<PrimitiveMobFarmController>builder()
            .addShape(MAIN, transpose(MultiblockStructureLoader.load("primitive_mob_farm")))
            .addElement('C', ofBlock(Blocks.cobblestone, 0))
            .addElement('P', ofBlockAnyMeta(Blocks.planks))
            .addElement('D', ofChain(ofBlock(Blocks.dirt, 0), ofBlock(Blocks.grass, 0)))
            .addElement(
                'H',
                buildHatchAdder(PrimitiveMobFarmController.class)
                    .anyOf(OutputBus.withAdder(PrimitiveMobFarmController::addFarmOutput), OutputHatch)
                    .casingIndex(texture)
                    .hint(1)
                    .buildAndChain(
                        StructureTooltipHooks.describeAsHatch(
                            buildHatchAdder(PrimitiveMobFarmController.class).hatchClass(MobFarmOutputBus.class)
                                .adder(PrimitiveMobFarmController::addCollector)
                                .casingIndex(texture)
                                .hint(1),
                            MobFarmOutputBus.NAME_KEY),
                        ofBlock(Blocks.cobblestone, 0)))
            .build();
    }

    private boolean discardEquipment;
    private final List<MobFarmOutputBus> collectors = new ArrayList<>();

    public PrimitiveMobFarmController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private PrimitiveMobFarmController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new PrimitiveMobFarmController(mName);
    }

    @Override
    public IStructureDefinition<PrimitiveMobFarmController> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack trigger, boolean hintsOnly) {
        buildPiece(MAIN, trigger, hintsOnly, X, Y, Z);
    }

    @Override
    public int survivalConstruct(ItemStack trigger, int budget, ISurvivalBuildEnvironment environment) {
        return mMachine ? -1 : survivalBuildPiece(MAIN, trigger, X, Y, Z, budget, environment, false, true);
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        if (checkPiece(MAIN, X, Y, Z, errors)) collectTooltipStructureRequirements(errors);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        if (!StructureTooltipHooks.onCheckHatchKeys(
            this,
            1,
            StructureTooltipHooks.UNLIMITED,
            OutputBus.getDescriptionLangKey(),
            MobFarmOutputBus.NAME_KEY) && collectors.isEmpty()) {
            checkHasOutputBus(errors);
        }
    }

    @Override
    public CheckRecipeResult checkProcessing() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (!tile.isServerSide() || !ModList.MobsInfo.isModLoaded()) return CheckRecipeResultRegistry.NO_RECIPE;
        FluidStack xp = FluidRegistry.getFluidStack("xpjuice", XP_PER_CYCLE);
        if (xp == null) return CheckRecipeResultRegistry.NO_RECIPE;
        ItemStack weapon = mInventory[WEAPON_SLOT];
        int looting = isWeapon(weapon) ? EnchantmentHelper.getEnchantmentLevel(Enchantment.looting.effectId, weapon)
            : 0;
        ItemStack[] drops = MobFarmDrops.roll(tile.getWorld(), tile.getXCoord(), tile.getZCoord(), looting);
        if (drops == null) return CheckRecipeResultRegistry.NO_RECIPE;

        mOutputItems = discardEquipment ? Arrays.stream(drops)
            .filter(stack -> !isEquipmentOrEnchanted(stack))
            .toArray(ItemStack[]::new) : drops;
        mOutputFluids = new FluidStack[] { xp };
        mMaxProgresstime = 20 * (isCursedEarth(getControllerSlot()) ? CURSED_SECONDS : NORMAL_SECONDS);
        mEUt = 0;
        mEfficiency = mEfficiencyIncrease = 10000;
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private static boolean isEquipmentOrEnchanted(ItemStack stack) {
        var item = stack.getItem();
        return item instanceof ItemArmor || item instanceof ItemSword
            || item instanceof ItemBow
            || item instanceof ItemTool
            || item instanceof MetaGeneratedTool
            || item.isItemTool(stack)
            || stack.isItemEnchanted()
            || item == Items.enchanted_book;
    }

    private static boolean isWeapon(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0) return false;
        if (stack.getItem() instanceof MetaGeneratedTool tool) {
            var stats = tool.getToolStats(stack.copy());
            return stats != null && stats.isWeapon();
        }
        return Enchantment.looting.canApply(stack) || stack.getItem() instanceof ItemBow;
    }

    private static boolean isCursedEarth(ItemStack stack) {
        return stack != null && stack.stackSize > 0
            && ModList.ExtraUtilities.isModLoaded()
            && stack.getItemDamage() == 0
            && stack.getItem() == GameRegistry.findItem(ModList.ExtraUtilities.ID, "cursedearthside");
    }

    @Override
    public boolean isValidSlot(int index) {
        return index == WEAPON_SLOT || index == getControllerSlotIndex();
    }

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return index == WEAPON_SLOT ? isWeapon(stack) : index == getControllerSlotIndex() && isCursedEarth(stack);
    }

    @Override
    public int getInventoryStackLimit() {
        return 1;
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        clearCraftingIcons(collectors);
        collectors.clear();
    }

    private boolean addFarmOutput(IGregTechTileEntity tile, int texture) {
        if (tile != null && tile.getMetaTileEntity() instanceof MTEHatchSteamBusOutput steam) {
            steam.updateTexture(texture);
            steam.updateCraftingIcon(getMachineCraftingIcon(), getBaseMetaTileEntity());
            return mOutputBusses.add(steam);
        }
        return addOutputBusToMachineList(tile, texture);
    }

    private boolean addCollector(IGregTechTileEntity tile, int texture) {
        if (tile == null || !(tile.getMetaTileEntity() instanceof MobFarmOutputBus bus)) return false;
        bus.updateTexture(texture);
        bus.updateCraftingIcon(getMachineCraftingIcon(), getBaseMetaTileEntity());
        return collectors.add(bus);
    }

    @Override
    public boolean addItemOutputs(ItemStack[] outputs) {
        if (collectors.isEmpty()) return super.addItemOutputs(outputs);
        List<ItemStack> remaining = new ArrayList<>();
        for (ItemStack output : outputs) {
            ItemStack stack = output;
            for (MobFarmOutputBus bus : collectors) {
                if (bus.isValid()) stack = bus.storeDrops(stack);
                if (stack == null) break;
            }
            if (stack != null) remaining.add(stack);
        }
        return remaining.isEmpty() || super.addItemOutputs(remaining.toArray(new ItemStack[0]));
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            Textures.BlockIcons.OVERLAY_FRONT_STEAM_MACERATOR,
            Textures.BlockIcons.OVERLAY_FRONT_STEAM_MACERATOR_GLOW,
            Textures.BlockIcons.OVERLAY_FRONT_STEAM_MACERATOR_ACTIVE,
            Textures.BlockIcons.OVERLAY_FRONT_STEAM_MACERATOR_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return TextureFactory.of(Blocks.cobblestone);
    }

    @Override
    public String getLocalNameKey() {
        return NAME_KEY;
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.primitive_mob_farm.recipe_type
        // # Mob Farm
        // # zh_CN 刷怪塔
        return StatCollector.translateToLocal("gtnr.machine.primitive_mob_farm.recipe_type");
    }

    @Override
    public String getTooltipPath() {
        return "primitive-mob-farm";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of("seconds", NORMAL_SECONDS, "boosted", CURSED_SECONDS, "xp", XP_PER_CYCLE);
    }

    @Override
    public List<String> getTooltipStructureNotes() {
        return List.of(
            // #tr gtnr.machine.primitive_mob_farm.structure.hatches
            // # Hatches only replace the {\\WHITE}bottom outer ring{\\GRAY}; supports steam output buses
            // # zh_CN 仓室仅可替换{\\WHITE}底层外圈{\\GRAY}圆石；输出总线兼容蒸汽输出总线
            StatCollector.translateToLocal("gtnr.machine.primitive_mob_farm.structure.hatches"),
            // #tr gtnr.machine.primitive_mob_farm.structure.blocks
            // # Floor accepts {\\WHITE}dirt or grass{\\GRAY}; walls accept {\\WHITE}any wooden planks{\\GRAY}
            // # zh_CN 内部底板可用{\\WHITE}泥土或草方块{\\GRAY}，墙面可用{\\WHITE}任意木板{\\GRAY}
            StatCollector.translateToLocal("gtnr.machine.primitive_mob_farm.structure.blocks"));
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of();
    }

    @Override
    protected MTEMultiBlockBaseGui<PrimitiveMobFarmController> getGui() {
        return new PrimitiveMobFarmGui(this);
    }

    public boolean discardsEquipment() {
        return discardEquipment;
    }

    public void setDiscardEquipment(boolean enabled) {
        discardEquipment = enabled;
        if (getBaseMetaTileEntity().isServerSide()) markDirty();
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setBoolean(FILTER_KEY, discardEquipment);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        discardEquipment = tag.getBoolean(FILTER_KEY);
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    protected boolean requiresMuffler() {
        return false;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    @Override
    public Set<VoidingMode> getAllowedVoidingModes() {
        return Set.of(VoidingMode.VOID_ALL);
    }

    @Override
    public void setVoidingMode(VoidingMode mode) {
        voidingMode = VoidingMode.VOID_ALL;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<PrimitiveMobFarmController> DEFINITION = createStructure();
    }
}
