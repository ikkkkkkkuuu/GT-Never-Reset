模拟不同维度，提取其中的物质。
{gold:{hr}}
首次成型获得 {var:formationPoints} 点里程碑点数。在升级树免费启用星图后，分别解锁第一条线程和第一档并行，即可开始模拟。
用模拟份数、已完成的不同维度和实际无线耗电获取更多点数，自选线程、并行、加速、节能或超频升级。
并行等级由所有线程共用，每条线程最高 {var:maxParallels} 并行。另可解锁维度勘探调度、氢氦回收和产物富集。
{gold:{hr}}
将{blue:维度展示方块}放入控制器或输入总线，选择对应的鸿蒙之眼配方。
提供多种方块时，空闲线程轮流尝试对应的配方。
成型固定使用粗制一级的{blue:时空压缩力场}、{blue:时间加速力场}和{blue:稳定力场}。
启用星图后可运行 T0 配方。累计完成模拟后，在升级树逐级免费解锁 T1 至 T10。
成功率固定为{green:100%}，每份产出 NEI 列出的全部物品和流体。
{gold:{hr}}
在 {blue:ME 输入仓}标记{blue:氢}和{blue:氦}，开工时从 ME 网络抽取。
燃料或启动电量不足时，每条线程只启动能负担的并行数。
{green:线程氢氦用量}{color_formula: = 各自的单份配方用量 × 实际并行数}
{gold:{hr}}
{yellow:启动电量由机器所有者的无线电网一次性支付}
用输入总线的{color_name:编程电路}选择已解锁的超频档位 {green:OC}（最高 {var:maxOverclocks} 档）。
{green:超频后耗时}{color_formula: = max(1 tick, floor(基础耗时 / {var:overclockFactor}^OC))}
{green:超频后启动电量}{color_formula: = 单份基础启动电量 × {var:overclockFactor}^OC × 实际并行数}
速度和节能升级应用于超频后的数值。
{green:这台机器不输出 {EU}}
