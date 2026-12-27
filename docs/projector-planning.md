# 腕臂式全息投影终端 · 工程规划

## 开启与获取

普通客户端和服务器首次安装时默认不注册投影仪。要使用它，在双方的 `config/GTNeverReset/item.cfg` 中找到 `tools`，改为 `B:enableMultiblockProjector=true` 并重启。开发环境首次生成该字段时默认为 `true`。已经保存的显式设置优先。关闭注册后，已有订单仍会进入取消与退料流程。

在 LV 组装机放入 1 个 StructureLib 全息投影仪、1 个 LV 传感器、1 个 LV 发射器、4 个钢板、4 个钢螺丝、2 个 LV 电路，加入 144 mB 焊锡合金，耗时 10 秒。配方和物品共用注册开关。

## 选机与摆放

1. 手持右键打开界面，也可以佩戴在万能饰品槽并设置快捷键。支持拖入 NEI 控制器和按拼音查找。右键列表行收藏或取消收藏，列表另显示最近使用的 5 台机器。
2. 开启投影后准星决定位置，右键锁定。工程规划的场地页可为 X、Y、Z 分别选区块边界、区块内居中、跨区块居中或自由移动。可拖动预览中的轴条，也能按整个阵列计算最少占区。设置页可调射程、主题、界面及悬浮面板缩放。拖动悬浮面板标题可移动面板。
3. Ctrl+Z 和 Ctrl+Y 在最近 100 步摆放历史间切换，包含朝向、位置、吸附和阵列参数。已放进世界的方块需用施工撤销。配料和仓室编辑不随摆放回退。
4. 在预览中从任一轴的两端切入，Ctrl 配合加减可以框选连续多层。材料页点击材料行可在预览中定位，再点一次取消。仓室页按类别展开，同类批改和阵列按副本设置均可用。锁定后对可编辑位置按中键可修改该位置。
5. 诊断页按副本编号列出问题。点击诊断行定位到具体格子或控制器，机器报告的错误坐标还可同时在世界和预览中标出。投影每 600 tick 复查一次，方块变化时也会更新。

## 扫描与蓝图

- 手持投影仪，潜行右键现有控制器。服务器用实际结构与模拟结构重合的位置估算尺寸，并从现场读取仓室、可选方块和可确认的等级。扫描过程中留在机器附近，保持原物品和方案。完成后锁定到机器，再次潜行右键同一控制器可解锁。未成型、混用等级、空缺或尺寸不唯一时要复核方案。
- 工程规划的蓝图页保留独立的手动扫描流程。点“扫描准星所指控制器”，逐项核对后点“采用扫描结果”。可用六个本地槽位保存机型、朝向、参数、仓室和阵列，覆盖时需再次确认。文件位于当前实例的 `config/GTNeverReset/blueprints/`。载入时解除锁定，不继承原施工位置。
- 部分外部结构来自 StructureLib 已注册的控制器。植物魔法魔力附魔台以青金石块作为未激活的中心，装好后仍需玩家激活。

## 血魔法仪式

1. 在选机页搜索“血魔法”、仪式名称或注册键，也可从 NEI 拖入主仪式石筛选列表。每个仪式都能单独收藏、保存蓝图和旋转到东南西北四个方向。参数页列出仪式推测杖的最低等级、每套基础 LP 用量和各类仪式石的数量。鼠标悬停在预览里的仪式石上可查看符文类型。
2. 生存模式准备 1 块主仪式石和所需的普通仪式石，把能刻写所需符文的仪式推测杖放在背包中。优先使用绑定自己的杖，使用未绑定的杖时会绑定到自己。每新放一块外围仪式石默认消耗 100 LP，主石和已有的正确位置不收费。施工前检查缺口和灵魂网络余额，LP 不足时不会用生命值补足。撤销或拆除不返还 LP。
3. 搭建完成后，由玩家自行激活仪式。潜行右键已搭好的主仪式石可以读取布局。扫描只检查已加载的方块，若匹配多个不同布局则不自动选择。旋转对称的布局按血魔法的第一个匹配方向显示。

列表来自本地血魔法注册表，适用于以主仪式石为中心、由普通仪式石及其符文组成的多方块仪式。服务器按自己的注册表重新生成布局。禁用的仪式以及使用不完善的仪式石的单方块仪式不列入此列表。

