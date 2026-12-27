{gold:一台机器就能完成粒子加速、光刻、束流合成和 BEC 装配}
上方是{white:第一环}的参数，并行数按每条线程计算
按{white:本机的 NEI 配方}投料即可，不用接入粒子束，也不用切换模式
{hr}
{aqua:{bold:逐环扩建}}
手持几个投影仪就显示几环，输入、输出和能源仓室都装在控制器周围
{white:第一环}  可做回旋加速器和靶室的配方，光刻仍需放入对应的掩模
{aqua:第二环}  解锁束流合成，制备粒子所需的时间已算进配方
整机 {white:{var:middleThreads} 条线程}，每条最多 {white:{var:middleParallel} 并行}，速度 {green:{var:middleSpeed} 倍}
{light_purple:第三环}  解锁 BEC 装配，直接输入普通流体，无需制备凝聚态
整机 {white:{var:outerThreads} 条线程}，每条最多 {white:{var:outerParallel} 并行}，速度 {green:{var:outerSpeed} 倍}
首次建第三环，用{white:模压机}做和平执行和冲突诱导机械方块
其余三种 BEC 部件在{white:研究站}完成研究后用{white:装配线}制作
外环损坏时，内环照常工作。需要外环的配方会暂停，修好后继续
{hr}
{light_purple:{bold:纳米蜂怎么放？}}
看 NEI 配方下方的等级，每级准备一只，分别放进{green:纳米蜂群收容总线}
放在收容总线里的纳米蜂{green:不会消耗}，也不用来回更换
如果{white:原料栏}也有纳米蜂，按配方数量放进{white:输入总线}，这部分{yellow:会消耗}
