# 样板配方池与跨类型输入总成

快捷编码终端从 GT 的 NEI 配方页导入处理配方时，将该页的 `RecipeMap.unlocalizedName`
写入样板的 `gtnrPatternRecipeMap` 字段。此字段独立于“写入编程电路和模具信息”开关。
重新编辑、倍增和通配符展开保留配方池；通过 NEI 候选原料切换冷却液等替代输入，以及删除副产物时，也保留配方池。
手动替换输入类型或添加不同输出后，不再沿用旧配方池；随后切换 NEI 候选原料不会恢复已失效的配方池。
手动填写且没有导入来源的配方不猜测配方池。

上传列表中的“按名称”表示终端未识别到目标机器，改用供应器的自定义名称推荐。“你的选择”单独标记此前选过的目标。
对于小型直接流体配方，名称匹配要求包含完整机名，例如“小型化学反应釜”或“HV 小型化学反应釜 2”。
只共享“（直接流体）”、英文“(Direct Fluids)”或“Small”的其他机器不会因此入选。

“超级跨配方类型样板输入总成 (ME)”继承电路样板总成的独立缓存、虚拟电路和模具。
只有新总成的库存启用按样板选择配方池；普通及电路总成仍使用控制器当前模式，单方块推料不参与跨池路由。
未携带配方池的样板按控制器当前模式加工，未知、损坏或机器不支持的配方池保留原料，不能退回其他池误加工。
相同输入输出但配方池不同的通配符展开结果拥有不同标识。

## 共享供料与跨配方线程

电路总成与跨配方总成共用供料标记。样板中已列出的物品、流体和实际投递的同类原料由该槽单独提供，
共享库存只补充其他成分。例如，样板投递 1 个铁锭，共享供料标记了铁锭，网络中另有 15 个，
单耗 1 个铁锭的配方仍只加工 1 份。同槽多次投递可以累积。通用联合工厂等跨配方机器还会保留样板指定的冷却液，
不会因共享库存里某种替代冷却液更多而改用它。大型矿石处理机只处理或转送样板实际投递的物品。

当网络提供了共享原料时，总成暂存样板槽和本地备用库存的扣量，核对物品、流体合计的提取电量，
成功从 ME 提取后才更新本地数量。GTNR 配方线程机器在提取失败时撤销本次启动，恢复原有配方锁，
已在运行的任务继续加工。恢复线程仓导致总需求超过供电时，控制器按槽号依次让供电可满足的任务运行，
其余保留进度，等待供电恢复或其他任务完工。重新读档会保留动态超频和降档所需的参数。

一次配方扫描可以分多个 tick 完成。输入总成、顺序、库存版本、模式、配方锁和可用功率保持不变时，
扫描结束后跳过已确认无配方或供电不足的总成，继续检查普通输入。输出堵塞等需要实况判断的情况仍会重试。

### 短配方如何轮换

GTNR 多方块先结算已经完成的任务，再用空出的线程和功率启动新配方。1 tick 的任务在下一刻就能交付，
界面上同时可见的任务数取决于当刻的投料、供电和启动时间。可以通过 Waila 的“运行线程”以及各产物的
累计交付量判断机器是否在轮换。长配方可以跨多个游戏刻逐步占满线程。

全部输入总成和镜像都能识别物理槽位时，控制器记住仓序和槽号。前面的槽耗尽或重新补料时，
后面的样板仍能按顺序获得机会。若先启动的订单使另一份订单因余电不足而失败，下一轮优先重试首个
因此受限的槽。镜像保留原有正序或逆序。同一主仓只遍历一次。混接外部总成时沿用库存枚举和去重。

跨配方池控制器只连接一个直连跨配方总成、有至少 64 个活跃槽且至少一半上次未找到配方时，
优先检查尚未失败或刚补料的槽。每四轮保留一次按全部活跃槽轮换的首试机会，避免长期遗漏旧槽。
跨刻扫描期间如果活跃槽位发生变化，首个新订单启动后按当前尚未检查的槽位继续分批处理，
避免沿用之前的剩余次数而退回整仓复查。每次启动仍以实时库存、配方锁、供电和输出条件为准。

