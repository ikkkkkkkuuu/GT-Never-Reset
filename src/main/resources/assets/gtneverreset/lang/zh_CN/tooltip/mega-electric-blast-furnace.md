线圈决定基础炉温；能源仓合计电压每高于 {aqua:LV} 一级，基础炉温额外提高 {red:{var:voltageHeat} K}
每完成一批配方，炉温永久提高 {red:{var:cycleHeat} K}，可用扫描仪查看当前炉温
炉温达标且输入功率达到配方原始 EU/t 才能开工，高温省电折扣在启动后生效
{hr}
当配方要求温度不低于 {red:{var:discountHeat} K} 时，炉温每高出要求 {red:{var:discountHeat} K}，基础耗电{aqua:减半}
超频前，每份并行至少消耗 {aqua:{var:minEUt} EU/t}
炉温每高出配方要求 {red:{var:perfectOverclockHeat} K}，就有一次有损超频升级为{light_purple:无损超频}
{hr}
白铜线圈配 {aqua:LV} 供电时，初始理论并行上限为 {gold:{var:baseParallels}}
理论并行上限 = {gold:{var:parallelsPerKelvin}} × 炉温(K) × 线圈倍率；实际并行数取决于供电、原料与输出空间