## 神秘时代注魔祭坛

1. 在机器页搜索“注魔祭坛”或“符文矩阵”，也可以从 NEI 拖入符文矩阵。投影锚点是顶部的矩阵，中央奥术基座在它正下方两格。
2. 在参数页选择外围基座数量和稳定蜡烛数量。外围基座默认 12 个，可选 0 至 32 的偶数，按中心对称摆放。第 17 个起使用外圈。蜡烛默认关闭，可选 16、32 或 64 根白色油脂蜡烛。每根蜡烛自带一块奥术石砖作底座。
3. 核心需要 1 个符文矩阵、1 个中央奥术基座、4 块奥术石块和 4 块奥术石砖。外围基座、蜡烛和蜡烛底座另外计入材料页。3×3×3 核心中其余 17 格需留空。预览中的成型标记表示设计符合原版激活条件，现场障碍仍需处理。
4. 搭好后，完成注魔研究的玩家需用法杖右击符文矩阵。原版负责研究检查、Vis 扣除和立柱转化。投影仪不提供研究、不代扣 Vis，也不会直接生成激活后的柱子。

潜行右键符文矩阵或使用蓝图页扫描，可读取符合上述布局的未激活和已激活祭坛。扫描需要附近区块已加载。旋转后完全重合的布局会选取等效朝向。自定义散放的基座、基座中的物品和任意稳定物布置不会作为蓝图复制。附近其他祭坛的基座也可能影响识别及实际稳定性。

投影仪会把转化后的完整立柱视为已就位。注魔过程中，投影仪会停止施工、拆除和撤销，待注魔完成后可重新操作。拆除时保留已转化的立柱和存有物品的基座。需要完整撤销时，建议在法杖激活前清空基座并撤销。

## 林业蜂箱组

1. 在机器页搜索“蜂箱组”或“Alveary”，也可从 NEI 拖入普通蜂箱组或林业功能组件。投影以中层正中心为锚点。默认用 27 块普通蜂箱组搭成实心的 3×3×3 方体，再用 9 块下半橡木台阶封顶。
2. 点选预览中的方块，或在组件页用左右箭头选位置。底层 9 格和中层外围 8 格可以逐格换成克隆盒、风扇、加热器、保湿器、稳定器或滤网。每个功能组件替代一块普通蜂箱组。顶层和正中心固定为普通组件，入口由林业成型时生成。
3. 在参数页选择屋顶默认木种可统一替换全部台阶。要混搭木种，先设置默认木种，再点选单个屋顶格子修改。投影锁定后也可对可编辑位置按中键单独更换。支持原版六种木台阶，以及林业认可、可由物品和物损值复现的其他下半木台阶。
4. 顶层外围的 5×5 方框共 16 格，需保持通风。玻璃可以保留，不透明方块会阻止施工。相邻的蜂箱组需留出间距，避免被林业连接到一起。材料页按方案统计实际组件和台阶，可通过 ME 供料。
5. 对已成型蜂箱组的任意一个组件潜行右键，可对齐到正中心并读取组件与屋顶；蓝图页也能扫描。再次施工会把已成型的入口认作普通蜂箱组。扫描不复制蜜蜂、物品、流体或权限。无法复现的附属组件、依赖 NBT 的台阶及未加载完整的结构不会被保存成错误布局。

施工、拆除或撤销之前，请先清空蜂箱组和各组件的库存、蜜蜂、待生成的后代及保湿器中的流体，并确认有操作权限。已放置的功能组件若需更换，请先安全拆下旧组件再按方案补建。

## 材料与施工

- 可在 ME 安全终端编码投影仪。绑定后只使用指定网络，访问仍需安全权限和供电。未绑定时沿用随身无线终端，重复的网络只计一次。施工距离与访问网络的范围分别判断。
- 材料页按现场缺口显示库存和可识别的在途合成。点击一键合成只下单，按住 Shift 可将已就位部分也计入需求，可用库存仍会扣除。选择“备齐后建造”则要求材料齐全，再次检查原方案、地点、权限和可放置性。
- 普通搭建缺料时尝试下单。若无法备齐，`partialBuild` 决定是否用现有材料部分施工。需要整套材料齐全才施工的服务器可以关闭此项。放置失败的材料退还，拆除退料空间不足时会暂停。
- ME 订单保存于世界数据。建造订单接收的成品单独保管，开工时交给原有的材料预扣流程。CPU 忙时排队等待最多 36,000 tick，按 20 TPS 约 30 分钟。点停止会取消关联任务并退还已接收的物品。网络和背包都没有空间时保留待退物品。
- 机器成型后会暂时隐藏的结构位置通过服务端核实。普通清障保留带方块实体的障碍物，Railcraft 临时残热占位除外。灌液前检查外壳，拆除时若液体无法清除则保留外壳。