`config/GTNeverReset/machine.cfg` 中的 `gregtech.recipeThreadFillBudgetMicros` 默认为 1,000 微秒。
使用共用线程调度的机器在所有维度合计每服务端刻共用这 1 毫秒。调度器根据近期有实际交付尝试时的任务推进与交付耗时最多预留
三分之一，按请求数量和等待顺序分配余量。轻载机器提前结束时，下一刻可参考其实际耗时把空余时间
分给繁忙机器。已经开始的配方检查和扣料会完整执行，已有任务的推进和交付不受启动预算阻止。

## 总成名称和镜像

新总成顶部提供固定宽度的配方池下拉栏，选项取自所连接控制器声明用于 NEI 的可用配方池。
选择配方池会设置 AE 接口终端中的名称，并限制快捷编码终端向该总成推荐的样板类型。显式选择会替换已有的手动命名，
选择结果随存档保存。下拉栏不改变机器的加工模式，也不会给未标注配方池的样板补写类型。
未连接控制器时不显示过期选项，重新连接后恢复仍有效的选择。列表不完整的控制器仍按样板自动切换模式。
下拉栏直接复用 GTNRLib 的 `ScrollingDropdown`，与样板通配符界面一致。每个选项沿用顶部按钮的主题材质，
带完整边框和悬停效果；选项之间有细分隔线，超长名称在固定栏位内横向滚动。

工具栏的“自动分配名字”按钮在服务端为已连接控制器上的跨配方池总成批量选择显示名称。
总成按坐标排序，按控制器声明的配方池顺序循环分配，例如两个配方池、四个总成依次分为 A、B、A、B。
同一主仓的多个镜像只计算一次，镜像沿用主仓名称；共享主仓只命名一次，其他控制器继续分配尚未覆盖的名称。
普通总成、电路总成、过期关联不参与；不会沿其他总成的连接继续扩展到无关控制器。
批量命名会替换参与总成已有的手动名称，保存配方池 ID，由客户端按当前语言显示；加工模式和缓存内容保持原样。

“超级跨配方类型样板输入镜像 (ME)”为新总成的专用镜像，共享主仓的样板、原料缓存和产物输出缓存。
只有镜像接入控制器时，总成的下拉栏也能读取其配方池；多个连接提供的配方池会去重合并。
镜像由电路样板输入镜像、2 个 LV 电路、2 块铝板在装配机中以 24 号编程电路升级，耗时 5 秒、32 EU/t。

普通、电路、跨配方池三类输入各自使用对应镜像，不再跨类型绑定。
这只限制镜像与主仓之间的绑定，不限制不同类型的总成或镜像安装在同一台多方块上。
数据棒、复制粘贴、NBT 恢复及已缓存的连接都检查镜像类型；失败的重新绑定不覆盖已有合法连接。
旧存档中的跨类型镜像连接不再生效，需要更换对应镜像；主仓内的样板和原料不因连接失效而删除。

![新总成的配方池下拉栏与选项分隔线](images/pattern-recipe-routing/selector.png)

快捷编码终端按样板的配方池标记判断可用模式。无标记的样板只能使用控制器当前模式，未知或损坏的标记不会回退到当前模式。
通用联合工厂等 GTNR 跨配方机器可直接选用支持的配方池，已锁定配方时还需匹配锁定的配方池与产物。
原生多模式控制器仅在具有 GT 加工逻辑、允许切换且未启用配方锁定时尝试自动切换。
终端在同一轮查询的单个时间片内复用同一控制器对同一目标配方池的探测结果，上传前重新核对。
查询不执行机器的原料扣除和加工准备，实际开工时仍需满足配方及结构条件。

原生控制器的跨池处理通过 `nextMachineMode` 和 `setMachineMode` 逐一探测机器的原生模式，再以 `getRecipeMap` 确认实际配方池，
不要求机器重写 `getAvailableRecipeMaps`，也不维护按名称匹配的机器白名单。该列表只用于 NEI 催化剂和下拉栏，
机器可以只报告当前模式而不影响路由。检查目标配方前重新运行原生参数准备，保留目标模式的电压、并行、速度、
耗电及配方校验。完成或失败后恢复原模式及处理参数。配方锁定期间不自动切换到其他模式。
临时探测和模式恢复会跳过 GT 模式切换引起的即时配方复查及总成名称刷新。手动切换模式及真实投料仍会触发复查。
电路装配线还执行目标模式的印刻和长度前置检查。

