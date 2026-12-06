# GT-Never-Reset

[![加入 GTNR Bug 反馈 QQ 群（1134941262）](https://img.shields.io/badge/QQ-1134941262-12B7F5?style=for-the-badge&logo=qq&logoColor=white)](https://qm.qq.com/q/5MuIY84DLO)

面向 Minecraft 1.7.10 / Forge 的 GT New Horizons 附属模组。

## 📥 下载与兼容性

| GTNH 版本 | 模组版本 | 现状 | 下载 |
| --- | --- | --- | --- |
| `2.9.2`（当前开发基准） | `0.1.67` | 仅适配 `2.9.2` | [下载](https://github.com/ikkkkkkkuuu/GT-Never-Reset/releases/tag/0.1.67) |
| `2.9.0` | `0.1.63` | 已发布 | [下载](https://github.com/ikkkkkkkuuu/GT-Never-Reset/releases/tag/0.1.63) |
| `2.9.0-RC-2` | `0.1.10` | 已发布 | [![Download Releases](https://img.shields.io/badge/Download-Releases-blue)](https://github.com/ikkkkkkkuuu/GT-Never-Reset/releases/tag/0.1.10) |

可在 [0.1.67 发行页](https://github.com/ikkkkkkkuuu/GT-Never-Reset/releases/tag/0.1.67) 下载正式模组文件 `gtneverreset-0.1.67.jar`。构建状态与日志可在 [Actions](https://github.com/ikkkkkkkuuu/GT-Never-Reset/actions) 查看。

开发环境使用 Minecraft `1.7.10`、Forge `10.13.4.1614`，主模组与 GTNRLib 共用 GTNH [`2.9.2` 正式版依赖清单](https://github.com/GTNewHorizons/DreamAssemblerXXL/blob/master/releases/manifests/2.9.2.json)，由 `gradle.properties` 中的 `elytra.manifest.version` 统一选择。

安装 GT-Never-Reset 时，请同时安装同次构建的 GTNRLib。只使用第一人称动画时，装好 GTNH 常规前置和 GTNRLib 即可。

### 第一人称手臂动画

在 GTNH 实例中安装 GTNRLib 0.1.41，进入游戏并切到第一人称即可体验类似《Hold My Items》的持物动画。走动和转头时手臂会跟随摆动，起跳和落地时有惯性。拿起镐挖矿、拉弓，或使用 GT 手动扳手和剪线钳，都有对应的动作。默认动画随库启用，无需加载资源包。多人游戏中，服务端也需安装 GTNRLib 才能在工具操作成功时同步动作。

可以在配置里关掉如果你看着不舒服

默认按I检视手里物品        如果有任何奇妙检视想法可以跟我说



## 🧩 功能介绍

### ME 合成实时监控

打开 ME 终端的**合成状态**，选中合成 CPU，再把鼠标移到正在加工或计划加工的条目上。对于已收到任务且支持读取状态的机器，可查看加工进度和实际并行数。右键条目可定位样板供应器，或在权限和区块加载条件满足时打开对应的机器、供应器界面。

启用 AE2 的合成状态着色后，正在加工的物品格会用当前的加工状态颜色显示本轮进度。悬停时，GTNRLib 深紫卡片使用 Waila 的原生进度条样式显示本轮时间。

暂停、跟踪和取消使用 AE2 合成状态页的现有按钮。安装 ECO 后，ECO 自己的合成状态布局继续使用其监控，原生 AE2 布局仍可查看 GTNR 提供的数据。

### 无线电网卡

让 GT 用电机器和能源仓直接从无线电网取电，省去拉电缆。多方块通过能源仓接入。

手持卡片右键空气打开界面，点击上方的“供电源”选择电网，再用卡片右键机器或能源仓就能接上电；再次右键可以断开。

- **放机器时自动接电**：开启自动连接后，把卡片放在背包或饰品栏，新放下的 GT 用电设备就会接入所选电网。可以在界面右上角开关，也可以潜行右键空气切换。
- **在列表里管理设备**：查看电网剩余 EU 和设备连接状态，按名称或坐标搜索设备。每台设备都可以单独暂停供电、恢复或解绑，也能复制坐标、高亮位置和传送过去。
- **按多方块查看能源仓**：同一台多方块的能源仓会归到一起，点开机器就能查看各个能源仓，不用在总列表里逐个找。
- **供电规则**：实际消耗所选电网中的 EU，机器原有的电压和安培限制照常生效。卡片不会加载区块，设备所在区块重新加载后会恢复供电。

![无线电网卡主界面](docs/images/wireless-power-card.png)

主界面：查看当前供电源、剩余电量和已接入设备，右侧按钮可管理单台设备。

![无线电网卡查看工业高炉能源仓](docs/images/wireless-power-card-hatches.png)

点开工业高炉后，可以看到它连接的两个 LV 能源仓，并分别开关供电或解绑。

### 封包功能

通过**无线封包样板供应器**，把 ME 合成任务交给绑定的机器处理，按所装核心执行对应的投料与产物回收流程。

- **专用封包核心**：支持装配线、高级装配线、电路装配线、血之祭坛、植物魔法的花药台，以及神秘时代的坩埚、奥术工作台和注魔祭坛。基础封包核心用于制作专用核心，不能直接执行任务。
- **样板与连接管理**：提供 720 个样板槽和 9 个回收槽，每个供应器最多绑定 1,024 个不同目标；可在界面中查看连接列表、调整优先级、自动回收和合成锁定方式。
- **保留机器要求**：封包负责自动化操作，目标机器仍需满足各自的供电、结构、研究、热源或源质条件。具体要求可查看对应核心的物品提示。

将供应器接入 ME 网络并装入对应核心，手持**物品无线连接器**右键供应器，再 `Shift + 右键` 目标机器完成绑定；右键空气可取消选择。选中的供应器须在当前维度保持加载。随后放入匹配的编码样板，从 ME 终端发起合成；奥术工作台可通过连接列表录入九宫格，含流体输入的装配线配方需使用终极编码样板。

花药台每张处理样板填写一次配方的材料、一粒种子和对应产物。每次合成消耗花药台里的一份水，也可以用终极编码样板添加 1000 mB 水，由 ME 供水。快捷样板终端支持从 NEI 导入花药台配方。

![无线封包样板供应器主界面](docs/images/packaged-provider.png)

主界面示例：已安装神秘时代坩埚封包核心，上方为可滚动的样板区，下方为回收物品栏。本图展示核心安装与界面布局，尚未放入合成样板。

![无线封包样板供应器连接目标列表](docs/images/packaged-provider-targets.png)

连接列表示例：查看已绑定的坩埚及其坐标，管理目标连接。

### ME 高级 IO 总线

同时管理相邻机器的物品与流体库存：从 ME 网络补足指定原料，并将未标记的资源送回 ME，适合持续备料与自动回收。

- **目标库存**：为每种物品或流体分别设置目标数量，库存不足时自动补货；可开启超量回收，将超出目标的部分送回 ME。
- **样本槽位**：默认 18 个，每张容量卡增加 9 个，最多扩展至 63 个。物品与流体共用样本槽。
- **传输升级**：基础吞吐量等同一张超级光速卡，提供 8 个升级槽，支持加速卡、容量卡与红石卡。
- **调度与控制**：支持顺序、轮询和随机调度；安装红石卡后可设置有信号或无信号时运行。
- **连接规则**：传输遵循机器连接面的物品与流体访问限制。

将总线安装在朝向目标机器的 ME 线缆面上，接通网络后右键打开界面。放入物品或流体样本进行标记，再中键点击样本设置目标数量；右侧「工作模式」可切换调度方式、超量回收和仅输入模式。

![ME 高级 IO 总线主界面](docs/images/advanced-io-bus.png)

主界面默认使用 AE2 浅色主题。右侧上方安装升级卡，下方调整工作模式；可在客户端「界面主题」中为总线选择 AE2 深色或 ModularUI 默认主题。

![ME 高级 IO 总线目标库存设置](docs/images/advanced-io-bus-amount.png)

目标库存设置：中键点击样本后输入所需数量，确认后生效。

### 碎片世界采集器

使用维度展示方块与编程电路选择采集资源，可在任意维度运行，持续产出对应配方的矿石、岩石、流体及部分特殊资源。

- **维度选择**：维度展示方块用于指定资源来源，采集时不会被消耗，无需将机器放到对应维度。
- **矿脉采集**使用 1–14 号编程电路，部分档位留给既有的特殊配方。同一维度的多条矿脉可合为一组，每组最多 25 个物品输出。加工耗时为组内各矿脉原配方的耗时之和。
- **深暗之域**按虚空采矿掉落表分组，每组最多 25 种矿物，直接用电路选组。电路数量取决于实际掉落表。
- 在空岛中，可用漆黑之门和遏制框架分别获取深暗之域和废土世界的**展示方块**。重型装甲板和火箭燃料可用于获取对应等级的展示方块。采集巴纳德 C 的资源时使用该维度的展示方块。
- **流体采集**使用 15–24 号编程电路和配方指定的钻头。不同材质对应不同采集量，钻头有概率被消耗。下界标记配合 17 号电路和钻头可采集下界空气。
- **大型采集器**可从流体输入仓消耗惰性气体，提高矿石和钻头采集的流体产量。每条采集线程启动时，按 2 L/s 和配方耗时一次性扣除气体。机器优先选择足量且倍率最高的一种。氖 ×4、氪 ×8、氙 ×16、Og ×64。气体不足时以 ×1 运行。
- **运行耗电**：基础耗电为 8 EU/t，处理时间随所选配方变化。
- **小型采集器**提供 25 个物品输出槽。可在界面左下角分别切换物品和流体自动输出，按住 `Shift` 点击按钮可选择输出方向。

先在 NEI 中查看目标配方，放入对应的维度展示方块及所需原料，设置电路编号后接通电源。采集流体时放入对应的钻头，并为产物准备好输出空间。

![碎片世界采集器主界面](docs/images/fragment-world-collector.png)

左侧放入采集所需物品，右侧显示 5×5 物品输出格，下方可设置电路和自动输出。

![碎片世界采集器 NEI 配方](docs/images/fragment-world-collector-recipe.png)

NEI 中可查看输入物品、电路编号、产物概率、耗电与处理时间。

### 奥术星图

控制器由 UMV 装配线制作，每台消耗 64 个鸿蒙之眼控制器。多方块结构为 33 × 33 × 33 格，使用鸿蒙之眼的原版外壳和力场发生器。成型要求时间加速和稳定力场发生器使用最高级，所有时空压缩力场发生器使用同一等级。时空压缩力场等级决定可运行的维度配方。

在控制器或输入总线放入维度展示方块，使用 NEI 中的鸿蒙之眼配方。运行时，结构中心会显示星体与行星轨道。

新控制器从 0 线程、0 并行开始。首次成型获得 2 点。点击控制器界面的旗帜查看里程碑，点击蓝色向上箭头打开可滚动的升级树。首次成型后免费启用起始节点「启用星图」，再解锁第一条线程和第一档并行即可运行。各路线按节点逐级解锁。后续里程碑按完成的模拟份数、已完成的不同维度和实际扣除的无线电量发放点数。机主可购买线程、共享并行上限、运行速度（最高 +40%）、启动电量减免和超频档位，各项升级都对下一批配方生效。最高可解锁 8 条线程，共享并行等级也有 8 档，每条最多 16384 并行。4096 和 16384 并行节点分别需要 5 点和 6 点，完成 1048576 或 4194304 份模拟可分别获得 7 点和 8 点。升级树还可以花点数解锁三条能力分支。

- **维度勘探**优先尝试已选但尚未完成的维度。解锁星域分流后，空闲线程优先选择当前没有任务的维度，同等优先级继续轮询。
- **燃料回收**分别减少 20% 的氢和氦开工用量。
- **产物富集**解锁后分别为物品产出和流体产出增加 10%。奖励按每条线程的实际产量向下取整。

在普通 ME 输入仓标记氢和氦，各线程按实际启动的并行数从 ME 网络取用。启动电量由无线电网一次性支付，成功率固定为 100%，机器不输出 EU。输入总线的编程电路可选择已解锁的超频档位，最高 24 档。每升一档将基础耗时缩至四分之一并把基础启动耗电乘 4，应用速度与节能加成后再计算实际耗时和电量，耗时最低为 1 tick。

### GTM 风格小型机器

提供小型搅拌机、小型电解机、小型化学反应釜和小型离心机，均覆盖 LV 至 UV，共 32 台机器。采用 GTM 风格的外观与独立流体槽，直接通过流体管道安排原料和产物。

- **直接处理流体**：将对应 GTNH 单方块机器的可转换配方适配为直接流体输入输出，保留原配方的电压、耗时、概率与环境要求。
- **制作方式**：在组装机中使用同档原版机器、2 个同档电动泵、144 L 熔融锡和 24 号配置电路进行升级。
- **自动输出**：物品与流体自动输出可分别开关，使用同一个输出面；`Shift + 点击` 自动输出按钮可选择输出方向。

| 机器 | 物品输入 / 输出槽 | 流体输入 / 输出槽 | 单个流体槽容量 |
| --- | --- | --- | --- |
| 小型搅拌机 | 6 / 1 | 2 / 1 | LV：8,000 L；MV：12,000 L；HV–UV：16,000 L |
| 小型电解机 | 2 / 6 | 1 / 6 | LV：32,000 L；MV：48,000 L；HV–UV：64,000 L |
| 小型化学反应釜 | 2 / 2 | 3 / 2 | 各档均为 16,000 L |
| 小型离心机 | 2 / 6 | 1 / 6 | LV：32,000 L；MV：48,000 L；HV–UV：64,000 L |

以下截图展示各机型的界面与槽位布局，槽内物品和流体为展示样例，实际配方可在 NEI 中查询。

#### 小型搅拌机

用于混合物品与流体原料，提供两个独立的流体输入槽，方便同时接入不同流体。

![GTM 风格小型搅拌机界面](docs/images/gtm-small-mixer.png)

#### 小型电解机

用于电解分解原料，最多提供六个物品输出槽和六个流体输出槽，多种流体产物可分别存放。

![GTM 风格小型电解机界面](docs/images/gtm-small-electrolyzer.png)

#### 小型化学反应釜

用于执行小型化学反应配方，提供三个流体输入槽和两个流体输出槽，减少多流体配方中的单元周转。

![GTM 风格小型化学反应釜界面](docs/images/gtm-small-chemical-reactor.png)

#### 小型离心机

用于离心分离物品与流体原料，提供六个物品输出槽和六个流体输出槽，便于接出多种分离产物。

![GTM 风格小型离心机界面](docs/images/gtm-small-centrifuge.png)

### 末影水晶发电机

游戏内名称为“末晶谐振器”，提供 LV 至 MAX 共 14 档。利用正上方的稳定末影水晶持续发电，无需补充燃料，适合为 GT 无线电网提供持续供能。

- **持续发电**：运行时不消耗稳定末影水晶，也不产生污染；仅识别本模组的稳定末影水晶。
- **无线供电**：每 20 tick 将产生的 EU 存入机主所属的 GT 无线电网，无需连接电缆。
- **发电功率**：LV 为额定电压的 32 倍，即 1,024 EU/t；其余档位为额定电压的 128 倍，具体数值可查看机器提示。
- **水晶回收**：稳定末影水晶不会爆炸或点燃方块，生存模式下打破后可回收。

稳定末影水晶由 7 个玻璃、1 个末影之眼和 1 个恶魂之泪合成，发电机在组装机中制作，具体配方可在 NEI 中查询。放置机器后，在其上方留出两格空气，手持稳定末影水晶右键机器顶面即可开始发电；移除水晶后停止发电。

![末影水晶发电机与稳定末影水晶](docs/images/end-crystal-generator.png)

实机外观：稳定末影水晶悬浮在末晶谐振器上方，保留旋转与浮动动画。

## 开发文档

- [MUI2 GUI 能力实测与 GTNR 开发指南](docs/mui2-gui-guide.md)：独立客户端截图、控件与同步验证、已知限制、界面组织及实现建议。

## 📜 制作人员与署名

本项目作者：[xyp](https://github.com/ikkkkkkkuuu)。感谢以下开源项目及贡献者提供的代码、资源和实现参考：

| 项目 | 作者 / 贡献者 |
| --- | --- |
| [GT-Not-Good](https://github.com/ikkkkkkkuuu/GT-Not-Good) | GT-Not-Good 贡献者 |
| [GT-Not-Leisure](https://github.com/ABKQPO/GT-Not-Leisure) | GT-Not-Leisure 贡献者；自动提示相关贡献者 LineBroke |
| [GregTech / GT5-Unofficial](https://github.com/GTNewHorizons/GT5-Unofficial) | GTNewHorizons、GregTech / GT++ 贡献者 |
| [Twist Space Technology](https://github.com/Nxer/Twist-Space-Technology-Mod) | Nxer 及贡献者 |
| [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2) / [GTNH 分支](https://github.com/GTNewHorizons/Applied-Energistics-2-Unofficial) | AlgorithmX2、TeamAppliedEnergistics、Ridanisaurus Rid 及贡献者 |
| [AdvancedAE](https://github.com/pedroksl/AdvancedAE) | pedroksl 及贡献者 |
| [AE2AddonLib](https://github.com/pedroksl/AE2AddonLib) | pedroksl 及贡献者 |
| [Flux Networks](https://github.com/SonarSonic/Flux-Networks) | Ollie Lansdell / SonarSonic、BloCamLimb 及贡献者 |
| [Modernity GTNH UI](https://github.com/ModernityGTNH/Modernity-GTNH-UI) / [Dark UI](https://github.com/ModernityGTNH/Modernity-GTNH-Dark-UI) | ModernityGTNH 贡献者 |
| [AE2 Lightning Tech Reborn](https://github.com/AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn) 无线频率卡贴图 | MOAKIEE、CystrySU、gjmhmm8、\_leng、TedXenon、MHanHanBing 等贡献者 |
| [GTNH Beyond the Stars](https://github.com/v3rysp3d/GTNH-Beyond-the-Stars) 贴图 | V3rySp3d |
| Wildcard-Pattern | LeoDreamer |
| LDLib | LDLib 贡献者 |
| [GregTechCEu / GregTech Modern](https://github.com/GregTechCEu/GregTech-Modern) 资源 | GregTechCEu 贡献者 |
| GTL-Enhancedcore 大型熔炉 | S_Fast |

来源版本和文件清单见 [`src/main/resources/META-INF`](src/main/resources/META-INF)。翻译构建逻辑见 [`addon.gradle`](addon.gradle)。
