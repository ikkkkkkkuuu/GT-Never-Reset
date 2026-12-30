package com.xyp.gtneverreset.common.item.items;

import java.util.List;
import java.util.Objects;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.compat.bloodmagic.BloodMagicCompat;
import com.xyp.gtneverreset.compat.botania.BotaniaCompat;
import com.xyp.gtnrlib.mod.ModList;

/** Common upstream core base; the client renderer adds the installed target mod's own item icon. */
public final class ItemPackagedCore extends Item {

    public final String adapterId;

    /**
     * Creates an adapter-specific core. The caller declares the display-name
     * translation next to the registration site and registers the matching adapter before worlds are loaded.
     *
     * @param adapterId       stable registry key, or empty for a nonfunctional base core
     * @param unlocalizedName item translation name without the item. prefix or .name suffix
     */
    public ItemPackagedCore(String adapterId, String unlocalizedName) {
        this.adapterId = Objects.requireNonNull(adapterId);
        setUnlocalizedName(unlocalizedName);
        setMaxStackSize(1);
        setCreativeTab(GTNRCreativeTabs.ITEMS);
        setTextureName(ModList.GTNeverReset.getResourcePath("packaged/provider_core_base"));
    }

    public ItemPackagedCore(boolean infusion) {
        adapterId = infusion ? "thaumcraft_infusion" : "";
        if (infusion) {
            // #tr item.tc4_infusion_packaged_core.name
            // # Thaumcraft Infusion Packaged Core
            // # zh_CN 神秘时代注魔封包核心
            setUnlocalizedName("tc4_infusion_packaged_core");
        } else {
            // #tr item.basic_packaged_core.name
            // # Basic Packaged Core
            // # zh_CN 基础封包核心
            setUnlocalizedName("basic_packaged_core");
        }
        setMaxStackSize(1);
        setCreativeTab(GTNRCreativeTabs.ITEMS);
        setTextureName(ModList.GTNeverReset.getResourcePath("packaged/provider_core_base"));
    }

