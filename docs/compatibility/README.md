# 兼容范围

[文档目录](../README.md)

本页适用于 **Minecraft 1.20.1 / Forge**。接口检查、算法验证与整合包实机验收是不同范围，未列出的版本不能沿用已有结论。

## Voxy 与加载器

| 项目 | 当前记录 |
| --- | --- |
| Minecraft / Java | 1.20.1 / Java 17 |
| 加载器 | Forge 47.x |
| VSS | 0.3.7；两端使用同次构建；协议 53 |
| 原生 Forge Voxy 检查基线 | Neo Voxy `0.3.1-forge-client`；SAKM3R Voxy `1.2.7`、`1.2.8+forge-1.20.1` |

预测和真实体素共同由 Voxy 构网、细化与绘制。Voxy 分支的具体接口仍需匹配；名称相同或版本号接近不能代替实际验证。历史逐项适配清单见 [0.3.5 核对记录](../history/releases/release-0.3.5-mod-compatibility-20261006.md)，其中旧渲染器与旧配置说明按当时版本解读。

上表是实际 JAR 的接口、字节码和离线执行检查范围，不表示这些组合已经完成整合包内的画面验收。QuickLAW `0.2.6-alpha-polished.5` 的 JAR 声明为 **Fabric** 模组；历史兼容检查使用过该文件，但它不是原生 Forge 发行包，不能据此保证 Connector 环境可用。

