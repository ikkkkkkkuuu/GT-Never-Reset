# GTNRLib 动画 API 0.1.26

## 第一人称默认动作

在已有 GTNH 常规前置（GTNHLib、ModularUI2、Baubles）的 1.7.10 实例中，只需安装 GTNRLib。首次进入世界即启用内置动作，不需要 GT-Never-Reset、HMI JAR、Punchy! 资源包或手动重载。装有 GregTech 时，库会启用 GT 手动扳手、剪线钳和螺丝刀。多人游戏的服务端也装 GTNRLib 后，会在操作成功时通知玩家播放。

从 Mods → GTNRLib → Config 关闭“第一人称手臂动画”，立即恢复原版手臂和持物表现，无需重启或重载资源。对应 `config/GTNeverReset/GTNRLib/gtnrlib.cfg` 的 `client.enableFirstPersonAnimations`，默认为 `true`，只影响本机。它同时控制内置动作、导入的动画包和物品动作绑定；重新开启后继续使用已加载的动画资源。原有 `builtInFirstPerson` 仅决定资源重载时是否加载内置动作。

空手出拳、剑的地面连击和空中挥砍、镐和其他采掘工具、双手拉弓与松弦、进食、饮用和换物都使用同一个播放器。它分别求主手、物品和辅助手的姿势，再按当前握点合成呼吸、步态、转头滞后和垂直惯性。起跳后仍能挥剑、挖掘或拉弓，收招时回到角色当时的移动姿势。同一帧重复绘制不会重复推进运动。辅助手可参与持弓及双手工具动作，默认持物来自 1.7.10 的主手槽。

### 腕臂式全息投影终端

安装并启用 GTNR 的投影终端后，主手选中它，或将它放入万能饰品槽。空出主手时也能检视佩戴的终端。按默认检视键 `I`，右臂会抬起翻腕，左手空闲时会轻触腕侧。两侧导轨打开，夹爪滑开，晶体上方显示所选多方块的蓝色缩略轮廓。按键沿用 GTNRLib 的“检视手持物品”设置。

腕上按比例显示单台机器的轮廓。每个方向最多保留 12 格，省略材质和仓口细节，大型结构的细小孔洞可能合并。界面打开时优先显示当前编辑的方案。未选机器或结构尚未就绪时，只显示扫描环。完整结构仍在投影界面和世界中查看。

右键仍直接请求打开原界面。跟随时前伸，锁定和锚定时收腕并亮起琥珀色标记。开屏和检视是本机动作。其他玩家的腕部只复用本机缓存中已有的匹配轮廓，不额外发起结构模拟或发送网络包。背包保留原图标，关闭第一人称手臂动画会同时停用终端的自定义外观。

下载并用支持 WebGL 2 的浏览器打开[离线模型预览](docs/wrist-projector.html)。预览的网格由游戏模型导出，手臂使用示例衣袖。可切换电高炉、装配线和无方案三种示例。修改 `ProjectorGeometry` 后，在仓库根目录运行以下命令更新内嵌网格并检查游戏内动作。客户端测试会在 `gtnrlib/build/projector-open-qa/` 输出电高炉和装配线的占位数据，供核对离线示例。

```powershell
javac -encoding UTF-8 -d gtnrlib/build/export gtnrlib/src/main/java/com/xyp/gtnrlib/client/render/animation/ProjectorGeometry.java gtnrlib/scripts/ExportProjector.java
java -cp gtnrlib/build/export com.xyp.gtnrlib.client.render.animation.ExportProjector
.\gradlew.bat -I gtnrlib/scripts/projector-arm-qa.init.gradle :runClient25 --no-configuration-cache
```

### 检视与物品动作

第一人称主手拿着方块时，按一次 `I` 可以检视。右臂绕肩部抬起，把方块托到面前翻面。左手空闲时，右手把方块抛给左手，左手接稳后再抛回右手，随后回到握持姿势。可在“选项 → 控制 → GTNRLib”修改“检视手持物品”按键。动作在本机播放，切换物品、打开界面或开始挥动时会中断。

切到普通物品、方块或常规单手工具时，物品从画面下方旋转飞入。右手在约 0.4 秒时接住物品，顺势下沉，再回到握持姿势，整段约 0.75 秒。切走时沿用普通收手动作。整个过程只影响第一人称画面，玩家可以直接挥动、使用或检视物品。

切到剑时，右手从右肩后握住剑柄向前拔出，剑尖随手臂向前带出，随后收腕回到正握。剑柄全程留在手中。整段动作约 0.55 秒，攻击、格挡或检视可以立即打断。该动作适用于标准握姿的剑、GT 屠刀和采用兼容渲染器的匠魂长剑等武器。匠魂战斗牌保留原动作。

下表列出各类物品的专属切入动作。副手占用左臂时，弓、锤子和剪线钳跳过双手切入。拉弦、剪合和抛接仅改变本机画面，不会发射箭矢、剪断线缆或消耗物品。地图、鱼竿、腕臂投影终端和未适配的独立第一人称渲染器保留各自的切换方式。

