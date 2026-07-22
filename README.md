# BNes Fork

<p align="center">
  <img width="160" src="icon.png" alt="BNes logo">
</p>

在 Minecraft 服务器中运行 NES 游戏的地图模拟器插件。本项目基于
[MoeWhite19/BNes](https://github.com/moewhite19/BNes) 和
[Nestalgia](https://github.com/tiagohm/nestalgia) 作为模拟核心继续维护。

> [!WARNING]
> 这是社区维护的 Fork，并非原项目的官方发行版。本 Fork 的移植、排错和部分代码修改使用了
> OpenAI Codex 辅助。AI 辅助代码可能仍存在未发现的问题，请在正式服务器部署前自行测试并备份数据；
> 使用者需要自行承担兼容性和数据风险。

## Fork 功能

- 适配 Paper 1.21.1、Java 21 和现代 Gradle 构建。
- 声明支持 Folia 调度环境。
- 通过 JitPack 引入并使用 Shadow JAR 打包 Nestalgia 模拟器核心。
- 接入 Plasmo Voice 空间音频，将 NES 的 48 kHz 游戏声音实时编码为 Opus 并发送给附近玩家。
- 修复 Plasmo Voice 音频断续、错误 PCM 帧导致的杂音、缓冲延迟、重连和资源清理问题。
- 在 Plasmo Voice 中使用项目 `icon.png` 作为 BNes 音源图标。
- 修复远程玩家和独立服务器看不到游戏画面的问题；地图包优先通过 PacketEvents 发送，
  未安装时依次回退到 ProtocolLib 和原生 Paper/NMS，并为后加入的观察者同步完整首帧。
- GitHub Actions 自动执行构建；发布 GitHub Release 时自动上传插件 JAR，并在发布说明为空时生成更新日志。

## 环境要求

- Java 21
- Paper 1.21.1 或兼容服务端
- [Plasmo Voice](https://modrinth.com/plugin/plasmo-voice) 服务端插件和对应客户端模组（播放游戏声音所需）
- [PacketEvents](https://github.com/retrooper/packetevents)（可选，推荐的地图数据包发送后端）
- [ProtocolLib](https://github.com/dmulloy2/ProtocolLib)（可选，PacketEvents 不可用时的备用后端）
- Vault（可选，仅经济功能需要）
- 支持坐下的椅子插件（推荐；也可以使用矿车代替）

## 安装与使用

1. 从本仓库的 [Releases](https://github.com/Aruvelut-123/BNes-Fork/releases) 下载 JAR，放入服务端 `plugins` 目录。
2. 启动一次服务器，在 `plugins/BNes-Fork/roms` 中放入你有权使用的 NES ROM。
3. 使用 `/bnes create <实例名>` 创建游戏机，或在末尾加入 `min` 参数创建单地图版本。
4. 把生成的地图挂在墙上。坐在椅子上右键地图即可加入游戏。
5. 最多支持两名玩家同时游玩。要听到游戏声音，服务端与客户端都必须正确安装并连接 Plasmo Voice。

插件还会生成 `non_card.nes`，在新游戏机没有卡带或 ROM 无效时用作默认画面。

从旧版 `BNes` 升级时，请先关闭服务器，再把原来的 `plugins/BNes` 数据目录重命名或移动为
`plugins/BNes-Fork`，否则新插件会创建一套空配置。

## 命令与权限

- `/bnes`：显示当前玩家可用的帮助。
- `/bnes reload`：重载并规范化配置与语言文件，权限 `bnes.command.reload`。
- `/bnes create <实例名> [min]`：创建游戏机，权限 `bnes.command.create`。
- `/bnes map <实例名> [玩家]`：获取游戏机地图，权限 `bnes.command.map`。
- `/bnes close <实例名>`：关闭游戏机，权限 `bnes.command.close`。
- `/bnes showfps`：切换 FPS 显示，权限 `bnes.command.showfps`。
- `/bnes rename <实例名> <新名称>`：重命名实例，权限 `bnes.command.rename`。
- `/bnes card <URL/文件名>`：获取本地卡带或下载 iNES ROM，权限 `bnes.command.card`。
- `/bnes menu [页码]`：打开卡带菜单，权限 `bnes.command.menu`。
- `/bnes saves [页码]`：管理个人存档（左键下载为物品，右键删除）。
- `/bnes speed [百分比]`：查看或修改 Nestalgia 模拟速度。

## 默认按键映射

| Minecraft 操作 | NES 按键 |
| --- | --- |
| 移动方向 | 方向键 |
| 跳跃 | A |
| 交换副手 | B |
| 左键地图 | Select |
| 右键地图 | Start |
| 同时按 Start 和 A | 重置游戏 |
| 同时按 Select 和 A | 写入个人存档文件 |

按键可以在插件配置文件中修改。

## 本地构建

```bash
./gradlew clean build
```

Windows 可以运行：

```powershell
.\gradlew.bat clean build
```

构建产物位于 `build/libs/`。请确保 Gradle 本身运行在 JDK 21 上。

## 自动发布

在 GitHub 上发布 Release 后，`Release` 工作流会检出对应标签、使用 git-cliff 从提交记录生成当前版本
更新日志、执行完整构建并把 `build/libs/BNes-Fork-*.jar` 上传为 Release 附件。配置
`MODRINTH_TOKEN` 与 `MODRINTH_PROJECT_ID` 仓库 Secret 后，同一工作流还会发布到 Modrinth，并标记支持
Minecraft `1.21.x`、`26.1.x`、`26.2` 以及 Paper、Spigot、Folia。

## 许可证与致谢

本项目沿用仓库中的 [LICENSE](LICENSE)。感谢 BNes 原作者、Nestalgia 项目以及所有相关依赖的维护者。
