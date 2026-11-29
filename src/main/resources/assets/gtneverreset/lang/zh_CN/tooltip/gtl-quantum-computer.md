给研究站等 TecTech 机器提供算力。

{green:{bold:算力}}
线圈温度和编程电路号各占算力增量的一半。
使用线圈的实际温度，白铜为 {green:{var:minTemperature} K}，永恒为 {green:{var:maxTemperature} K}。
在控制器界面右下角放入编程电路，将{green:编程电路号设为 {var:minCircuit}–{var:maxCircuit}}。
{white:C = {var:minCw} + ({var:maxCw} − {var:minCw}) × (T / {var:maxTemperature} + S / {var:maxCircuit}) / 2}
T 是线圈温度（K），S 是编程电路号。C 以 CW/t 计，向下取整。
{green:1 CW/t = {var:computationPerCw} GTNH 算力/t}

{gold:{bold:无线供电}}
电费从控制器所有者的无线电网扣除。
{white:log10(E) = A × C + B}，其中 A ≈ {var:energyCoefficient}，B ≈ {var:energyIntercept}。E 向上取整，单位为 EU/t。
理论下限为 {var:minCw} CW/t、{var:minEnergy} EU/t，满档耗电 {yellow:{var:maxEnergy} EU/t}。
最低配置为白铜线圈、编程电路号 {var:minCircuit}，产出 {green:{var:lowestSettingCw} CW/t}，耗电 {yellow:{var:lowestSettingEnergy} EU/t}。

{aqua:{bold:冷却液}}
从输入仓消耗极寒之凛冰。每 {aqua:{var:cwPerLiter} CW/t 消耗 1 L/t}。{red:缺电或缺冷却液就停止产出。}

{light_purple:{bold:算力输出}}
{light_purple:有线}  主光学接口、副光学接口和中间的数据线要染成同一颜色。
{light_purple:无线}  输出端装云算力数据服务仓，接收端用同队的云算力数据客户仓，并在客户仓里设置请求量。