Neo Voxy `0.3.5-alpha.2-mc1.20.1-forge-client` 的上游源码保留了 VSS 使用的 `WorldIdentifier.of(Level)` 和 `rawIngest(WorldIdentifier, LevelChunkSection, int, int, int, DataLayer, DataLayer)` 入口；当前尚未取得玩家所用的实际 JAR 和完整客户端日志，未纳入该版本的完整运行验证。[其 Forge 说明](https://github.com/NHblock-Johnsnow/neo-voxy-multiversion/blob/multiversion/editions/forge-1.20.1-client/README.md)要求 Embeddium 0.3.31+，Oculus 1.8.0+ 为可选项，不依赖 Sinytra Connector。

收到服务端数据、Voxy 接受入队和最终显示远景是不同阶段。`acceptedMeans=enqueued-not-rendered` 仅说明原生入口接受了任务；`strict.active=false` 表示预测交接排序未启用，`voxyVisibility=unrestricted` 表示 VSS 没有限制 Voxy 显示。这些日志不能单独判定渲染器已经工作，也不能用来认定整个分支不兼容。

## UltraTerraForged

新增 UTF `1.0.3` 的明确预测适配，覆盖本项目对应的游戏与加载器版本。预设和噪声同步后初始化上下文，保留 UTF 原生 Java 滤波，读取其单参数地形字段及绝对水位，并独立释放世界缓存。逐版本发布包、离线验证范围及实机边界见 [UltraTerraForged 兼容说明](ultraterraforged.md)。

## Xaero 世界地图

客户端安装 [Xaero's World Map](https://modrinth.com/mod/xaeros-world-map) 后，VSS 会把服务端发送的真实远景列写入世界地图，不要求安装 Voxy。原版已经加载的近处区块仍由 Xaero 自己绘制。

预测地形和植被转换为 Xaero 地图的模块暂时停用。VSS 的 Rust / Java 远景预测继续使用 Voxy 渲染；已经保存到 Xaero 的预测地图内容会保留，之后到达的真实数据仍可覆盖。

该功能默认开启，可在 VSS 的 Embeddium/Sodium 设置页控制，需要临时关闭地图写入时执行 `/vssclient xaero disable`，恢复时执行 `/vssclient xaero enable`。执行 `/vssclient xaero reload` 会清除当前服务器所有维度的客户端列存在性记录并自动重新请求已有 LOD 缓存。

Xaero 支持下限仍为 1.40.0。本次分别检查了 NeoForge 1.21.1 和 Forge 1.20.1 对应的 1.40.16、1.45.0、1.46.0 发布 JAR，写入、保存及来源识别接口均通过检查；其他版本和整合包组合仍需验证。反射接口不兼容时，Xaero 桥接会自动停用，不影响 VSS/Voxy 的 LOD 功能。当前状态见 [0.3.7 说明](../user-guide/upgrade.md#xaero-世界地图)。

## Forge 1.20.1 地形模组版本

本仓库 JAR 的游戏版本为 **Minecraft 1.20.1 / Forge**。下表只列对应平台已有的资源或专项兼容检查，完整整合包的画面仍需实机验证：

| 地形模组 | Forge 1.20.1 核对版本 | 预测路径与边界 |
| --- | --- | --- |
| WWOO | `2.0.0` | 检查发行包生物群系、放置阶段和受支持地表修改；未验收所有整合包配置 |
| Tectonic | `3.0.17` | 检查对应 1.20.1 密度图与噪声资源；未知节点保留适用的 Java 兼容路径 |
| Lithostitched | `1.4.11` | 保留对应平台 codec 与回退适配；不能套用 NeoForge 1.21.1 的类级测试结论 |

详细资料见 [Forge 地形兼容记录](../history/worldgen/wwoo-tectonic-lithostitched-1.20.1-compat-20260923.md)。FreeTerraForged、ReTerraForged 和 Epic Terrain 的已验证 NeoForge 1.21.1 版本单独列在 [模组适配核对表](../history/releases/release-0.3.5-mod-compatibility-20261006.md)，不作为本仓库的 Forge 1.20.1 发行包验证。

Rust 样条现在保留数据包内重复/未排序控制点，并按 Minecraft `CubicSpline` 的二分查找求值；不会擅自排序或合并。对于随高度变化的 `cache_2d`，原生图构建返回明确的不支持原因，客户端保留已经解码的 Minecraft Java 采样器。诊断仍受 debug 模式控制。

这些是各自生成配置的适配结果，不代表多个地形生成模组可以任意叠加；数据包覆盖、TerraBlender 扩展和特定整合包的光影仍需分别验证。

## FreeTerraForged / ReTerraForged

已同步 [ETcodehome/FreeTerraForged](https://github.com/ETcodehome/FreeTerraForged) 新旧接口的公共适配代码。正式 JAR 的实际验证在 Minecraft 1.21.1 / NeoForge 上完成，版本为 `1.0.0`、`1.0.0015–1.0.0023` 和 `0.0.6005`；这些 NeoForge 1.21.1 文件不能放入本仓库的 Forge 1.20.1 环境，当前没有对应上游 1.20.1 发布包的实测结论。适配自动识别新旧命名空间，服务器同步实际预设与噪声注册表，客户端按维度设置初始化上下文，并保留新版地下生物群系设置。粗模使用模组自己的点估算；更细地形读取逐方块侵蚀缓存，继续沿用近处/望远镜优先调度。河流、湖泊与湿地水面使用模组的水文高度函数；预测专用地形缓存会在工作线程结束后释放。

FreeTerraForged 正式版 `1.0.0` 与旧版 `0.0.6005` 的侵蚀、平滑、坡度和海滩检测已由预测专用挂钩批量交给 Rust；旧版保留海滩修正，新版按预设执行高山高度压缩，并使用独立的地形高度缩放与完整种子转换。九个构建则使用其自身的 `TerrainFilters` Java 算法和区块区域缓存，不套用旧瓦片算法；重建实际生成计划，并在对应版本同步服务器的群系替换配置。普通服务器生成器不注册旧 Rust 挂钩。Perlin/Perlin2、Simplex/Simplex2、白噪声、基础组合噪声、密度量化和线性样条也已有原生实现。大陆、河网、气候、部分噪声及其地表/装饰扩展仍使用 Java，完整 FreeTerraForged 生成器尚未全部迁入 Rust。已用发布 JAR 验证数值，0020–0023 已补充真实气候 Mixin 转换回归，完整整合包与最终画面仍需实机验证。瀑布流动、河岸补块等区块后处理不保证逐方块复现；已有真实列仍由 Voxy 覆盖。此适配不代表原始 RTF 的所有分支、任意地形模组叠加或 TerraBlender 扩展都已兼容。验证范围见 [FreeTerraForged 专项说明](freeterraforged.md)。