    @Override
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        if (!adapterId.isEmpty()) {
            // #tr gtnr.tooltip.packaged.install_core
            // # Put in a {\\GOLD}Packaged Pattern Provider{\\RESET}, then bind targets via Wireless Connector
            // # zh_CN 装入{\\GOLD}无线封包样板供应器{\\RESET}的核心槽，再用物品无线连接器绑定对应目标
            lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.install_core"));
        }
        switch (adapterId) {
            case "thaumcraft_crucible" -> {
                // #tr gtnr.tooltip.packaged.crucible
                // # {\\AQUA}Crucible{\\RESET}: crafts alchemy instantly; needs research & heat, no water needed
                // # zh_CN {\\AQUA}炼金坩埚{\\RESET}：直接完成坩埚炼金并收回成品；须解锁研究且下方有热源，无需加水
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.crucible"));
                // #tr gtnr.tooltip.packaged.crucible_pattern
                // # Encode {\\YELLOW}1 catalyst{\\RESET} + single output in a processing pattern (no essentia)
                // # zh_CN 用处理样板只填 {\\YELLOW}1 个催化剂{\\RESET}和单次产物即可（不用把源质写进样板）
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.crucible_pattern"));
                // #tr gtnr.tooltip.packaged.crucible_essentia
                // # Uses crucible aspects first; {\\YELLOW}Thaumic Energistics{\\RESET} pulls missing essentia
                // # zh_CN 优先消耗坩埚里原有的源质，缺的部分通过{\\YELLOW}神秘能源{\\RESET}自动从 ME 网络扣除
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.crucible_essentia"));
            }
            case "arcane_workbench" -> {
                // #tr gtnr.tooltip.packaged.arcane
                // # {\\AQUA}Arcane Workbench{\\RESET}: crafts instantly with a wand/sceptre (no staves)
                // # zh_CN {\\AQUA}奥术工作台{\\RESET}：内置法杖或权杖（不可用手杖）即可瞬时合成并收成品，自动校验所有者研究
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.arcane"));
                // #tr gtnr.tooltip.packaged.arcane_record
                // # Set table grid, then {\\YELLOW}left-click{\\RESET} it in target list with a blank pattern
                // # zh_CN 先在台上摆好配方，背包带空白样板，在供应器{\\YELLOW}目标列表左键{\\RESET}该工作台即可录成样板
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.arcane_record"));
                // #tr gtnr.tooltip.packaged.arcane_owner
                // # After recording, clear the 3x3 grid, keep the wand, and close the workbench GUI
                // # zh_CN 录完后清掉九宫格材料、留着法杖并关掉工作台界面，才能正常派单
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.arcane_owner"));
                // #tr gtnr.tooltip.packaged.arcane_vis
                // # Uses wand Vis first (within cap); {\\YELLOW}Thaumic Energistics{\\RESET} fills Vis via ME
                // # zh_CN 优先耗法杖内 Vis（单次消耗不能超法杖上限），不够时可用{\\YELLOW}神秘能源{\\RESET}拿 ME 基础源质补 Vis
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.arcane_vis"));
            }
            case BotaniaCompat.PETAL_APOTHECARY_ADAPTER -> {
                // #tr gtnr.tooltip.packaged.petal_apothecary_pattern
                // # {\\AQUA}Petal Apothecary{\\RESET}: encode petals, {\\YELLOW}1 seed{\\RESET} & output
                // # zh_CN {\\AQUA}花药台{\\RESET}：用处理样板填写单次合成的花瓣材料、{\\YELLOW}1 粒种子{\\RESET}和产物，瞬时合成并回收成品
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.petal_apothecary_pattern"));
                // #tr gtnr.tooltip.packaged.petal_apothecary_water
                // # Keep apothecary clear of items and lava; each craft uses 1 fill of water (1,000 mB)
                // # zh_CN 花药台里不能留物品或岩浆；每次合成消耗 1 份水（1000 mB）
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.petal_apothecary_water"));
                // #tr gtnr.tooltip.packaged.petal_apothecary_me_water
                // # Refill water between crafts, or add {\\YELLOW}1,000 mB Water{\\RESET} to the pattern
                // # zh_CN 可自行给花药台补水，也可直接在样板原料里填 {\\YELLOW}1000 mB 水{\\RESET}由 ME 供水
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.petal_apothecary_me_water"));
            }
            case "thaumcraft_infusion" -> {
                // #tr gtnr.tooltip.packaged.infusion
                // # {\\AQUA}Infusion Altar{\\RESET}: binds activated {\\YELLOW}Runic Matrix{\\RESET}, runs & collects
                // # zh_CN {\\AQUA}神秘注魔祭坛{\\RESET}：绑定已激活的{\\YELLOW}符文矩阵{\\RESET}，自动摆料、启动注魔并回收成品与容器；需所有者已解锁研究
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.infusion"));
                // #tr gtnr.tooltip.packaged.infusion_inputs
                // # Keep all pedestals empty; checks research; supports ordinary item outputs only
                // # zh_CN 派单前须清空中心与周围奥术基座；仅支持产出普通物品的注魔配方（不支持附魔/动态 NBT 注魔）
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.infusion_inputs"));
                // #tr gtnr.tooltip.packaged.infusion_essentia
                // # Uses nearby jars, or switch to {\\YELLOW}ME Essentia{\\RESET} in GUI (1x-32x; needs ThE)
                // # zh_CN 支持从周围罐子抽源质，也可在供应器界面切为{\\YELLOW}ME 网络直供源质{\\RESET}（1–32 倍速，需神秘能源）
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.infusion_essentia"));
            }
            case "circuit_assembly_line" -> {
                // #tr gtnr.tooltip.packaged.circuit_assembly_line
                // # {\\AQUA}Circuit Assembly Line{\\RESET}: loads inputs in order & collects outputs (1 batch)
                // # zh_CN {\\AQUA}电路装配线 (CAL){\\RESET}：自动按配方顺序往输入总线/输入仓投料并收成品（单线每次 1 份）
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.circuit_assembly_line"));
                // #tr gtnr.tooltip.packaged.circuit_imprint
                // # Needs {\\YELLOW}CAL mode{\\RESET}, {\\YELLOW}Imprint{\\RESET}, power & empty controller
                // # zh_CN 要求处于{\\YELLOW}电路装配线模式{\\RESET}、已完成对应{\\YELLOW}电路铭刻{\\RESET}、供电正常且控制器槽位为空
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.circuit_imprint"));
                // #tr gtnr.tooltip.packaged.circuit_hatches
                // # Ordinary {\\YELLOW}Input Buses/Hatches & 1 Output Bus{\\RESET} only (no ME/Dual; empty first)
                // # zh_CN 只支持普通{\\YELLOW}输入总线、输入仓和恰好 1 个普通输出总线{\\RESET}（禁用 ME 仓与双重输入仓，派单前须清空）
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.circuit_hatches"));
            }
            case "assembly_line", "advanced_assembly_line" -> {
                if ("advanced_assembly_line".equals(adapterId)) {
                    // #tr gtnr.tooltip.packaged.advanced_assembly_line
                    // # {\\AQUA}AAL{\\RESET}: ordered slice input; prefetches {\\YELLOW}17{\\RESET} batches
                    // # zh_CN {\\AQUA}进阶装配线 (AAL){\\RESET}：自动按顺序投料并收成品；单线最多预发 {\\YELLOW}17{\\RESET} 份同款样板以喂满流水线切片
                    lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.advanced_assembly_line"));
                } else {
                    // #tr gtnr.tooltip.packaged.assembly_line
                    // # {\\AQUA}Assembly Line{\\RESET}: ordered input; prefetches {\\YELLOW}2{\\RESET} batches
                    // # zh_CN {\\AQUA}装配线{\\RESET}：自动按配方顺序往输入总线/输入仓塞料并收成品；单线最多预发 {\\YELLOW}2{\\RESET} 份同款样板
                    lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.assembly_line"));
                }
                // #tr gtnr.tooltip.packaged.assembly_requirements
                // # Needs formed, powered line & recipe {\\YELLOW}Data Stick{\\RESET} (controller/Data Access)
                // # zh_CN 要求已成型且供电正常，并在控制器或数据访问仓（含 ME 数据访问仓）内有对应配方{\\YELLOW}闪存{\\RESET}
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.assembly_requirements"));
                // #tr gtnr.tooltip.packaged.assembly_hatches
                // # Ordinary {\\YELLOW}Input Buses/Hatches & 1 Output Bus{\\RESET} only (no ME; empty first)
                // # zh_CN 只支持普通{\\YELLOW}输入总线、输入仓和恰好 1 个普通输出总线{\\RESET}（不能用 ME 仓/总成，新任务前各仓须清空）
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.assembly_hatches"));
            }
            case "blood_altar" -> {
                // #tr gtnr.tooltip.packaged.blood_altar
                // # {\\AQUA}Blood Altar{\\RESET}: feeds an empty altar & collects output (needs LP & tier)
                // # zh_CN {\\AQUA}血祭坛{\\RESET}：往空血祭坛自动投料并在转化完成后收成品；仍需自行供 LP 并满足祭坛等级
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.blood_altar"));
                // #tr gtnr.tooltip.packaged.blood_altar_step
                // # Encode {\\YELLOW}one recipe step{\\RESET} per pattern (up to 1 stack); output stays till done
                // # zh_CN 每张处理样板只写{\\YELLOW}单步配方{\\RESET}（同种材料可一次填最多 1 组），成品留在坛内待回收
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.blood_altar_step"));
                // #tr gtnr.tooltip.packaged.blood_altar_limit
                // # Does not charge Blood Orbs or chain multiple Blood Altar tiers in one pattern
                // # zh_CN 不支持给气血宝珠充能，也不能用一张样板跳多步连续转化
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.blood_altar_limit"));
            }
            case BloodMagicCompat.BLOOD_ALCHEMY -> {
                // #tr gtnr.tooltip.packaged.blood_alchemy
                // # Leave a bound {\\YELLOW}Blood Orb{\\RESET} of sufficient tier in the set to supply LP
                // # zh_CN 在{\\AQUA}炼金术台{\\RESET}内常驻一颗等级足够、已绑定的{\\YELLOW}气血宝珠{\\RESET}，由宝珠主人的灵魂网络提供 LP
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.blood_alchemy"));
                // #tr gtnr.tooltip.packaged.blood_alchemy_pattern
                // # Encode one recipe (up to 5 items) and its output. Omit the orb. Flask brewing is unsupported.
                // # zh_CN 处理样板只写单次配方的原料（最多 5 件）和产物，无需填写宝珠，不支持药瓶调制
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.blood_alchemy_pattern"));
                // #tr gtnr.tooltip.packaged.blood_alchemy_returns
                // # Enable auto-collection for products and empty containers. Replenish LP to resume a stalled craft.
                // # zh_CN 请开启自动回收以收取成品和返还的容器。LP 不足时补充 LP 即可继续合成
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.blood_alchemy_returns"));
            }
            case "" -> {
                // #tr gtnr.tooltip.packaged.basic_core
                // # {\\GOLD}Base Component{\\RESET}: crafts machine-specific Packaged Cores; inert alone
                // # zh_CN {\\GOLD}基础合成材料{\\RESET}：用于合成各类机器专用的封包核心，单独装入供应器无法工作
                lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.basic_core"));
            }
            default -> {}
        }
    }
}
