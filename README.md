# 云台 · SkyDeck

> 把小镇放到掌心的俯瞰视角。Minecraft **1.7.10 Forge** 纯客户端模组。
> 中文名：云台　英文名：SkyDeck　modid：`skydeck`　作者：**YunoSeng**

按 **H**，镜头从你的肩膀上升起，落到头顶的“云台”上：你能同时看到自己的房子、院子和远处那条路；
左键拖动把画面推过去，滚轮拉远拉近；再按 **H**，镜头平滑地落回第一人称。

---

## 它做什么

| 功能 | 说明 |
| --- | --- |
| 一键进出 | 默认 **H** 开关云台视角，进出都有缓动过渡，不会瞬间跳镜 |
| 三种机位 | **斜视**（从背后上方看）/ **俯视**（近乎垂直往下看）/ **反向斜视**（绕到对面看回来），默认 **V** 轮换 |
| 拖动平移 | 按住左键拖动，焦点贴着地面平移，镜头不会歪 |
| 滚轮推拉 | 视距 6~96 格，乘性步进，远近手感一致 |
| 移动跟随镜头 | 人物朝向锁定到镜头方向，W/A/S/D 永远对应屏幕的上/左/下/右 |
| 自动收镜 | 镜头被山体、屋檐挡住时自动往前收，不会钻进方块里看黑屏 |
| 复位 | 默认 **C**：焦点回到人物、视距回到默认值、机位角度复位 |
| 不碰世界 | 不写方块、不生成实体、不发网络包；退出后世界与原版完全一致 |

## 按键（都能在「选项 → 控制 → 云台」里改）

| 默认键 | 作用 |
| --- | --- |
| `H` | 开关云台视角 |
| `V` | 切换机位：斜视 → 俯视 → 反向斜视 |
| `C` | 复位镜头 |

鼠标：**左键拖动**平移，**滚轮**推拉远近，不按键时移动鼠标就是转镜头。

> **键位会存盘**：1.7.10 原版只保存它自己的按键（`GameSettings` 在构造时就把
> `options.txt` 读完了，那时模组还没注册键位），所以模组键位改完必回默认。
> 本模组把三个键码存进 `skydeck.cfg` 的 `control.toggleKey / cycleKey / recenterKey`，
> 启动时写回，游戏内改键也会立刻同步。

## 配置文件 `config/skydeck.cfg`

游戏内也可以从「Mods → 云台 → Config」直接改。

```
general
  showHud           左上角显示机位/视距提示         默认 true
  hideHand          俯瞰时隐藏第一人称手臂         默认 true
  transitionMs      进出过渡时长（毫秒）           默认 550
  announceInChat    开关时在聊天栏提示             默认 true

camera
  defaultDistance   默认视距（格）                 默认 24
  minDistance       最近视距                       默认 6
  maxDistance       最远视距                       默认 96
  wheelStep         滚轮每格倍率                   默认 1.15
  obliquePitch      斜视俯角（度）                 默认 45
  reversePitch      反向斜视俯角                   默认 45
  topPitch          俯视俯角                       默认 89.5
  minPitch/maxPitch 鼠标可调的俯角范围             默认 3 / 89.5
  clipCamera        被方块挡住时自动收镜           默认 true
  minClipDistance   收镜时保留的最小距离           默认 2.5

control
  panSensitivity    拖动灵敏度倍数                 默认 1.0
  invertPan         反向拖动                       默认 false
  maxPan            最大平移距离（格）             默认 128
  toggleKey         开关云台视角的键码             默认 35  (H)
  cycleKey          切换机位的键码                 默认 47  (V)
  recenterKey       复位的键码                     默认 46  (C)
```

## 构建

### 方式一：Gradle（标准，需联网拉 ForgeGradle）

```bat
gradlew build
```

产物：`build/libs/skydeck-1.7.10-1.1.0.jar`

### 方式二：离线脚本（本机没有网络时用）

