# Show Me Those Ores
## ~我超，透！~

[English](README.en.md) · [下载（含预发布）](https://github.com/Hanaseinya/ShowMeThoseOres/releases) · [开发与发版](docs/development.md) · [测试指南](docs/testing.md)

>Minecraft Java 26.3 的 Fabric 客户端模组。选中方块后，隔着地形也能看到模型和描边。请仅在单人世界或明确允许透视的服务器使用。

## 更新日志

### 12/31/26
优化了渲染机制
### 12/30/26
优化了渲染机制

## 模组效果
| 关闭透视 | 开启透视 |
| --- | --- |
| ![石墙遮挡矿石](https://raw.githubusercontent.com/Hanaseinya/ShowMeThoseOres/v1.0.0/docs/screenshots/overlay-disabled.png) | ![石墙后显示九个钻石矿石](https://raw.githubusercontent.com/Hanaseinya/ShowMeThoseOres/v1.0.0/docs/screenshots/overlay-enabled.png) |

## 安装

1. 准备 Java 25、Fabric Loader 0.20.1 或更高版本，以及适配 Minecraft 26.3 的 [Fabric API](https://modrinth.com/mod/fabric-api)。
2. 下载 `showmethoseores-<版本>.jar`，将它和 Fabric API 放入游戏实例的 `mods/` 目录。无需安装 `-sources.jar`。
3. 可选装 Sodium。若使用 Iris 1.11.7，请避开 Sodium 0.9.4，v1.0.0 曾搭配 Sodium 0.9.3 beta 测试。

## 使用

进入 **选项 → 视频设置 → Show Me Those Ores**。未安装 Sodium 时，入口在视频设置列表末尾。

首次使用时透视关闭，目标列表为空。打开方块选择器，搜索方块，点击左栏添加、右栏移除，也可以直接选择“常用矿物”。完成后启用透视。

![方块选择器，左侧为可选方块，右侧为已选方块](https://raw.githubusercontent.com/Hanaseinya/ShowMeThoseOres/v1.0.0/docs/screenshots/block-picker.png)

*截图来自 v1.0.0。*

可设置搜索半径（2–16 区块，默认 4）、可见目标上限（256–4096，默认 1536）、不透明度（20%–100%，默认 85%）以及描边开关和颜色。目标过多时优先渲染与玩家y轴偏差较小的目标。配置保存在 `config/showmethoseores.json`。

透视只显示普通烘焙模型中的几何部分。仅靠特殊渲染器绘制的内容不会显示，实际效果还会受到资源包和光影影响。

[MIT 许可证](LICENSE)
