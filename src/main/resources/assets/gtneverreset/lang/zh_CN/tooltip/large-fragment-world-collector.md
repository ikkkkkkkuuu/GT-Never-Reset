可安装多个碎采维度仓，每仓放入 1 个维度标记；机器会轮流启动各维度配方，并行采集多个维度
编程电路 1–{var:lastOreCircuit} 档选择加权矿石分组，0 档选择特殊配方，{var:firstFluidCircuit} 档起使用钻头采集流体
未指定电路档位时机器自动选择配方，有适用钻头时自动切换至流体采集，并优先使用磨损率最低的钻头
从流体输入仓供入惰性气体可提高矿石与流体产量
开工时按配方时长（{var:gasLitersPerSecond} L/s）一次性消耗气体，自动优先使用倍率最高且存量足够的一种
氖 ×{var:neonMultiplier}、氪 ×{var:kryptonMultiplier}、氙 ×{var:xenonMultiplier}、Og ×{var:oganessonMultiplier}；气体不足的线程按 ×1 运行
未安装维度仓时，将不同维度标记和电路分放于独立输入总线（或通过不同 ME 样板供料），即可同时运行多种采集配方
提高电压不会缩短耗时，增加总输入功率可启动更多采集线程
