# 测试与画面验证

[返回主页](../README.md) · [构建与 CI](development.md)

在仓库根目录执行下列命令。Linux 和 macOS 将 `.\gradlew.bat` 换成 `./gradlew`。

| 任务 | 命令 |
| --- | --- |
| 仅运行单元测试 | `.\gradlew.bat test` |
| 本地客户端 GameTest | `.\gradlew.bat runClientGameTest` |

GameTest 需要图形环境，仅在本地手动运行。它会修改独立运行目录中的配置，请勿指向日常游戏实例。执行 `clean` 前请先复制需要保留的截图和日志。

```text
build/run/clientGameTest/
├── config/
├── logs/latest.log
└── screenshots/
```

## 自动断言

- 石墙场景至少选中 9 个目标，启用透视后截图中心区域出现明显变化。
- 只留一个名额时，较近的空模型不会挤掉较远的钻石矿石。
- 密集场景选满默认的 1536 个目标，启用前后的截图有明显差异。目标数来自筛选结果，FPS 仅作记录。

## 人工检查

- 对照设置页和选择器截图，实际点击入口并检查添加、移除和保存操作。截图不会自动判定布局是否正确。
- 用相同世界、视角和目标数量对照旧版与新版。将上限从 4096 调低至 256，观察近处目标、视锥边缘、群系染色和随机模型。重载资源并切换世界，检查画面是否正常刷新。
- 分别验证无 Sodium、安装 Sodium、Sodium 搭配 Iris 与光影的情况。记录实际版本、画面和帧耗时。默认 GameTest 使用 Sodium，未覆盖无 Sodium 和 Iris 光影组合。