| 物品 | 切入动作 | 关键帧 |
| --- | --- | --- |
| 斧头 | 从右肩后甩到身前，绕握点转半圈，手臂随斧头下沉 | [axe_equip](src/main/resources/assets/gtnrlib/animations/axe_equip.json) |
| 镐子 | 从右侧横向旋入，接住镐柄后向外甩正 | [pickaxe_equip](src/main/resources/assets/gtnrlib/animations/pickaxe_equip.json) |
| GT 手动螺丝刀 | 绕掌转两圈后握紧 | [screwdriver_equip](src/main/resources/assets/gtnrlib/animations/screwdriver_equip.json) |
| GT 手动剪线钳 | 上抛时张开钳口，双手接柄后迅速剪合两次，音效跟随剪合标记 | [wire_cutter_equip](src/main/resources/assets/gtnrlib/animations/wire_cutter_equip.json) |
| GT 硬锤、软锤和匠魂锤 | 从上方落下，双掌接住后下沉再回托 | [hammer_equip](src/main/resources/assets/gtnrlib/animations/hammer_equip.json) |
| GT 小刀、折叠刀和匠魂匕首 | 反握抽出，绕手腕转回正握 | [knife_equip](src/main/resources/assets/gtnrlib/animations/knife_equip.json) |
| 原版弓 | 左手抛弓，右手接住，左手轻拉弓弦再松开 | [bow_equip](src/main/resources/assets/gtnrlib/animations/bow_equip.json) |
| 标准食物 | 手掌两次上送，食物两次腾空后落稳 | [food_equip](src/main/resources/assets/gtnrlib/animations/food_equip.json) |
| 原版书、书与笔、成书和附魔书 | 侧面抽出，打开书封，连续翻三页再合上 | [book_equip](src/main/resources/assets/gtnrlib/animations/book_equip.json) |
| 原版饮用和喷溅药水 | 旋转飞入，接住后瓶内液面逐渐平稳 | [potion_equip](src/main/resources/assets/gtnrlib/animations/potion_equip.json) |

主手拿普通 GT 手动扳手时，按 `I` 会抬起扳手转动，展示扳口两侧。左手空闲时，右手将柄交给左手，左手稳住后抛回右手。抛接沿用手中扳手的材质和既有握点。

主手拿普通 GT 手动剪线钳且左手空闲时，同一按键会让两手举起剪钳，张开钳口，转动展示铰点和刃口，再缓缓合拢一次并回到握持姿势。钳柄和手掌沿用剪线时的握点，实际操作会中断检视并播放对应的剪切动作。

主手拿使用标准持物渲染的剑或镐时，按 `I` 可各自检视。剑先抬起给玩家看剑面，再转到刃口角度。镐斜着抬起，转动展示镐头两端和柄的连接处。两段动作都保持单手持握。

主手拿普通 GT 手动螺丝刀时，按 `I` 可抬手转柄，查看刀尖和刀杆。神秘时代的法杖、长杖和权杖可用同一键转看杖端及当前安装的核心。

主手持匠魂弩、左手空闲时，按 `I` 可双手翻看弦和箭槽。装填完成的弩会展示当前的弩箭，装填中继续播放装填动作。

安装 Backhand 后，左手使用独立的第一人称播放器。副手的握持、移动、挥动、进食、拉弓和换物由副手槽及其使用状态驱动。同一份物品 JSON 绑定可分别在两手播放；在副手播放时，主握手轨道随画面镜像到左臂。例如双手都拿苹果时，哪只手进食，哪只手抬起。副手空闲时遵循 Backhand 的空手显示设置。副手占用左臂时，主手动作让出辅助手。

GT 手动扳手和螺丝刀支持左手握姿，服务端操作确认按使用的槽位播放。双手地图、神秘测量计、需要同时控制两臂的专用模型，以及使用原生专用绘制的物品继续走 Backhand 的渲染入口。未安装 Backhand 时可独立使用主手动画。

- 匠魂弩用右手稳住弩托，左手钩住弦中央，向后拉到卡榫。弦的两端固定在弩臂上，中央随手拉成 V 形，松手取箭时仍扣在卡榫上。左手随后从左下方举箭，快速对槽压入。弦保留当前材质，箭头、箭杆和箭羽来自实际选中的弹药。总装填时间由这把弩决定。射出时弦弹回，双手短促后坐，有弹药就开始下一轮装填。潜行右键可取消装填或卸下弩箭。
- 普通 GT 手动扳手在服务端确认右键操作成功后向准星探出。扳口就位后，手带着扳柄绕扳口转过约 55°，再略微抽开、回到握持位置。单次动作长 0.45 秒，连续成功操作会衔接下一次拧动。
- 普通 GT 手动螺丝刀操作机器、管道（含覆盖板）、中继器或比较器时，服务端确认后播放 `gtnrlib:screwdriver_turn`。右手前送刀尖，沿刀杆拧约 80°，再抽回，整段 0.48 秒。刀头和握柄沿用物品实际材质。
- GT 工程师工具盒用右手握住提手。打开原库存界面或选工具轮盘时，左手托底，右手抬盖并伸进工具盘翻找；关闭时收手合盖。工具盘使用实际存储工具的材质。选出工具后沿用 GT 原有渲染与使用行为。详见[工具盒动画与验证](TOOLBOX_ANIMATION.md)。
- 神秘时代 4 的法杖、长杖和权杖用右手握住尾帽上方的杖柄。装上寒霜核心后，右键施放会带动手腕甩出杖尖。用火焰核心持续引导时，前臂先抬起，再把杖送向目标，手腕带着杖尖划小弧。松开后手和杖一起收回。杖杆、杖端、核心和符文仍由神秘时代按当前物品绘制。
- 普通 GT 手动剪线钳由双手分握两柄。左键向前试剪，右键在服务端确认操作后开合，单次约 0.30 秒。张开时每片钳刃向外转 17°，左右握柄分别带动对侧钳刃，中央铰点单独绘制。两刃相接时由 GT 直接绘制完整的闭合工具。电动和折叠型号沿用通用握姿。更改标准 GT 图标铰点的材质包需要单独适配。
- 工具类型由原版基类、采掘类型和 Forge 矿词判定。库按已安装的模组补充 GT 元工具、匠魂工具和 IC2 电动工具类型。安装 GregTech 后，按物品和元数据识别其材料形态，包括板、粉、杆、箔、齿轮及材料方块。普通材料使用平面握姿，材料方块使用方块握姿，贴图、材质颜色与专用渲染仍取自实际物品。独立安装时仍按 Forge 矿词识别锭。普通 Forge 专用渲染器由提供者绘制；已知工具、显式绑定的动作或模型可进入第一人称播放器。

### 剑和工具如何握在手里