ForgeGradle 缓存已经在本机落盘，脚本直接用它编译 + 重混淆。两种写法等价：

```bat
tools\build-offline.bat
```

```powershell
powershell -ExecutionPolicy Bypass -File tools\build-offline.ps1
```

它会做三件事：`javac` 编译（对着 ForgeGradle 缓存的 `forgeSrc`）→ 用
`SpecialSource` 按 `mcp-srg.srg` 把 MCP 名重混淆成 SRG 名 → 打包出
`build/libs/skydeck-1.7.10-1.1.0.jar`。

> 说明：`tools/stubs` 里是 LWJGL2 的**编译期占位类**（本机没装 LWJGL），
> 只声明了用到的常量与方法签名，不参与打包。

## 安装

把 jar 丢进 `mods/` 即可。需要 Forge 1.7.10（10.13.4.1614 或同系列）。
纯客户端模组，装在服务端不会做任何事。

## 实现要点

- 镜头通过一个不加入世界的 `CameraEntity`（继承 `EntityLivingBase`，因为
  `EntityRenderer.orientCamera` 会强转）挂到 `Minecraft.renderViewEntity` 上，
  位置在 `RenderTickEvent.START` 逐帧算好，`yOffset` 固定 1.62。
- 鼠标增量在 `RenderTickEvent.END` 统一“收走”：按住左键 → 平移焦点；
  否则 → 转镜头。随后把玩家朝向复原，避免 tick 里的移动方向被污染。
- 相机位置 = 焦点（人物眼高 + 平移量）沿视线反方向拉 `distance` 格，
  中途用 `world.rayTraceBlocks` 探一下有没有方块挡路。
- 进/出用 `progress` 0→1 缓动，位置与俯角同时插值，所以是“升起/落下”而不是“切镜”。
- 键位：1.7.10 的 `GameSettings` 在构造时就读完 `options.txt`（那时模组还没注册键位），
  原版 `saveOptions/loadOptions` 只遍历它自己那 30 多个 `keyBindings`。所以本模组自己把
  三个键码存进 cfg，启动时 `setKeyCode` + `KeyBinding.resetKeyBindingArrayAndHash()`
  写回（少了后一句，改完键按下去是没反应的——内部查的是 keyCode→KeyBinding 的静态表）。
- **Neodymium 兼容**（1.1.0）：Neodymium 的 `NeoRenderer.preRenderSortedRenderers()`
  用 `renderViewEntity.posY + renderViewEntity.getEyeHeight()` 算镜头原点，而
  `EntityLivingBase.getEyeHeight()` 默认是 `height * 0.85`——我们这具 1.8 高的相机实体会返回
  **1.53**，于是区块网格整体比实体高 1.53 格（地形“错一格多”）。原版玩家没事，是因为
  `EntityPlayer` 把 `getEyeHeight()` 覆写成了 0.12。本模组现在也返回 0.12，和原版玩家一致；
  原版 `orientCamera` 走的是 `yOffset`（1.62），完全不受影响。

## 更新日志

- **1.1.0** modid 改为 skydeck（配置随之变成 config/skydeck.cfg）；
  修掉装 **Neodymium** 后地形整体错位的问题（CameraEntity.getEyeHeight() 返回 1.53 → 0.12，详见「实现要点」）。
- **1.0.1** 修掉“游戏内改键重启后回默认”：键位改存 `skydeck.cfg`；
  英文名定为 **SkyDeck**。
- **1.0.0** 首个版本：三种机位、拖动平移、滚轮推拉、平滑进出、朝向跟随镜头。

## 已知取舍

- **反向斜视**会把镜头绕到人物对面，人物也会跟着转身。这样三种机位的手感才一致——
  移动方向永远以镜头为准，否则按 W 会变成“倒着走”。
- 与其它接管 `renderViewEntity` 的视角模组（自由相机、回放、部分小地图的 3D 模式）
  可能互相覆盖，建议二选一。
