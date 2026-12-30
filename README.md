# Show Me Those Ores

面向 **Minecraft Java 26.3 / Fabric** 的纯客户端方块透视模组。目标方块以单批次几何提交到独立的始终置顶渲染阶段，因此即使被不透明地形、实体或其他方块完全遮挡，也能显示出来。

> 仅限客户端使用。请只在允许此类客户端模组的服务器或单人世界中使用。

## 下载与安装

当前统一版本为 **1.0.0**，可直接从 GitHub Release 下载：

- Release：<https://github.com/Hanaseinya/ShowMeThoseOres/releases/tag/v1.0.0>
- 成品文件名：`showmethoseores-1.0.0.jar`
- 仓库内副本：`dist/showmethoseores-1.0.0.jar`
- 本地构建路径：`build/libs/showmethoseores-1.0.0.jar`

把 JAR 放入 Minecraft 26.3 Fabric 实例的 `mods` 目录。Fabric API 为必需依赖，Sodium 为可选依赖。

## 1.0.0 功能

### 渲染

- 支持任意客户端已注册方块，包含模组或数据包添加的方块。
- 使用方块真实模型、贴图资源包和染色层，不是简单彩色方框。
- 默认只选择视锥内距离最近的 **1536** 个方块，可在 256–4096 间调整。
- 默认搜索半径为 **4 区块**，可在 2–16 区块间调整。
- CPU 视锥裁剪、原始类型有界最大堆、`BlockState` 模型缓存。
- 所有目标方块合并成一个方块批次和一个描边批次，仅输出朝向摄像机的外侧面。
- 使用原版 `translucentMovingBlock` 与 `linesTranslucent` 管线，兼容 Sodium 与 Iris。
- 目标方块独立于 Sodium 可见性图，直接进入 `ALWAYS_ON_TOP` 渲染阶段。
- 模组列表图标与 Sodium 视频设置图标使用远古残骸顶面贴图。

### 界面

- 方块选择器采用 Sodium 视频设置风格。
- 顶部搜索框，下方左右等宽两栏：左侧全部方块，右侧已选方块。
- 点击左栏加入选择，点击右栏移除选择。
- 两栏分别支持滚轮、轨道点击和滑块拖动。
- 鼠标悬停时显示 Sodium 青色背景、高亮文字和左侧强调条。
- 方块名前不带 `✓`、`[]` 等前缀。
- 保留“常用矿物”“清空已选”和“完成”按钮。
- 完整中英文语言文件。

### 配置

- 已完全移除 `#minecraft:ores` 选项与运行时逻辑。
- `selectedBlocks` 是唯一的选择来源。
- 配置版本为 `v3`，旧配置中的 `useOreTag` 会被自动忽略。
- 默认不强制渲染任何方块：

```json
{
  "configVersion": 3,
  "enabled": false,
  "renderDistanceChunks": 4,
  "maxVisibleBlocks": 1536,
  "opacityPercent": 85,
  "outlineMode": "ON",
  "outlineColor": "GOLD",
  "selectedBlocks": []
}
```

## 游戏内设置

### 已安装 Sodium

进入 **选项 → 视频设置 → Show Me Those Ores**，可设置：

- 启用或禁用透视
- 渲染距离：2–16 区块
- 最多渲染方块数：256–4096
- 叠加不透明度：20%–100%
- 方块描边开关和颜色
- 打开双栏方块选择器

### 未安装 Sodium

进入 **选项 → 视频设置**，点击列表末尾的 **Show Me Those Ores...**。

配置文件位置：

```text
config/showmethoseores.json
```

## 运行环境

| 组件 | 已验证版本 |
| --- | --- |
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.0+26.3；0.165.2+26.3 可运行 |
| Java | 25 |
| Sodium（可选） | 0.9.3-beta.1、0.9.4 公开 Config API |
| Iris（可选） | 1.11.7+mc26.3 |
| Fabric Loom | 1.20-SNAPSHOT |

Iris 1.11.7 与 Sodium 0.9.4 自身不兼容，使用 Iris 时请保持实例使用的 Sodium 0.9.3 beta 组合。

## 构建与测试

重新构建：

```powershell
.\gradlew.bat build
```

运行客户端 GameTest：

```powershell
$env:JAVA_TOOL_OPTIONS='-Dfabric.client.gametest -Dfabric.client.gametest.modid=showmethoseores'
.\gradlew.bat runClient --no-daemon
```

GameTest 会自动验证：

- 原版视频设置入口与独立回退设置界面
- Sodium 视频设置页面与图标
- 双栏方块选择器
- 石墙后矿石透视的截图差异
- 1536 个目标方块的密集压力场景
- Sodium 0.9.3 + Iris 1.11.7 + Clarity 光影组合

## 兼容性与限制

- 支持标准 `RenderShape.MODEL` 方块，资源包替换模型同样生效。
- 箱子、告示牌、床、横幅和流体等特殊渲染方块不会作为透视目标显示。
- 透明方块与交叉模型使用原版渲染类型。
- 不会修改服务端数据，也不会向服务器发送额外数据包。

## 目录结构

```text
src/client/java/com/showmethoseores/
├─ client/
│  ├─ ShowMeThoseOresClient.java
│  ├─ gametest/
│  ├─ integration/sodium/
│  ├─ mixin/
│  ├─ render/
│  └─ ui/
└─ config/
```