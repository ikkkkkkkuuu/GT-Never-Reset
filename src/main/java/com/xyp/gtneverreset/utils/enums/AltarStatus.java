package com.xyp.gtneverreset.utils.enums;

/** Server-synchronized adapter feedback shown in the original core-slot tooltip. */
public enum AltarStatus {

    // #tr gtnr.gui.packaged.altar_idle
    // # Status: idle
    // # zh_CN 状态：空闲，等待派单
    Idle("gtnr.gui.packaged.altar_idle"),
    // #tr gtnr.gui.packaged.altar_running
    // # Status: job running or waiting for output
    // # zh_CN 状态：任务进行中，等待成品回收
    Running("gtnr.gui.packaged.altar_running"),
    // #tr gtnr.gui.packaged.altar_essentia
    // # Infusion Altar: waiting for ME essentia, power, or channel
    // # zh_CN 注魔祭坛：等待 ME 源质、供电或 ME 频道
    Essentia("gtnr.gui.packaged.altar_essentia"),
    // #tr gtnr.gui.packaged.altar_inactive
    // # Infusion Altar: activate the Runic Matrix with a wand first
    // # zh_CN 注魔祭坛：请先用法杖激活符文矩阵
    Inactive("gtnr.gui.packaged.altar_inactive"),
    // #tr gtnr.gui.packaged.altar_owner
    // # Blocked: check the placer and target permissions, including fake player access
    // # zh_CN 目标受限：请检查供应器放置者和目标交互权限，离线时需允许假人操作
    Owner("gtnr.gui.packaged.altar_owner"),
    // #tr gtnr.gui.packaged.altar_unloaded
    // # Unloaded: keep target and structure chunks loaded
    // # zh_CN 目标未加载：请确保目标及结构所在区块已加载
    Unloaded("gtnr.gui.packaged.altar_unloaded"),
    // #tr gtnr.gui.packaged.altar_occupied
    // # Occupied: check structure integrity and clear items from pedestals or altar
    // # zh_CN 祭坛被占用：请检查结构完整性并清空基座或坛内物品
    Occupied("gtnr.gui.packaged.altar_occupied"),
    // #tr gtnr.gui.packaged.altar_recipe
    // # Infusion Altar: recipe mismatch; check research, inputs, and pattern output
    // # zh_CN 注魔祭坛：配方不匹配，请检查研究、材料和样板产物
    Recipe("gtnr.gui.packaged.altar_recipe"),
    // #tr gtnr.gui.packaged.altar_interrupted
    // # Interrupted: altar stopped without expected output; inspect before releasing job
    // # zh_CN 任务中断：祭坛已停但缺少预期成品，请检查后再 Shift+右键释放任务
    Interrupted("gtnr.gui.packaged.altar_interrupted"),
    // #tr gtnr.gui.packaged.returns_full
    // # Return inventory full: free return slots or ME storage space
    // # zh_CN 回收栏已满：请腾出供应器回收栏或 ME 存储空间
    ReturnsFull("gtnr.gui.packaged.returns_full"),
    // #tr gtnr.gui.packaged.blood_recipe
    // # Blood Altar: recipe mismatch; check altar tier, single-step input, and output
    // # zh_CN 血祭坛：配方不匹配，请检查祭坛等级、单步原料和样板产物
    BloodRecipe("gtnr.gui.packaged.blood_recipe"),
    // #tr gtnr.gui.packaged.alchemy_occupied
    // # Alchemic Chemistry Set is busy. Clear its input and output slots.
    // # zh_CN 炼金术台正在工作或有残留物品，请清空原料槽和产物槽
    AlchemyOccupied("gtnr.gui.packaged.alchemy_occupied"),
    // #tr gtnr.gui.packaged.alchemy_orb
    // # Place a bound Blood Orb in the Alchemic Chemistry Set.
    // # zh_CN 请在炼金术台的宝珠槽放入已绑定的气血宝珠
    AlchemyOrb("gtnr.gui.packaged.alchemy_orb"),
    // #tr gtnr.gui.packaged.alchemy_recipe
    // # Check the Blood Orb tier, ingredients and output for one alchemy recipe.
    // # zh_CN 炼金术台配方不匹配，请检查宝珠等级、单次配方的原料和产物数量
    AlchemyRecipe("gtnr.gui.packaged.alchemy_recipe"),
    // #tr gtnr.gui.packaged.arcane_owner
    // # Arcane Workbench: check the placer and target permissions, including fake player access
    // # zh_CN 奥术工作台：请检查供应器放置者和目标交互权限，离线时需允许假人操作
    ArcaneOwner("gtnr.gui.packaged.arcane_owner"),
    // #tr gtnr.gui.packaged.arcane_occupied
    // # Arcane Workbench: clear the 3x3 grid and close its GUI
    // # zh_CN 奥术工作台：请清空九宫格并关闭工作台界面
    ArcaneOccupied("gtnr.gui.packaged.arcane_occupied"),
    // #tr gtnr.gui.packaged.arcane_wand
    // # Arcane Workbench: insert a crafting wand or sceptre (no staves)
    // # zh_CN 奥术工作台：请在法杖槽放入可合成的法杖或权杖（不可用手杖）
    ArcaneWand("gtnr.gui.packaged.arcane_wand"),
    // #tr gtnr.gui.packaged.arcane_recipe
    // # Arcane Workbench: recipe mismatch; check recorded 3x3 grid, research, inputs, and output
    // # zh_CN 奥术工作台：配方不匹配，请检查已录入的九宫格、研究、材料与产物
    ArcaneRecipe("gtnr.gui.packaged.arcane_recipe"),
    // #tr gtnr.gui.packaged.arcane_capacity
    // # Arcane Workbench: recipe Vis cost exceeds the wand's capacity
    // # zh_CN 奥术工作台：单次配方所需 Vis 超过当前法杖容量上限
    ArcaneCapacity("gtnr.gui.packaged.arcane_capacity"),
    // #tr gtnr.gui.packaged.arcane_essentia
    // # Arcane Workbench: waiting for ME primal essentia to refill Vis (Thaumic Energistics)
    // # zh_CN 奥术工作台：法杖 Vis 不足，正在等待 ME 中的基础源质（需神秘能源）
    ArcaneEssentia("gtnr.gui.packaged.arcane_essentia"),
    // #tr gtnr.gui.packaged.arcane_returns_full
    // # Arcane Workbench: return inventory full; make room in the provider
    // # zh_CN 奥术工作台：回收栏已满，请腾出供应器回收栏空间
    ArcaneReturnsFull("gtnr.gui.packaged.arcane_returns_full"),
    // #tr gtnr.gui.packaged.arcane_ready
    // # Arcane Workbench: crafted; waiting to push outputs into ME
    // # zh_CN 奥术工作台：合成完成，成品等待送入 ME 网络
    ArcaneReady("gtnr.gui.packaged.arcane_ready"),
    // #tr gtnr.gui.packaged.crucible_owner
    // # Crucible: check the placer and target permissions, including fake player access
    // # zh_CN 炼金坩埚：请检查供应器放置者和目标交互权限，离线时需允许假人操作
    CrucibleOwner("gtnr.gui.packaged.crucible_owner"),
    // #tr gtnr.gui.packaged.crucible_heat
    // # Crucible: needs heat (heat > 150, or place a heat source under a dry crucible)
    // # zh_CN 炼金坩埚：未加热（有水须温度 > 150，无水可直接下方放热源）
    CrucibleHeat("gtnr.gui.packaged.crucible_heat"),
    // #tr gtnr.gui.packaged.crucible_recipe
    // # Crucible: recipe mismatch; check research, single catalyst, output, and conflicting aspects
    // # zh_CN 炼金坩埚：配方不匹配，请检查研究、单个催化剂、产物及锅内已有源质是否串配方
    CrucibleRecipe("gtnr.gui.packaged.crucible_recipe"),
    // #tr gtnr.gui.packaged.crucible_essentia
    // # Crucible: waiting for missing ME essentia (Thaumic Energistics)
    // # zh_CN 炼金坩埚：源质不足，正在等待 ME 中的缺失源质（需神秘能源）
    CrucibleEssentia("gtnr.gui.packaged.crucible_essentia"),
    // #tr gtnr.gui.packaged.crucible_returns_full
    // # Crucible: return inventory full; make room in the provider
    // # zh_CN 炼金坩埚：回收栏已满，请腾出供应器回收栏空间
    CrucibleReturnsFull("gtnr.gui.packaged.crucible_returns_full"),
    // #tr gtnr.gui.packaged.crucible_ready
    // # Crucible: alchemy done; waiting to push output into ME
    // # zh_CN 炼金坩埚：炼金完成，成品等待送入 ME 网络
    CrucibleReady("gtnr.gui.packaged.crucible_ready"),
    // #tr gtnr.gui.packaged.petal_apothecary_occupied
    // # Petal Apothecary: clear leftover items and lava
    // # zh_CN 花药台：请清空花药台内残留物品和岩浆
    PetalApothecaryOccupied("gtnr.gui.packaged.petal_apothecary_occupied"),
    // #tr gtnr.gui.packaged.petal_apothecary_water
    // # Petal Apothecary: needs water; refill it or encode 1,000 mB Water in the pattern
    // # zh_CN 花药台：缺水，请补水或在样板里填 1000 mB 水
    PetalApothecaryWater("gtnr.gui.packaged.petal_apothecary_water"),
    // #tr gtnr.gui.packaged.petal_apothecary_recipe
    // # Petal Apothecary: recipe mismatch; check petals, 1 seed, output, and encoded water
    // # zh_CN 花药台：配方不匹配，请检查花瓣材料、1 粒种子、产物及样板中的水
    PetalApothecaryRecipe("gtnr.gui.packaged.petal_apothecary_recipe"),
    // #tr gtnr.gui.packaged.petal_apothecary_returns_full
    // # Petal Apothecary: return inventory full; make room in the provider
    // # zh_CN 花药台：回收栏已满，请腾出供应器回收栏空间
    PetalApothecaryReturnsFull("gtnr.gui.packaged.petal_apothecary_returns_full"),
    // #tr gtnr.gui.packaged.petal_apothecary_ready
    // # Petal Apothecary: crafted; waiting to push output into ME
    // # zh_CN 花药台：合成完成，成品等待送入 ME 网络
    PetalApothecaryReady("gtnr.gui.packaged.petal_apothecary_ready");

    public final String key;

    AltarStatus(String key) {
        this.key = key;
    }
}
