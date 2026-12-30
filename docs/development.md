# 开发与发版

[返回主页](../README.md) · [测试指南](testing.md)

## 本地开发

使用 JDK 25 和仓库自带的 Gradle Wrapper。依赖版本见 [gradle.properties](../gradle.properties)。首次构建需要联网。

| 任务 | Windows PowerShell | Linux / macOS |
| --- | --- | --- |
| 构建并运行单元测试 | `.\gradlew.bat build` | `./gradlew build` |
| 启动开发客户端 | `.\gradlew.bat runClient` | `./gradlew runClient` |

成品与源码 JAR 位于 `build/libs/`。正式代码在 `src/client/`，单元测试和客户端测试分别在 `src/test/` 和 `src/gametest/`。

加载配置异常时使用内存默认值；设置未更改时不会覆盖原文件，更改设置后会正常写回。只有选择集合变化时，保存配置才会重建已加载区块的目标索引。

## 发布

修改 [gradle.properties](../gradle.properties) 的 `mod_version`，将变更合入上游 `main`。

[CI](../.github/workflows/ci.yml) 在 PR 和主分支推送时运行构建、单元测试、语言键对照和 JAR 检查。检查通过且版本号变化时，[发布工作流](../.github/workflows/release.yml) 在 `Hanaseinya/ShowMeThoseOres` 创建预发布，自动生成说明并附上两个 JAR。

发布任务需要 `contents: write`。已有的 `v<版本>` 标签会跳过，查询标签出错时流程中止。
