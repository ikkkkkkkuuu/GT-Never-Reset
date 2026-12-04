package com.xyp.gtneverreset.common.block.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.IBlockWithActiveOffset;

public final class BlockLightHunterCasing extends Block implements IBlockWithActiveOffset {

    public enum Variant {

        // #tr tile.gtneverreset.light_hunter.neutronium_pipe_casing.name
        // # Neutronium Pipe Casing
        // # zh_CN 中子素管道方块
        NEUTRONIUM_PIPE_CASING(1, "neutronium_pipe_casing"),
        // #tr tile.gtneverreset.light_hunter.hyper_mechanical_casing.name
        // # Hyper Mechanical Casing
        // # zh_CN 超能机械方块
        HYPER_MECHANICAL(2, "hyper_mechanical_casing", true),
        // #tr tile.gtneverreset.light_hunter.fusion_glass.name
        // # Fusion Glass
        // # zh_CN 聚变玻璃
        FUSION_GLASS(0, "fusion_glass", true),
        // #tr tile.gtneverreset.light_hunter.atomic_casing.name
        // # Atomic Casing
        // # zh_CN 原子机械方块
        ATOMIC_CASING(3, "atomic_casing", true),
        // #tr tile.gtneverreset.light_hunter.extreme_density_casing.name
        // # Extreme Density Casing
        // # zh_CN 极密机械方块
        EXTREME_DENSITY_CASING(4, "extreme_density_casing"),
        // #tr tile.gtneverreset.light_hunter.casings_echo_casing.name
        // # Echo Reinforced Machine Casing
        // # zh_CN 回响强化机械方块
        ECHO_CASING(5, "casings_echo_casing", true),
        // #tr tile.gtneverreset.light_hunter.casings_extreme_strength_tritanium_casing.name
        // # Dragon Strength Tritanium Machine Casing
        // # zh_CN 龙之力量三钛合金机械方块
        DRAGON_STRENGTH_TRITANIUM_CASING(6, "casings_extreme_strength_tritanium_casing", true),
        // #tr tile.gtneverreset.light_hunter.hyper_core.name
        // # Hyper Core
        // # zh_CN 超能核心
        HYPER_CORE(7, "hyper_core"),
        // #tr tile.gtneverreset.light_hunter.restraint_device.name
        // # Restraint Device
        // # zh_CN 力场约束装置
        RESTRAINT_DEVICE(8, "restraint_device"),
        // #tr tile.gtneverreset.light_hunter.spacetime_assembly_line_unit.name
        // # Spacetime Assembly Line Unit
        // # zh_CN 超时空装配单元
        SPACETIME_ASSEMBLY_LINE_UNIT(9, "spacetime_assembly_line_unit"),
        // #tr tile.gtneverreset.light_hunter.casings_fusion_fusion_casing_mk5.name
        // # Fusion Machine Casing MK-V
        // # zh_CN 聚变机械方块 MK-V
        FUSION_CASING_MK_V(10, "casings_fusion_fusion_casing_mk5", true),
        // #tr tile.gtneverreset.light_hunter.enhanced_hyper_casing.name
        // # Enhanced Hyper Mechanical Casing
        // # zh_CN 强化超能机械方块
        ENHANCED_HYPER_CASING(11, "enhanced_hyper_casing", true),
        // #tr tile.gtneverreset.light_hunter.improved_superconductor_coil.name
        // # Improved Superconductor Coil
        // # zh_CN 改良型超导线圈方块
        IMPROVED_SUPERCONDUCTOR(12, "improved_superconductor_coil", true),
        // #tr tile.gtneverreset.light_hunter.gravity_stabilization_casing.name
        // # Gravity Stabilization Casing
        // # zh_CN 重力稳定机械方块
        GRAVITY_STABILIZATION_CASING(13, "gravity_stabilization_casing"),
        // #tr tile.gtneverreset.light_hunter.module_connector.name
        // # Module Connector
        // # zh_CN 太空电梯模块连接器
        MODULE_CONNECTOR(14, "module_connector"),
        // #tr tile.gtneverreset.light_hunter.casings_hpca_damaged_advanced_hpca_component_side.name
        // # Super Computation Component
        // # zh_CN 超级计算机组件
        SUPER_COMPUTATION_COMPONENT(15, "casings_hpca_damaged_advanced_hpca_component_side"),
        // #tr tile.gtneverreset.light_hunter.casings_battery_uhv_ultimate_side.name
        // # UHV Ultimate Capacitor
        // # zh_CN UHV终极电池
        UHV_ULTIMATE_BATTERY(16, "casings_battery_uhv_ultimate_side");

        private final int baseMetadata;
        private final String texture;
        private final boolean connected;
        private BlockLightHunterCasing legacyBlock;
        private BlockGroupedCasings groupedBlock;

