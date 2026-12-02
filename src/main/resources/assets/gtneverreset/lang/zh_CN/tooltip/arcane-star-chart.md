模拟不同维度，提取其中的物质。
{gold:{hr}}
将{blue:维度展示方块}放入控制器或输入总线，选择对应的鸿蒙之眼配方。
提供多种方块时，空闲线程轮流尝试对应的配方。
{blue:时空压缩力场}须统一等级，等级决定可运行的维度配方。
{blue:时间加速力场}和{blue:稳定力场}固定用最高级，仅用于成型。
成功率固定为{green:100%}，每份产出 NEI 列出的全部物品和流体。
{gold:{hr}}
在 {blue:ME 输入仓}标记{blue:氢}和{blue:氦}，开工时从 ME 网络抽取。
燃料或启动电量不足时，每条线程只启动能负担的并行数。
{green:线程氢氦用量}{color_formula: = 各自的单份配方用量 × 实际并行数}
{gold:{hr}}
{yellow:启动电量由机器所有者的无线电网一次性支付}
用输入总线的{color_name:编程电路}选择超频档位 {green:OC}（0–{var:maxOverclocks}）。
{green:配方耗时}{color_formula: = max(1 tick, floor(基础耗时 / {var:overclockFactor}^OC))}
{green:线程启动电量}{color_formula: = 单份基础启动电量 × {var:overclockFactor}^OC × 实际并行数}
{green:这台机器不输出 {EU}}
