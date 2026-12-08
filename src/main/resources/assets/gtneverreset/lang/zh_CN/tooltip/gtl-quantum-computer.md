为研究站等 TecTech 机器提供算力

{green:{bold:算力}}
线圈温度（白铜 {green:{var:minTemperature} K} 至永恒 {green:{var:maxTemperature} K}）与编程电路号各占一半权重，越高产出越多
在控制器右下角放入编程电路，{green:将编号设为 {var:minCircuit}–{var:maxCircuit}}
最低配置（白铜线圈 + 电路 {var:minCircuit}）产出 {green:{var:lowestSettingCw} CW/t}，满配（永恒线圈 + 电路 {var:maxCircuit}）产出 {green:{var:maxCw} CW/t}
{green:1 CW/t = {var:computationPerCw} GTNH 算力/t}

{gold:{bold:无线供电}}
电费直接从控制器所有者的无线电网扣除，耗电随算力呈指数上升
最低配置耗电 {yellow:{var:lowestSettingEnergy} EU/t}，满配耗电 {yellow:{var:maxEnergy} EU/t}

{aqua:{bold:冷却液}}
从输入仓消耗极寒之凛冰，每 {aqua:{var:cwPerLiter} CW/t 消耗 1 L/t}。{red:缺电或缺冷却液时停止产出}

{light_purple:{bold:算力输出}}
{light_purple:有线}  主光学接口、副光学接口和中间的数据线需染成同一颜色
{light_purple:无线}  输出端安装云算力数据服务仓，接收端安装同队的云算力数据客户仓，并在客户仓中设置请求量