路由在机器入口以 GT `ProcessingLogic` 类型调用样板缓存、加工和清理时进入，随后仍调用机器的原有虚方法。
因此，第三方重写这些方法、或在调用父类加工前读取模式参数，也能共用同一条路由。
调用桥只按 GT 方法签名匹配，类加载时处理一次；没有模组版本表、机器白名单、逐 tick 反射或私有字段探测。
ASM API 在初始化时按当前运行环境选择，兼容 Java 8 Forge 的 ASM 5 和现代启动器的新版 ASM。
原有基类钩子保留，供直接调用继承方法的代码使用；嵌套进入父类不会重复路由。

适配范围是通过 GT `ProcessingLogic` API 加工、并通过模式方法读写状态的机器，并非任意声明多个配方池的控制器。
模式可以由机器自己的字段保存，只要 `getMachineMode`、`nextMachineMode`、`setMachineMode` 与
`getRecipeMap` 一致；切换失败或抛出异常后仍恢复原模式。探测尊重在 `nextMachineMode` 内自行推进模式的实现，
并识别拒绝切换或归一化到其他编号的控制器。`getAvailableRecipeMaps` 只描述 NEI 催化剂，不参与判定机器是否可路由；
不完整或过期的列表不会阻止按原生模式选择。普通输入、普通及电路总成继续调用原逻辑。
研究站的专用研究流程、由输入电路选择内部流程的机器，以及绕过上述接口的第三方实现，
不能仅凭配方池列表接入。机器进入处理流程前执行的原有前置检查仍然生效；
例如电路装配线在当前模式下的印刻或长度要求也需要满足。
完全隐藏的模式状态、独立加工引擎，以及加工流程外依赖模式的特殊前后处理不作自动兼容保证。

## 验证

独立服务端的共享供料回归使用带普通储能单元和存储元件的 ME 网络，覆盖同种原料、提取电量不足、
旧任务和配方锁保留、补电重试及矿处直通。配方候选回归覆盖 540 槽分段扫描、库存和模式变化、功率变化、
普通输入回退、替代冷却液、物理槽增减、缺电重试和补料后重新选槽。两者使用测试配方及预置机器参数。
另用可控时钟验证全服启动预算、排队超时、轻重负载切换和交付预留。

```powershell
.\gradlew.bat checkRecipeThreadFillBudgetContracts
.\gradlew.bat -I src/qa/resources/run-machine-stress.init.gradle '-PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/PatternSupplyThreadChecks.java' -PbenchOutput=build/pattern-supply-thread-qa :runServer25 --no-configuration-cache
.\gradlew.bat -I src/qa/resources/recipe-candidate-cache-qa.init.gradle :runServer25 --no-configuration-cache
```

在 Windows 开发环境运行：

```powershell
.\gradlew.bat -I src/qa/resources/circuit-pattern-qa.init.gradle :runClient17 --no-configuration-cache --console=plain
.\gradlew.bat -I src/qa/resources/cross-recipe-selector-qa.init.gradle :runClient17 --no-configuration-cache --console=plain
```

夹具使用 `build/circuit-pattern-qa/run` 下的独立游戏实例，通过游戏内事件执行断言。
启动脚本静音，并将测试窗口透明、点击穿透和隐藏任务栏；不对正常游戏实例进行操作。
结果为该目录下的 `result.txt`，通过时保存 `screenshots/circuit-pattern.png` 和 `screenshots/cross-recipe-mirror.png`。
`src/qa` 不进入发行包。

覆盖快捷终端编码和重新编辑、网络载荷往返、通配符展开及倍增、电路模具和单方块推料回归，
以及真实原生控制器的打包/拆包连续加工、缓冲区存档重载、错误配方池不消耗原料、配方锁定、
精密装配机结构等级校验、巨型蒸馏塔目标模式速度与耗电对照。
夹具还检查无效配方池探测不会再次预约检查，真实投料通知与手动切换仍生效。终端推荐测试直接调用服务端评分流程，
对照原生打包机与通用联合工厂的已标注、无标注、配方锁定及失效配方池场景。
镜像测试覆盖三类主仓与镜像的 3×3 绑定矩阵、数据棒与复制粘贴、存档及旧连接恢复，
并验证原生打包机同时使用普通总成、电路总成及跨配方池镜像，连续完成四份配方。
用专门的结构夹具覆盖六种总成/镜像的 36 对组合，确认 GT 和 TT 公共结构入口允许不同类型共存；
它验证公共校验流程，不替代每台机器完整结构的逐一搭建测试。
另遍历测试实例已注册的多模式控制器检查配方池选择和模式恢复；该遍历不是所有机器完整结构加工测试。
覆盖使用私有模式字段、会修改状态的 `nextMachineMode`、只报告当前模式的 `getAvailableRecipeMaps`、
加工前读取模式参数、完全重写缓存/加工/清理方法的夹具。
核对自动切换与手动切换的耗时、EU/t、耗料、产出，以及清理和异常后的模式、参数恢复。

