给研究站等 TecTech 机器提供算力。

{green:{bold:算力}}
线圈越高级，电路档位越高，算力就越高。两项各占一半。
白铜线圈按 1 K 算，永恒线圈按 {green:{var:maxTemperature} K} 算，中间按等级均分。控制器放 {green:{var:minCircuit}–{var:maxCircuit} 档}集成电路。
{white:C = {var:minCw} + ({var:maxCw} − {var:minCw}) × (T / {var:maxTemperature} + S / {var:maxCircuit}) / 2}
T 是线圈的有效温度（K），S 是电路档位。C 以 CW/t 计，向下取整。
{green:1 CW/t = {var:computationPerCw} GTNH 算力/t}

{gold:{bold:无线供电}}
电费从控制器所有者的无线电网扣除。
{white:log10(E) = A / C + B}，其中 A ≈ {var:energyCoefficient}，B ≈ {var:energyIntercept}。E 向上取整，单位为 EU/t。
按公式，{var:minCw} CW/t 对应 {var:minEnergy} EU/t。满档耗电 {yellow:10^{var:maxEnergyExponent} EU/t}。
实际最低档（白铜线圈 + {var:minCircuit} 档电路）也约需 {yellow:{var:lowestSettingEnergy} EU/t}。

{aqua:{bold:冷却液}}
从输入仓消耗极寒之凛冰。每 {aqua:{var:cwPerLiter} CW/t 消耗 1 L/t}。{red:缺电或缺冷却液就停止产出。}

{light_purple:{bold:算力输出}}
{light_purple:有线}  主光学接口、副光学接口和中间的数据线要染成同一颜色。
{light_purple:无线}  输出端装云算力数据服务仓，接收端用同队的云算力数据客户仓，并在客户仓里设置请求量。