## 规模与负载

`config/GTNeverReset/machine.cfg` 下的 `projector` 分类提供施工开关、距离、总格数、共享时间预算、按负载调整、每刻放置与拆除数量、光照调度及部分施工设置。预览模拟最多 400 万格，施工默认最多 250 万格（可调至 400 万），按所有副本和必要空位计入，重叠格子的实际用料去重。水平每边最多 1024 格，高度不超过 256 格，包围体积最多 134,217,728 格，阵列最多 64 台。限制值不保证客户端内存或帧率。

模拟器为长结构记录遍历中断位置，并在必要时重选模拟高度。大型施工按区块排序，光照工作线程只处理快照，世界变化、权限检查和实际光照写入都留在服务端主线程。搭建和拆除动画沿用原有实现。

## 核对扫描结果

- 蓝图页的手动扫描只读取客户端已加载的方块和仓室型号。机器库存、内部配置、配方和网络绑定不会写入蓝图。
- 同一通道所有格子都能识别且等级一致时，报告预选该等级。混用不同等级、缺块或未加载时，报告会保留各等级的数量，并标出未识别的位置。点击目标等级，或在“其他可用等级”中选择。未确认的通道会阻止应用。
- 例如 16 块线圈中有 15 块一级和 1 块二级，可以选择一个统一等级生成设计，也可按坐标修正实物后点“重新扫描”。选择只影响蓝图，不会更换世界中的方块。
- 点击“放弃扫描，保留当前方案”或离开蓝图页即可取消。采用结果后得到一份未锁定的单机方案，需重新选址。尺寸可变的机器请先选好对应型号，设定长度、层数或圈数后再扫描，并在参数页复核尺寸。

## 开发验证

运行下列命令时使用项目独立测试客户端。使用隔离测试目录和游戏内夹具，客户端截图保存在各自的测试目录。另有专用服务器测试覆盖物品注册、扫描、超大模拟、清障与流体。

```powershell
.\gradlew.bat -I src/qa/resources/projector-dedicated-server-qa.init.gradle -PprojectorDisabledChecks :runServer25 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-dedicated-server-qa.init.gradle -PprojectorHatchFacingChecks :runServer25 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-dedicated-server-qa.init.gradle -PprojectorWithoutBloodMagic :runServer25 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-dedicated-server-qa.init.gradle -PprojectorSimulationChecks :runServer25 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-dedicated-server-qa.init.gradle -PprojectorConstructionActionChecks :runServer25 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-dedicated-server-qa.init.gradle -PprojectorFluidGenerationChecks :runServer25 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-creative-qa.init.gradle -PprojectorSurvivalChecks :runClient17 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-creative-qa.init.gradle -PprojectorBloodRitualChecks :runClient17 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-creative-qa.init.gradle -PprojectorInfusionChecks :runClient17 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-creative-qa.init.gradle -PprojectorAlvearyChecks :runClient17 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-creative-qa.init.gradle -PprojectorPinnedGridChecks :runClient17 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-creative-qa.init.gradle -PprojectorMaterialCraftingChecks :runClient17 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/projector-creative-qa.init.gradle -PprojectorSupplyChecks :runClient17 --no-configuration-cache
```

在上述专用服务器关闭注册测试的命令中，先追加 `-PprojectorRefundPhase=save`，待进程退出后再以 `-PprojectorRefundPhase=restore` 代替，即可复用同一个测试世界验证订单库存跨重启退料。测试中使用模拟的 70 个红石库存，分别核对背包满、腾出两个槽位和后续多次检查的余额。该用例不覆盖正在运转的 ME 合成 CPU 跨进程恢复。