第二个夹具使用独立的客户端和服务端总成实例打开真实 GUI，通过控件事件选择选项并验证 C2S/S2C 同步。
覆盖候选数量、接口终端命名、保存重载、控制器更换与断开、重新打开、长文字裁剪及 GUI 缩放 1/2/3。
自动命名通过真实按钮事件验证多总成同步，覆盖重复镜像、共享主仓、无关控制器、普通及电路总成排除、
坐标排序、循环分配、名称持久化和重复点击；另对 133 个总成连续分配 32 次并核对每个显示名。
结果及截图位于 `build/cross-recipe-selector-qa/run`。

压力测试使用同一隔离启动脚本，加上 `-PpatternStressTest=true`：

```powershell
.\gradlew.bat -I src/qa/resources/circuit-pattern-qa.init.gradle -PpatternStressTest=true :runClient17 --no-configuration-cache --console=plain
```

覆盖 8 类原生控制器的 16 组机器/配方池组合，24 个消费者共用 8 个满装 540 张样板的总成。
每组运行 6 轮重复投料、交替配方池、双镜像共享和中途 NBT 重载，另验证超过 32 位数量的缓存。
输出在 `build/pattern-recipe-stress-qa/run`：`result.txt`、`stress-summary.txt`、`stress-metrics.csv`、
`stress-operations.csv` 及 `screenshots/pattern-stress.png`。
实测数据、峰值来源和覆盖边界见[压力测试报告](pattern-recipe-stress.md)。

真实附属模组测试复用该压力夹具，添加 `-PpatternAddonTest=true`：

```powershell
.\gradlew.bat -I src/qa/resources/circuit-pattern-qa.init.gradle -PpatternAddonTest=true :runClient17 --no-configuration-cache --console=plain
```

先在 `build/addon-pattern-qa/dependencies` 放入 GTNL、TST 和 GTNLLib 的开发版 JAR（文件名以 `-dev.jar` 结尾）。
本次测试样本为 GTNL `0.2.7-rc2.1`、TST `0.8.0`、GTNLLib `1.1.3`；版本只用于记录可复现环境，
生产适配代码不识别这些版本。启动脚本为测试实例补充运行依赖，不改变主项目发布依赖。

夹具覆盖 `LargePacker`、`LargeBrewer`、`GT_TileEntity_MagneticDrivePressureFormer`、
`TST_ManufacturingCenter`，调用真实控制器的完整 `checkProcessing` 入口。
每个配方池均单独比较手动模式和自动模式的耗时、EU/t、并行、扣料和输出；另检查制造中心的核心等级校验。
仍使用专用测试配方和预置结构参数，不代替完整多方块搭建、逐 tick 完工和 AE 网络回收测试。
报告和截图位于 `build/addon-pattern-qa/run`，文件名与原生压力测试相同。

可编程舱室共存回归在 `build/proghatches-qa/dependencies` 放入一个 `programmablehatches-*-dev.jar`，运行：

```powershell
.\gradlew.bat -I src/qa/resources/circuit-pattern-qa.init.gradle -PpatternProgrammableHatchesTest=true :runClient17 --no-configuration-cache --console=plain
.\gradlew.bat -I src/qa/resources/circuit-pattern-qa.init.gradle -PpatternProgrammableHatchesTest=true -PpatternAddonTest=true :runClient17 --no-configuration-cache --console=plain
.\gradlew.bat -I src/qa/resources/circuit-pattern-qa.init.gradle -PpatternProgrammableHatchesTest=true -PciServerTest=true :runServer --no-configuration-cache --console=plain
```

第一条命令使用 `build/programmable-hatches-pattern-qa/run` 独立实例；第二条同时加载 GTNL/TST，
使用前述附属模组压力夹具。第三条验证 Java 8 独立服务端启动及退出。
测试依赖只进入隔离实例，不加入发行依赖。
调用桥在 late loader 中注册，并从 Mixin 的元数据预转换中排除，保证其他模组先完成原调用点的注入。
它不按可编程舱室的版本或类名分支，也不关闭其概率追踪注入。