        Variant(int baseMetadata, String texture) {
            this(baseMetadata, texture, false);
        }

        Variant(int baseMetadata, String texture, boolean connected) {
            this.baseMetadata = baseMetadata;
            this.texture = texture;
            this.connected = connected;
        }

        public int baseMetadata() {
            return baseMetadata;
        }

        public String registryName() {
            return "light_hunter_" + texture;
        }

        public BlockLightHunterCasing createBlock() {
            legacyBlock = new BlockLightHunterCasing(this);
            return legacyBlock;
        }

        public BlockLightHunterCasing legacyBlock() {
            return legacyBlock;
        }

        void bindGroupedBlock(BlockGroupedCasings block) {
            groupedBlock = block;
        }

        public ItemStack stack(int amount) {
            return new ItemStack(this == FUSION_GLASS ? legacyBlock : groupedBlock, amount, baseMetadata);
        }
    }

    private final Variant variant;
    private final boolean glass;
    @SideOnly(Side.CLIENT)
    private IIcon[] connectedIcons;
    @SideOnly(Side.CLIENT)
    private IIcon batteryEnd;
    @SideOnly(Side.CLIENT)
    private IIcon activeIcon;
    @SideOnly(Side.CLIENT)
    private IIcon[] activeConnectedIcons;

    private BlockLightHunterCasing(Variant variant) {
        super(variant == Variant.FUSION_GLASS ? Material.glass : Material.iron);
        this.variant = variant;
        glass = variant == Variant.FUSION_GLASS;
        setHardness(5);
        setResistance(10);
        setBlockName("gtneverreset.light_hunter." + variant.texture);
        setBlockTextureName(GTNeverReset.MODID + ":lighthunter/" + variant.texture);
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
        setStepSound(glass ? soundTypeGlass : soundTypeMetal);
        if (glass) setLightOpacity(0);
        setHarvestLevel("wrench", 2);
        GregTechAPI.registerMachineBlock(this, 1);
    }

    @Override
    public void onBlockAdded(World world, int x, int y, int z) {
        if (!world.isRemote) GregTechAPI.causeMachineUpdate(world, x, y, z);
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        super.breakBlock(world, x, y, z, block, meta);
        if (!world.isRemote) GregTechAPI.causeMachineUpdate(world, x, y, z);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        super.registerBlockIcons(register);
        if (variant == Variant.UHV_ULTIMATE_BATTERY)
            batteryEnd = register.registerIcon(GTNeverReset.MODID + ":lighthunter/casings_battery_uhv_ultimate_top");
        if (variant == Variant.SUPER_COMPUTATION_COMPONENT) activeIcon = register
            .registerIcon(GTNeverReset.MODID + ":lighthunter/damaged_advanced_hpca_component_side");
        if (!variant.connected) return;
        connectedIcons = registerConnected(register, variant.texture);
        if (variant == Variant.IMPROVED_SUPERCONDUCTOR)
            activeConnectedIcons = registerConnected(register, "improved_superconductor_coil_active");
    }

    @SideOnly(Side.CLIENT)
    private static IIcon[] registerConnected(IIconRegister register, String texture) {
        IIcon[] icons = new IIcon[256];
        for (int mask = 0; mask < 256; mask++) {
            if (ConnectedCasingFaces.normalizeMask(mask) == mask)
                icons[mask] = register.registerIcon(GTNeverReset.MODID + ":lighthunter/ctm/" + texture + "/" + mask);
        }
        return icons;
    }

    @Override
    public int getActiveOffset() {
        return 8;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        if (meta == getActiveOffset() && activeIcon != null) return activeIcon;
        return batteryEnd != null && side < 2 ? batteryEnd : blockIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
        return getVariantIcon(world, x, y, z, side, world.getBlockMetadata(x, y, z));
    }

    @SideOnly(Side.CLIENT)
    IIcon getVariantIcon(IBlockAccess world, int x, int y, int z, int side, int legacyMetadata) {
        if (connectedIcons == null) return getIcon(side, legacyMetadata);
        int mask = ConnectedCasingFaces.getMask(world, x, y, z, side, this::matchesFace);
        return activeConnectedIcons != null && legacyMetadata == getActiveOffset() ? activeConnectedIcons[mask]
            : connectedIcons[mask];
    }

    private boolean matchesFace(IBlockAccess world, int x, int y, int z, int side) {
        Block block = world.getBlock(x, y, z);
        return block == this || (block instanceof BlockGroupedCasings
            && BlockGroupedCasings.variantForMetadata(world.getBlockMetadata(x, y, z)) == variant);
    }

    @Override
    public boolean renderAsNormalBlock() {
        return !glass;
    }

    @Override
    public boolean isOpaqueCube() {
        return !glass;
    }

    @Override
    public int getRenderBlockPass() {
        return glass ? 1 : 0;
    }
}
