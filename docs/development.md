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

每次推送到 `main` 都会运行 [CI](../.github/workflows/ci.yml)，构建并执行单元测试、语言键对照和 JAR 检查。PR 只运行 CI。发布构建无需修改 `mod_version`。

[发布工作流](../.github/workflows/release.yml) 在上游仓库发布。发布前检查 `main`，若已有更新提交，则跳过本次发布并清理本次产物。请在 [Releases](https://github.com/Hanaseinya/ShowMeThoseOres/releases) 中查找 **Latest build**，其中包含成品和源码 JAR。

新预发布成功后，清理任务按工作流运行序号和重试次数保留最新构建，删除旧的自动预发布及其标签（`build-<运行序号>-<尝试次数>`），以及本工作流已完成或已发布的更早主分支 `jars` 构建产物。正式版、手动发布和运行日志保留。发布任务需要 `contents: write` 和 `actions: write`。
