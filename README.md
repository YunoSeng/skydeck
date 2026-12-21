# 云台 · SkyDeck

**Minecraft 1.7.10 · Forge · 纯客户端**　[下载最新版](https://github.com/YunoSeng/skydeck/releases/latest) · [更新记录](CHANGELOG.md) · [反馈问题](https://github.com/YunoSeng/skydeck/issues)

按 **H** 把镜头拉到上空，边走边查看街道、屋顶和农田的布局。按住左键拖动取景，滚轮调整远近，再按 **H** 回到原来的视角。

![云台斜视机位下的村庄、麦田与木桥，镜头距离为 24 格](docs/overview.png)

## 安装和升级

1. 使用 Minecraft **1.7.10** 和 Forge **10.13.4.1614**。只需在客户端安装。
2. 从 [Releases](https://github.com/YunoSeng/skydeck/releases) 的 Assets 下载 `skydeck-1.7.10-<版本>.jar`，放进游戏实例的 `mods` 目录。
3. 升级时移走旧版 JAR，只保留一个版本。1.1.0 的 `config/skydeck.cfg` 可直接沿用。1.0.x 使用旧模组 ID，升级后需重新设置按键。

## 操作

| 默认操作 | 效果 |
| --- | --- |
| **H** | 开启云台或回到原视角 |
| **V** | 在斜视、俯视、反向斜视之间轮换 |
| **C** | 将焦点移回玩家，恢复当前机位角度和默认距离 |
| 移动鼠标 | 转向，调整俯角 |
| 按住左键拖动 | 在水平面上平移焦点 |
| 滚轮 | 拉近或拉远镜头，默认范围为 6 至 96 格 |
| **W A S D** | 按画面方向移动玩家，人物朝向随镜头变化 |

在「选项 → 控制 → 云台」里改键。快捷键支持鼠标侧键，建议留出左键用于拖动。如果按键冲突，请为云台选用独立的按键。

云台开启和过渡期间会暂停攻击、使用物品和选取方块，并隐藏准星。玩家仍会正常移动、受伤和下落。联机时请遵守所在服务器的视角规则。

## 设置

在「Mods → 云台 → Config」中调整，或关闭游戏后编辑 `config/skydeck.cfg`。启动时以这个文件保存的键位为准。

<details>
<summary>配置项与默认值</summary>

| 分组 | 配置项 | 默认值 | 说明 |
| --- | --- | --- | --- |
| general | `showHud` | `true` | 左上角的机位、距离和操作提示 |
| general | `hideHand` | `true` | 隐藏第一人称手臂 |
| general | `transitionMs` | `550` | 进出过渡时间，以毫秒计。0 表示立即切换 |
| general | `announceInChat` | `true` | 显示切换消息 |
| camera | `defaultDistance` / `minDistance` / `maxDistance` | 24 / 6 / 96 | 默认、最近和最远距离，单位为格 |
| camera | `wheelStep` | 1.15 | 每格滚轮的缩放倍率 |
| camera | `obliquePitch` / `topPitch` / `reversePitch` | 45 / 89.5 / 45 | 各机位俯角，单位为度 |
| camera | `minPitch` / `maxPitch` | 3 / 89.5 | 鼠标可调的俯角范围 |
| camera | `clipCamera` | `true` | 遇到方块遮挡时收近镜头 |
| camera | `minClipDistance` | 2.5 | 收镜时尽量保留的距离。近处有障碍时优先避让 |
| control | `panSensitivity` / `invertPan` / `maxPan` | 1 / `false` / 128 | 拖动灵敏度、反向拖动、最大平移半径 |
| control | `toggleKey` / `cycleKey` / `recenterKey` | 35 / 47 / 46 | 开关、切换、复位。0 表示未绑定，鼠标键码从 −100 开始 |

</details>

## 兼容性

- 已在 Forge 1614 单人世界中分别测试基础环境和启用 Neodymium 0.2.5 的环境。上图取自后者。Neodymium 是可选模组。
- 其他自由视角或回放模组接管镜头时，云台会停止跟随。建议避免同时开启多个视角模组。
- 收镜沿焦点到镜头的中心射线检测方块。平移焦点到墙内或使用特殊方块模型时仍可能出现遮挡，可按 **C** 复位。
- 反馈问题时请附上 Forge 与模组版本、复现步骤、渲染模组列表，以及去除私人信息后的截图或相关日志。

## 从源码构建

使用 **JDK 8**，将 `JAVA_HOME` 指向 JDK。项目固定使用 Gradle 5.6.4 和 ForgeGradle 1.2-1.0.12，首次构建需要联网下载依赖。

```powershell
.\gradlew.bat --no-daemon build
```

Linux 或 macOS 使用 `./gradlew --no-daemon build`。构建会运行测试和重混淆，并检查成品的版本、许可证和相机方法映射。生成的 JAR 位于 `build/libs/`，版本号由 `gradle.properties` 中的 `modVersion` 统一管理。

已有完整缓存时，可在构建命令中加入 `--offline`。Windows 上也可用 `tools\build-offline.bat` 直接打包。此备用脚本依赖已有的 Forge 1614 `forgeSrc`、`mcp-srg.srg`、LWJGL 2.9.1 和 SpecialSource 1.8.3 shaded，跳过 Gradle 测试。非默认路径可传给 `tools\build-offline.ps1` 的 `-JdkHome`、`-GradleCache` 和 `-LwjglJar`。

## 作者与许可

YunoSeng 编写并维护。俯瞰操作的灵感来自 [Town Overview](https://www.mcmod.cn/class/31667.html)。SkyDeck 是独立实现的 Forge 1.7.10 模组。

SkyDeck 源码采用 [MIT 许可](LICENSE)。Gradle Wrapper 和游戏截图中的第三方内容保留各自的许可及权利。
