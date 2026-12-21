# 构建 SkyDeck

使用 **JDK 8**，将 `JAVA_HOME` 指向 JDK。项目固定使用 Gradle 5.6.4 和 ForgeGradle 1.2-1.0.12，首次构建需要联网下载依赖。

```powershell
.\gradlew.bat --no-daemon build
```

Linux 或 macOS 使用 `./gradlew --no-daemon build`。构建会运行测试和重混淆，并检查成品的版本、许可证和相机方法映射。生成的 JAR 位于 `build/libs/`，版本号由 `gradle.properties` 中的 `modVersion` 统一管理。

已有完整缓存时，可在构建命令中加入 `--offline`。Windows 上也可用 `tools\build-offline.bat` 直接打包。此备用脚本依赖已有的 Forge 1614 `forgeSrc`、`mcp-srg.srg`、LWJGL 2.9.1 和 SpecialSource 1.8.3 shaded，跳过 Gradle 测试。非默认路径可传给 `tools\build-offline.ps1` 的 `-JdkHome`、`-GradleCache` 和 `-LwjglJar`。

## 许可与来源

YunoSeng 编写并维护。俯瞰操作的灵感来自 [Town Overview](https://www.mcmod.cn/class/31667.html)。SkyDeck 是独立实现的 Forge 1.7.10 模组。

SkyDeck 源码采用 [MIT 许可](../LICENSE)。Gradle Wrapper 遵循 [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)。游戏截图中的第三方内容保留各自的许可及权利。
