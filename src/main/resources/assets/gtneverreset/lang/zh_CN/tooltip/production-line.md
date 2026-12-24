在工序页用 NEI 的 + 依次加入配方，或把机器主机和原料样品放进输入端检测
每批执行次数就是该工序的并行数。三道工序设为 1、1、3 时，总并行为 5
{var:plans} 套锁定方案可同时运行，各自拥有 {var:threads1} / {var:threads2} / {var:threads3} 条线程，整机最多 {var:totalThreads1} / {var:totalThreads2} / {var:totalThreads3} 条
每套方案独立检查工序和并行上限，编号只决定编辑哪套方案，单套缺料不阻塞其他方案
核心 I / II / III 逐圈解锁加工槽。模块按机型分级，II 级包含 I 级能力，详细清单见内置手册
每套工序上限 {var:steps1} / {var:steps2} / {var:steps3}，基础总并行上限 {var:runs1} / {var:runs2} / {var:runs3}
扩容 I / II 将工序上限设为 {var:capacitySteps1} / {var:capacitySteps2}，总并行上限设为 {var:capacityRuns1} / {var:capacityRuns2}
概率物品按期望合计取整，整线抵消中间产物，零消耗催化剂与循环返料无需常驻
功率为各工序 EU/t 之和，基础耗时按工序并行折算后相加。有线依次不超频、普通超频、无损超频
核心 II 起支持高电流仓。核心 III 可同时安装能效、扩容和供电模块，能效 I / II 节电 10% / 20%
供电 I 解锁激光能源仓。供电 II 从机主 GT 无线电网预付整批电量，无需能源仓
无线耗时取基础 tick 数的五次方根，向下取整，最短 10 tick。缺电不扣料
锁定后可背包快写样板，或在机器空闲时从输入总线取样板、筛选产物，100 tick 后从输出总线取回