HMI 5.1.1 在第一人称画面中按 `thirdperson_righthand` 提交物品。0.1.23 误用了 `firstperson_righthand`。剑、镐、斧、锄、铲的模型绕 Z 轴的角度因此少了 30°，工具头偏向玩家。0.1.24 使用 1.21.11 对应物品的显示变换，右臂和左臂分别在肩部加上原版的 +0.1 和 −0.1 弧度侧转。弓、钓竿和普通平面物品各自使用源模型的朝向与比例。[1.21.11 显示上下文映射](https://maven.fabricmc.net/docs/yarn-1.21.11%2Bbuild.4/net/minecraft/item/ItemDisplayContext.html#THIRD_PERSON_RIGHT_HAND)

在 60 Hz 下用水平视角静止四秒，测量从握柄指向剑尖或镐头的向量与屏幕平面的夹角。旧版的剑和镐均朝玩家倾斜约 41.1°，HMI 原包同一采样约为 11.1°。工具材质、当前动作和视角会影响屏幕上的轮廓。

为了让旧版贴图的柄穿过拳心，沿柄线横向和厚度方向补了固定的小位移。剑用护手下方的柄，采掘工具用木柄。位移在物品本地坐标中应用，步态、转头、起落和挥动时沿用同一握点。带专属挂点的 GT 扳手和双手剪线钳使用各自的工具模型。

无外部资源包的宿主客户端在同一帧读取手臂模型和 Forge 物品绘制矩阵。拳心取经典手臂末端 4×4×4 皮肤立方体的中心。按 16×16 物品纹理计算，静止时剑（钻石）、镐、斧、铲、锄（铁）的柄轴距拳心分别约为 0.006、0.002、0.015、0.016、0.002 个纹理像素。角度另按 HMI 使用的模型轴核对，并复测了行走中挥剑、挖掘与跳跃。更换柄形状的材质包及第三方自绘的非标准模型需单独核对。

### 用 JSON 给物品增加动作

模组资源随 JAR 自动发现。开发时可在资源包中用相同路径覆盖，F3+T 可重读修改。下面的绑定只改变紫色染料的攻击，由集成服夹具在正常接受挥动的入口验证。把注册名、元数据和动作换成自己的即可。

`assets/example/animations/first_person.json`

```json
{
  "bindings": [
    {"item": "minecraft:dye", "damage": 13, "trigger": "attack", "clip": "example:twist"}
  ]
}
```

`assets/example/animations/twist.json`

```json
{
  "version": 1,
  "clips": {
    "example:twist": {
      "duration": 0.30,
      "tracks": [
        {"bone": "wrist", "property": "rotation", "keys": [
          {"time": 0, "value": [0, 0, 0]},
          {"time": 0.14, "value": [15, 10, -40]},
          {"time": 0.30, "value": [0, 0, 0]}
        ]}
      ]
    }
  }
}
```

`damage` 省略时匹配该注册名的全部元数据。精确元数据优先，然后查同物品的通配绑定。一次只替换所选触发行为，未绑定的行为继续使用默认姿势。可用触发有 `attack`（点击空气或攻击实体）、`mining`（对准方块挥动）、`place`（ItemBlock 成功放置）、`interact`（右键交互产生挥动）、`use`（物品开始持续使用）。`use` 支持持续片段，松开时淡出。已有的模组专用触发同样可写进 JSON，例如 `gtneverreset:wrench_turn`、`gtneverreset:wire_cutter_snip`。全新的业务事件需由其提供者发出一次 `FirstPersonItemActions.INSTANCE.trigger("域:事件")`。

用 `"trigger": "equip"` 绑定主手切入动作。旧物品降下、渲染器切到新物品后播放一次。首次进入第一人称、同槽同步同种物品的数量或 NBT、切出物品时都不会重播。正在挥动或使用主手物品时，操作优先。

切入时依次查找精确注册名和元数据、同注册名的通配绑定、对应类别的默认绑定。类别有 `#item`、`#block`、`#handheld`、`#sword`、`#axe`、`#pickaxe`、`#knife`、`#hammer`、`#bow` 和 `#food`。GT 元工具按元数据单独绑定。剑类的[切入曲线](src/main/resources/assets/gtnrlib/animations/sword_equip.json)让剑柄始终对准右手握点。双手接弓和锤子的 `carry` 轨道定位握点，`transfer` 控制双手接取及放开。剪线钳使用 `hinge` 和 `jaw` 轨道。书页、药液与弓弦跟随对应的内置切入片段时钟。在资源包的 `assets/<域>/animations/first_person.json` 中写入具体物品的绑定即可单独覆盖它。下面是 GT 手动扳手的绑定。

```json
{"item": "gregtech:gt.metatool.01", "damage": 16, "trigger": "equip", "clip": "gtnrlib:wrench_equip", "fadeIn": 0, "fadeOut": 0.04}
```

为从画面外飞入的物品设 `"fadeIn": 0`，让第一帧直接取片段起始姿势。用 `wrist` 控制伸手和回握，用 `item` 控制物品相对手掌的位移和翻转，接住时将 `item` 偏移归零。示例见[普通物品切入曲线](src/main/resources/assets/gtnrlib/animations/item_equip.json)和[扳手切入曲线](src/main/resources/assets/gtnrlib/animations/wrench_equip.json)。

给物品动作填写 `"inspection": "one_handed"` 或 `"inspection": "two_handed"`，即可接入检视键。检视使用完整物品注册名、可选的元数据、独立的触发名和一次性片段。按键依次查找精确元数据、同物品的通配检视和内置类型检视。换物、切换世界、切换视角、打开界面或开始使用物品时结束检视。双手检视还要求副手空闲。

```json
{
  "item": "myaddon:keepsake",
  "damage": 2,
  "trigger": "myaddon:inspect_keepsake",
  "inspection": "two_handed",
  "clip": "myaddon:inspect_keepsake",
  "rotationBlend": "shortest",
  "sounds": {
    "contact": {"id": "minecraft:dig.glass", "volume": 0.25, "pitch": 0.82}
  }
}
```

双手检视的 `transfer` 位移轨道控制物品在两掌之间的位置和左手抬起量，`carry` 位移轨道可在第一人称视图中平移托住的物品。用 `left_arm` 和 `right_arm` 继续微调各自的握姿。音效可绑定到片段已有的标记，音量范围为 0–1，音高范围为 0.5–2。音效随片段时钟播放，切换动作后只播放当前片段的标记。

需要画裂隙、独立物体或镜头叠加时，在客户端用 `FirstPersonActionEffects.register(ResourceLocation, Effect)` 注册渲染器，再在检视绑定中加 `"effect": "域:名称"`。渲染钩子可在双手绘制前添加效果、替换持物绘制或在持物之后绘制屏幕叠加。使用场景的 `seconds()` 和 `markerTime(name, fallback)` 对齐特效与片段关键点。GTNL 玩偶的实际绑定见 [first_person.json](src/main/resources/assets/gtnrlib/animations/first_person.json)，持物曲线见 [gtnl_doll_inspect.json](src/main/resources/assets/gtnrlib/animations/gtnl_doll_inspect.json)。

检视按键为方块触发 `gtnrlib:block_inspect`，为普通 GT 手动扳手触发 `gtnrlib:wrench_inspect`。方块的注册名和元数据绑定优先于通用 `"item": "#block"` 绑定。可选的 `transfer` 位移轨道控制双手抛接。X 从 0 到 1 表示物品从右掌到左掌，Y 是离开双手连线的高度，Z 控制左手抬起和收回。动作关键帧位于 [block_inspect.json](src/main/resources/assets/gtnrlib/animations/block_inspect.json) 和 [wrench_inspect.json](src/main/resources/assets/gtnrlib/animations/wrench_inspect.json)。

普通 GT 手动剪线钳触发 `gtnrlib:wire_cutter_inspect`，关键帧位于 [wire_cutter_inspect.json](src/main/resources/assets/gtnrlib/animations/wire_cutter_inspect.json)。该动作的 `hinge` 轨道控制铰点位移和整把剪钳的角度，`jaw` 的 Z 旋转值表示每片钳刃相对握持张角收拢的度数。

剑和镐分别触发 `gtnrlib:sword_inspect` 和 `gtnrlib:pickaxe_inspect`。标准持物渲染可使用 `#sword` 或 `#pickaxe` 通用绑定，确切物品或元数据绑定优先。两段曲线分别在 [sword_inspect.json](src/main/resources/assets/gtnrlib/animations/sword_inspect.json) 和 [pickaxe_inspect.json](src/main/resources/assets/gtnrlib/animations/pickaxe_inspect.json)。

螺丝刀和法杖使用 `wrist` 和 `item` 轨道，关键帧位于 [screwdriver_inspect.json](src/main/resources/assets/gtnrlib/animations/screwdriver_inspect.json) 和 [wand_inspect.json](src/main/resources/assets/gtnrlib/animations/wand_inspect.json)。匠魂弩的整把模型绕后握点转动，共享 `stock` 位移及旋转轨道，关键帧位于 [crossbow_inspect.json](src/main/resources/assets/gtnrlib/animations/crossbow_inspect.json)。

`wrist` 同时带动主手和物品；`right_arm`、`left_arm`、`item` 可分别添加局部变换。位移使用游戏单位，角度使用度，时间使用秒。切换堆栈或卸载世界时清理播放状态。库内的 [扳手绑定](src/main/resources/assets/gtneverreset/animations/first_person.json) 和 [拧腕曲线](src/main/resources/assets/gtneverreset/animations/wrench_turn.json) 是实际发行的例子。剪线钳的双柄、铰点与握点由库内的 GT 模型提供，其前伸和开合幅度在 [剪线钳曲线](src/main/resources/assets/gtneverreset/animations/wire_cutter.json) 内调整。这三份 JSON 随 GTNRLib 发行，保留原来的 `assets/gtneverreset/animations/` 路径和动作 ID，以便旧资源包继续覆盖。新的内置动作在 `gtnrlib/src/main/resources/assets/gtnrlib/animations/` 维护。

连续触发物品动作时，播放器在同一层内交叉淡化。两个片段都写入的通道直接在两种姿势间过渡，只有一方写入的通道会与当前底层姿势混合。绑定中可添加 `"rotationBlend": "shortest"`，让旋转按最短弧过渡。例如绕 Z 轴从 +179° 到 −179° 时只转 2°。省略该字段或填写 `"euler"` 时，继续按欧拉角分量混合。片段内部的关键帧插值仍由轨道决定，支持作者编排的整圈转动。

物品绑定可用 `"transition": "match_velocity"` 指定打断方式。首次触发仍按 `fadeIn` 起手；打断正在播放的动作时，手腕从当时的位置沿原方向继续移动，再接入新片段。衔接时间取 `fadeIn` 与 0.08 秒中的较大值。省略该字段或使用 `"cross_fade"` 时沿用原有交叉淡化。该设置可与 `"rotationBlend": "shortest"` 同时使用。

绑定可用 `fadeIn` 和 `fadeOut` 指定进入和收回所需的秒数。法杖的 `use` 片段循环播放，按下时用 0.25 秒进入引导姿势，松开时用 0.28 秒从当时的姿势收回。

### 与 HMI 5.1.1 默认程序的逐帧对照

开发工具从锁定的发布包采样局部动作、双手和各运动支点。发行库读取压缩数值曲线，并根据实际玩家输入连续计算移动。对照程序以同一组输入分别运行原包 Lua 和内置播放器，记录主手、物品、副手原点之间的最大距离及各自三个轴中最大的夹角。以下为每组连续 2.5 秒内的峰值，包含松开或收回后的帧。位置使用 1.7.10 渲染坐标中的格数。

| 输入 | 采样频率 | 物品位置最大差 | 物品朝向最大差 |
| --- | --- | ---: | ---: |
| 原地转头、走动起停、连续起跳和落地，分别对照 | 8 档，30–240 Hz | < 0.0001 | ≤ 0.03° |
| 空手出拳 | 60 Hz | 0.0032 | 0.33° |
| 持剑边走边挥 | 8 档，30–240 Hz | 0.0023 | 0.35° |
| 持镐边走边挖 | 60 Hz | 0.0022 | 0.42° |
| 拉弓、短拉即松 | 60 Hz | 0.0002 | 0.03° |
| 边走边拉弓 | 8 档，30–240 Hz | 0.0008 | 0.03° |
| 空中挥剑 / 拉弓 | 60 Hz | 0.0022 / 0.0007 | 0.33° / 0.03° |
| 行走中同时转头、挥剑 / 拉弓 | 60 Hz | 0.0022 / 0.0008 | 0.33° / 0.03° |
| 快速连剑（间隔 6 tick） / 较慢连剑 | 60 Hz | 0.0020 / 0.0023 | 0.30° / 0.35° |
| 喝药 | 60 Hz | 0.0153 | 1.31° |

采样频率分别为 30、45、60、75、90、120、144 和 240 Hz。共 95 组、18,305 个有效采样帧，包含下方 35 项的逐项对照。角度和距离按上表精度取整。另测了持剑使用、进食、换物和持物高度。游戏侧在空资源包目录启动独立客户端，记录真实前进、两次起跳、下落与触地，并在空中分别挥剑、拉弓。数值参考用的是运行在适配器中的 5.1.1 原包程序；尚未做现代 1.21.11 客户端和 1.7.10 客户端的逐像素对照。玩家皮肤、网格、物品纹理、照明和视场都会影响最终画面。

### 35 个特殊物品模型入口

原包的 `assets/minecraft/items/*.json` 共 35 项。剑、镐、弓、空手和玩家运动归上面的共用姿势程序。内置模型为 1.7.10 单独制作，采样握姿并沿用本机方块图集。实机检查每项的解析目标、独立模型可见像素、静止与挥动的手部矩阵和帧缓冲变化。原包程序另逐项对照 60 Hz 的持握、挥动与收回；其中物品原点的最大差为 0.0156 格（末地水晶），朝向最大差为 1.03°（花叶篮）。开发宿主有 22 项可直接拿在手里（原版 5 项、Et Futurum 17 项）。下表的“映射”表示该实例缺少对应物品，夹具通过绑定堆栈绘制同一入口。它验证模型与握姿，缺失物品的原生使用交互仍无实物可测。

| 5.1.1 入口 | 1.7.10 实例 | 核对项目 |
| --- | --- | --- |
| `acacia_boat` | 实物 `etfuturum:acacia_boat` | 握持、挥动通过 |
| `acacia_chest_boat` | 实物 `etfuturum:acacia_chest_boat` | 握持、挥动通过 |
| `axolotl_bucket` | 映射，实例缺实物 | 握持、挥动通过 |
| `bamboo_chest_raft` | 实物 `etfuturum:bamboo_chest_raft` | 握持、挥动通过 |
| `bamboo_raft` | 实物 `etfuturum:bamboo_raft` | 握持、挥动通过 |
| `birch_boat` | 实物 `etfuturum:birch_boat` | 握持、挥动通过 |
| `birch_chest_boat` | 实物 `etfuturum:birch_chest_boat` | 握持、挥动通过 |
| `bucket` | 实物 `minecraft:bucket` | 握持、挥动通过 |
| `cherry_boat` | 实物 `etfuturum:cherry_boat` | 握持、挥动通过 |
| `cherry_chest_boat` | 实物 `etfuturum:cherry_chest_boat` | 握持、挥动通过 |
| `cod_bucket` | 映射，实例缺实物 | 握持、挥动通过 |
| `dark_oak_boat` | 实物 `etfuturum:dark_oak_boat` | 握持、挥动通过 |
| `dark_oak_chest_boat` | 实物 `etfuturum:dark_oak_chest_boat` | 握持、挥动通过 |
| `end_crystal` | 实物 `etfuturum:end_crystal` | 握持、挥动通过 |
| `jungle_boat` | 实物 `etfuturum:jungle_boat` | 握持、挥动通过 |
| `jungle_chest_boat` | 实物 `etfuturum:jungle_chest_boat` | 握持、挥动通过 |
| `lava_bucket` | 实物 `minecraft:lava_bucket` | 握持、挥动通过 |
| `leaf_litter` | 映射，实例缺实物 | 握持、挥动通过 |
| `mangrove_boat` | 映射，实例缺实物 | 握持、挥动通过 |
| `mangrove_chest_boat` | 映射，实例缺实物 | 握持、挥动通过 |
| `milk_bucket` | 实物 `minecraft:milk_bucket` | 握持、挥动通过 |
| `oak_boat` | 实物 `minecraft:boat` | 握持、挥动通过 |
| `oak_chest_boat` | 实物 `etfuturum:oak_chest_boat` | 握持、挥动通过 |
| `pale_oak_boat` | 映射，实例缺实物 | 握持、挥动通过 |
| `pale_oak_chest_boat` | 映射，实例缺实物 | 握持、挥动通过 |
| `pink_petals` | 实物 `etfuturum:pink_petals` | 握持、挥动通过 |
| `powder_snow_bucket` | 映射，实例缺实物 | 握持、挥动通过 |
| `pufferfish_bucket` | 映射，实例缺实物 | 握持、挥动通过 |
| `salmon_bucket` | 映射，实例缺实物 | 握持、挥动通过 |
| `spruce_boat` | 实物 `etfuturum:spruce_boat` | 握持、挥动通过 |
| `spruce_chest_boat` | 实物 `etfuturum:spruce_chest_boat` | 握持、挥动通过 |
| `tadpole_bucket` | 映射，实例缺实物 | 握持、挥动通过 |
| `tropical_fish_bucket` | 映射，实例缺实物 | 握持、挥动通过 |
| `water_bucket` | 实物 `minecraft:water_bucket` | 握持、挥动通过 |
| `wildflowers` | 映射，实例缺实物 | 握持、挥动通过 |

船／筏有独立船体与桨，运输型带活动箱盖；液面、饮奶液位、桶中生物、花叶粒子和水晶可动。美西螈桶另测了同一堆栈切换五种外观。内置几何、纹理和装饰性粒子保留 1.7.10 的绘制方式，不能据这 35 个通过项判定与上游逐像素相同。1.7.10 原版也缺少现代副手物品槽、弩、三叉戟、长矛、重锤以及现代游泳、匍匐等状态。地图随俯视变焦、攀梯时双臂交替和检视动作的逐帧等价性尚未验证。完整 GTNH 整合包、第三方光影和通用 HMI addon 尚未回归。

## 可选的本地原包对照

需要对照原包资源时，可把 HMI 5.1.1（MC 1.21.11，版本 KZm1qTcU）的原始 JAR 放在独立实例 `resourcepacks` 内，将完整文件名填入客户端的显式导入项后按 F3+T。GTNRLib 校验 SHA-256，运行四段原包程序并读取该包自己的模型和纹理。清空导入项并重载后回到内置默认。已选 Punchy! 包可给匹配物品提供替代姿势，显式加载 HMI 原包时优先使用原包。动作音效和通用 addon 尚未接入。[HMI 5.1.1 发布页](https://modrinth.com/mod/hold-my-items/version/KZm1qTcU)

第三方工具需要明确持握类型时，可在客户端初始化时调用 `ToolGrip.registerFamily(MyDrill.class, stack -> ToolGrip.PICKAXE)`，也可按元数据或 NBT 返回不同的类型。子类的回调优先于父类，返回 `null` 继续匹配。

第三方 Mod 可在客户端初始化时调用 `com.xyp.gtnrlib.client.animation.HmiItemBindings.register`。下例把模组自己的物品绑定到蓝色美西螈桶，其他颜色可通过同一个回调按物品 NBT 或损伤值选择。回调在渲染线程读取当前 `ItemStack`，建议复用已创建的 `Profile`。返回 `null` 时按物品自身身份解析，`unregister(item)` 可撤销绑定。

```java
var blueBucket = new HmiItemBindings.Profile("minecraft:axolotl_bucket", "blue");
HmiItemBindings.register(myBucket, stack -> blueBucket);
```

开发者可在下文的客户端夹具与 `:gtnrlib:checkLibraryContracts` 命令中追加 `-PhmiRelease=<原版 JAR 的绝对路径>` 复现 HMI 验证。无原包时仍执行公共库及 Punchy 测试。

## 试用第一人称示例

将本仓库 `gtnrlib/examples/first-person` 整个目录放入游戏实例的 `resourcepacks`，在资源包列表中选中后，可以空手走动、拿起铁锭或放置圆石。取消选择并重载即可恢复。示例是本项目编写的独立资源包，不随库 JAR 激活。

示例中，空手、持剑、放方块和用斧头都只显示右手。拿圆石右键放置，可以看到方块从右下随手伸出、回到待机位置。用铁斧持续砍木头，可以看到抬斧、下劈和收回。姿势使用玩家皮肤和 1.7.10 原版手臂网格。第三方动画可用 `dual_handed` 明确要求副手参与。修改资源包后按 F3+T 重载，更换库 JAR 后重启客户端。

现代包可以直接使用原始 ZIP 或目录。在 GTNRLib 客户端配置的“仅导入动画的资源包”填入其在 `resourcepacks` 中的文件名，按 F3+T 重载。这个显式导入项位于已选包之上，不要求 1.7.10 理解现代 pack.mcmeta。ZIP 的根应直接包含 assets。

在动作片段的时间轴第 0 秒添加 `gtnrlib:replace_swing;` 可让关键帧控制本次第一人称挥动。一次性动作结束时会淡回当前待机或行走姿势；松开挖掘后，已被接管的原版挥动会自然结束，其尾段继续隐藏。成功放置方块时，这个标记也让持物高度在播放期间保持稳定。普通换物仍走原有装备过渡。这个标记是 GTNRLib 扩展，省略时保留原版挥动叠加。

空手、普通平面物品和方块的基础片段在时间轴第 0 秒声明 `gtnrlib:hand_motion;`。它为手和物品共用的握点叠加呼吸、转头滞后、相对前进与横移的惯性，以及跳跃和下落时的高度变化。地面步态按实际行进距离推进，起步和停步时渐入渐出，跟随客户端的视角摇晃开关。换物时旧物品保留自己的握姿直到原版装备槽切换，再抬起新物品。运动每游戏 tick 更新一次，通过 partial ticks 采样。基于 `GTNRLIB_FLAT_ITEM` 的规则匹配普通非工具分类中无耐久、非 full-3D 的物品，并兼容已有的 `ITEM` 后备规则。特殊物品仍可按注册名覆盖。

本轮以 Hold My Items 原版 5.1.1 的资源脚本及 Reforged 2.0 的 Forge 渲染实现为行为参照。示例单独编写了空手出拳、普通持物挥动和圆石放置轨迹。宽屏夹具会测量方块前伸时的位置与尺寸，并检查连续两次成功放置后的收回。两个上游的发布版本、核对位置及校验值见[来源记录](../licenses/gtnrlib/SOURCE.md#first-person-hand-motion)。

连续搭建时，方块和前臂使用同一个腕部轨迹。示例先向前送出，再抬腕，约 0.12 秒到达最远点，约 0.4 秒收稳。下一个原版右键可以在 0.2 秒时成功放置，此时手仍在收回。放置片段在第 0 秒同时声明 `gtnrlib:replace_swing;` 和 `gtnrlib:chain_placement;` 后，重复触发同一片段会从当前握姿与速度衔接至新片段，过渡最长 75 毫秒。实际方块大小保持恒定，画面里的缩小来自前伸产生的透视。

示例中的空手右臂垂在画面右下，站立时随呼吸轻微转腕，走路时随步幅摆动。空手左键点空气或轻点方块共用约 0.30 秒的出拳动作。手腕先向内抬起、向前送出，再从右侧回到待机。轻点方块即使立刻松开，也会收完这一拳。在 `emptyHand` 的 `attack` 和 `mining` 规则中复用同一片段，并在第 0 秒同时声明 `gtnrlib:replace_swing;` 与 `gtnrlib:empty_punch;`，即可在原版接受下一拳时从当前腕部姿势和速度衔接。点击判定与挖掘仍由游戏处理。

### 从 Hold My Items 转换持握姿势

示例的持剑、镐、斧、锄、铲及铁锭握姿来自 Hold My Items 5.1.1 的静止主手采样。转换时保留原手臂的三维朝向和物品的侧转，用 1.7.10 的纹理坐标选取握点。长柄沿前臂的横向穿过拳心，剑单独选在护手下方的短柄。手臂和物品一起跟随 `right_arm` 运动。待机高度按本示例的短前臂构图设置。

开发者可在仓库根运行以下命令。需要 Python 3、NumPy、Java 21 或以上，以及[作者发布的 5.1.1 / MC 1.21.11 JAR](https://modrinth.com/mod/hold-my-items/version/KZm1qTcU)。工具校验发布包，从临时目录运行包内的 LuaJ、缓动函数和三个原版脚本，在固定视角、主手静止的条件下以 60 Hz 预热四秒。命令输出各物品的姿势参数，加 `--check` 可与示例包比较。

```powershell
python gtnrlib/scripts/hmi-grip/convert.py "C:/mods/HMI 5.1.1 (1.21.11).jar" --check
```

该转换器只用于上述 Punchy 示例的静止握姿。内置播放器的动态采样由 `CapturePoses.java` 完成。

## 第三方调用

`com.xyp.gtnrlib.api.animation` 独立于游戏客户端。每个目标持有自己的播放器，clip 和 rig 可以共享。注册、模拟和采样均在调用方的 owner thread 运行。下例中的 reader、日志和标记回调由宿主提供。

```java
AnimationLibrary library = new AnimationLibrary();
library.registerProvider("example:doors", out -> {
    try (Reader reader = openDoorResource()) {
        NativeAnimationResource.load(reader, out);
    }
});
if (library.reload(logger::warn)) {
    AnimationClip clip = library.find("example:door");
    AnimationPlayer player = new AnimationPlayer(marker -> onDoorMarker(marker.name()));
    AnimationPlayer.Playback playback = player.play(clip, 0.1);
    player.advance(0.05); // once per simulation tick
    AnimationClip.Vec angle = player.sample(
        new AnimationClip.Channel("hinge", AnimationClip.Property.ROTATION), 0.0125);
    playback.speed(0.5);
    playback.stop(0.15);
}
```

Java 调用方切换同一覆盖层时，可以用 `playback = player.crossFade(playback, nextClip, 0.1, AnimationPlayer.RotationBlend.SLERP_ZYX)`。传入当前播放器的活动覆盖层，返回的新句柄沿用原优先级和通道掩码。`AnimationRig` 使用 ZYX 顺序，第一人称物品局部矩阵使用 XYZ 顺序，按实际渲染顺序选择 `SLERP_ZYX` 或 `SLERP_XYZ`。`EULER` 保留逐分量混合。

需要保留打断时速度的覆盖层可调用 `player.transition(playback, nextClip, seconds, rotation, AnimationPlayer.Transition.MATCH_VELOCITY)` 并保存返回的句柄。使用状态机时，在目标 `AnimationStates.State` 的第四个构造参数传入 `MATCH_VELOCITY` 即可；三参数构造仍使用交叉淡化。引擎在该层位置采样当前姿势及 1 毫秒后的姿势以估计速度，衔接时间使用现实秒。上层继续独立叠加，新片段从起点正常推进并派发标记。时长为零时立即切换。连续放置与空手连击共用这个入口。

`NativeAnimationResource` 位于 `com.xyp.gtnrlib.animation.resource`。原生 v1 资源的最小示例：

```json
{
  "version": 1,
  "clips": {
    "example:door": {
      "duration": 1.0, "end": "hold",
      "tracks": [{
        "bone": "hinge", "property": "rotation",
        "keys": [{"time": 0, "value": [0, 0, 0]}, {"time": 1, "value": [0, 90, 0]}]
      }],
      "markers": [{"time": 0.5, "name": "half_open"}]
    }
  }
}
```

- Provider 按注册顺序加载，后者覆盖同名 clip，重复 provider ID 报错，失败保留先前快照。调用 `removeProvider` 后重载即可卸载。
- `AnimationRig` 按父节点在前的顺序定义骨架，合成静止姿势和父子变换到调用方提供的列主序矩阵数组。位置使用模型单位，旋转使用度。编辑器可以 `clip.sample` 定点采样或 `Playback.seek` 静默跳转。
- `AnimationPlayer.play(clip, fade, priority, blend, mask)` 支持优先级、通道遮罩、覆盖、加法位移/欧拉角和乘法缩放。对一次性片段调用 `Playback.fadeOutAtEnd(片段秒数)`，可在结尾平滑淡回下层当前姿势，默认时长为零。事件在模拟结束后派发，相同帧的多次采样只读取姿势。极长暂停后每次最多补发 64 个完整循环的事件以及末尾部分。
- `AnimationStates<T>` 按声明顺序选取首个满足谓词且资源可用的状态。同名状态重载到新片段时保留播放位置。每 tick 先 update 再推进共享播放器。
- 客户端第一人称入口是 `FirstPersonAnimations.INSTANCE`。用 `bind("mymod:tools", (held, action) -> ...)` 返回共享 clip 或 null，用 trigger 请求动作，用 addListener/removeListener 订阅标记，用 unbind 释放绑定。绑定按注册顺序选首个匹配，之后再查询资源包。第一人称适配器在重载后重新选取当前持物状态，正在播放的一次性动作会结束。

## Punchy! 兼容矩阵

| 部分 | 本版本行为 |
| --- | --- |
| 发现与覆盖 | 扫描已选本地 ZIP/目录的 `assets/minecraft/punchy/{animations,compat}/` 与 `assets/punchy/{animations,compat}/`。同名 clip 整段覆盖。规则按目标及动作类型覆盖，姿势按目标、arm/item 和左右侧整体覆盖。同路径低优先级文件仍参与。 |
| 关键帧 | 秒、常量数组、时间键、position/rotation/scale、pre/post/vector、线性、Catmull-Rom、V2 SLERP/SQUAD、30 种 easing、once/loop/hold。legacy 线性旋转取短弧。1.7.10 原版模型使用近似手部锚点，尚未验证不同上游骨架版本的支点及逐帧外观等价。 |
| 时间轴 | 支持字符串或数组、分号标记、初始布局/双手以及常规速度 token。变速按经过的时间段积分。常规速度限制为 0.5–5.5。特定动作的特殊速度、动态副手窗口、完整 blend 指令和声音派发尚未覆盖。 |
| 表达式 | 有界算术表达式、动画时间、度制三角和常用数值函数。未知名字取零。每条最多 256 字符。 |
| 第一人称 | 原版工具分类、注册名、emptyHand、default_animations、站立、行走、疾跑、单段挖掘、攻击变体、ItemBlock 成功放置。支持 transforms/armTransforms 的单侧偏移、旋转、缩放和物品支点。移动惯性仅在选中姿势时应用。 |
| 特殊渲染 | 映射右臂、左臂及 item_right/itemgrip_right，保留 Forge 的实际物品绘制、pass、地图和覆盖层。自定义 EQUIPPED_FIRST_PERSON renderer 默认走原渲染路径。游戏逻辑和第三人称绘制由原入口处理。 |
| 局限 | 自定义几何、材质、粒子、物品物理和模型动画、现代标签/副手、复杂组与交互过滤、三段 mining、完整优先级和 Mix the Packs 来源选择、Punchy! Moves 尚未完整支持。未知字段可能被忽略，模型动画和缺失引用会产生诊断。 |
| 重载与限制 | 损坏的片段或规则文件会隔离。I/O 失败保留上一快照。每包上限 4096 个 JSON，单文件 2 MiB，总计 32 MiB，嵌套深度 48。虚拟包可由第三方 provider 主动提供。 |

格式参照 [Punchy! 动画规范](https://wiki.punchymod.com/punchy/animations/reference)、[资源覆盖规则](https://wiki.punchymod.com/punchy/resource-packs) 和 [骨架说明](https://wiki.punchymod.com/punchy/player-rig)。实现和示例均为独立编写。

## 复现验证

在仓库根运行。带 `-PanimationQaDefaults` 的客户端命令要求测试资源包目录为空。

```powershell
.\gradlew.bat spotlessCheck build :gtnrlib:checkLibraryContracts
.\gradlew.bat --no-configuration-cache -I gtnrlib/scripts/animation-qa.init.gradle -PanimationQaDefaults :gtnrlib:runClient25
.\gradlew.bat --no-configuration-cache -I gtnrlib/scripts/animation-qa.init.gradle -PanimationQaDefaults -PanimationQaOffhand -PanimationQaBackhand :gtnrlib:runClient25
.\gradlew.bat --no-configuration-cache -I gtnrlib/scripts/animation-qa.init.gradle -PanimationQaDefaults -PanimationQaStandaloneMods :runClient25
.\gradlew.bat --no-configuration-cache -I gtnrlib/scripts/animation-qa.init.gradle -PanimationQaDefaults -PanimationQaHost :runClient25
.\gradlew.bat --no-configuration-cache -I gtnrlib/scripts/animation-qa.init.gradle :gtnrlib:runClient25
.\gradlew.bat --no-configuration-cache -I gtnrlib/scripts/animation-qa.init.gradle -PanimationQaHost :runClient25
.\gradlew.bat --no-configuration-cache -I gtnrlib/scripts/animation-server-qa.init.gradle :gtnrlib:runServer25
```

默认动作结果及截图写入库 build 的 `animation-qa/{library-defaults,library-mods-defaults,host-defaults}`，每次启动从空资源包目录直接进入独立世界。附加的旧示例／可选原包测试使用另外的实例。开发者可给 `:gtnrlib:checkLibraryContracts` 传入 `-PhmiRelease=<原包绝对路径>` 运行逐帧对照。要重新生成内置数值资源，使用同一参数和 `-I gtnrlib/scripts/animation-qa.init.gradle :gtnrlib:captureDefaultPoses`，输出在库 build 的 `animation-qa/default-poses.gz`。

副手专项夹具 `-PanimationQaOffhand` 检查动画开关、副手单次绘制、同物品双手独立挥动、双向进食隔离、切换副手、地图、空手显示配置和放置方块，输出到 `animation-qa/library-defaults-backhand`。省略 `-PanimationQaBackhand` 验证不安装该模组时的启动和动画；追加 `-PanimationQaAngelica` 可在独立实例中同时加载 Angelica，结果目录追加 `-angelica`。这些检查不启用第三方光影包。

Windows 客户端夹具在库 run 目录内启动独立静音实例，守护脚本隐藏窗口并设置点击穿透。它通过集成服务器和游戏帧缓冲操作，结果与 PNG 写入库 build 目录的 `animation-qa/{library,host}`。其中 `screenshots/world-grip.png` 和 `world-empty.png` 来自正常游戏帧。隔离绘制使用陆地上的 70° 手部投影，并临时在测试皮肤的腕部与袖口加上不同颜色的标记。夹具分别检查单手和双手姿势，要求两处标记可见且按对应方向分开，并核对禁用后的持剑、空手画面与原版逐像素一致。

独立库使用 640×480 窗口，带可选模组的模式使用 854×480 窗口。`-PanimationQaStandaloneMods` 从运行类路径排除 GT-Never-Reset，并核对已加载模组；它使用实际 GregTech 工具检查客户端渲染和服务端确认。专服夹具使用独立的 `animation-qa/server`，监听环回地址和临时端口，需要该测试实例已有的 EULA 设置。测试结束自动停服。
