# iosApp

## 基本信息

- 类型：iOS 宿主工程
- 目录：`iosApp/`
- 技术：SwiftUI + Xcode project
- 主要职责：承载 iOS 应用入口并集成共享 `ComposeApp` Framework

## 责任

`iosApp` 不承载核心业务实现，主要负责：

- iOS App 生命周期入口
- SwiftUI 根视图
- Xcode 工程配置与资源
- 集成共享 Kotlin/Native Framework

## 启动 / 构建

- 使用 Xcode 打开 `iosApp/iosApp.xcodeproj`
- 运行 `iosApp` target

## 关键入口

- App 入口：[`iosApp/iosApp/iOSApp.swift`](/Volumes/D/codex/KotlinProject/iosApp/iosApp/iOSApp.swift)
- 根视图：[`iosApp/iosApp/ContentView.swift`](/Volumes/D/codex/KotlinProject/iosApp/iosApp/ContentView.swift)
- Xcode 配置：[`iosApp/Configuration/Config.xcconfig`](/Volumes/D/codex/KotlinProject/iosApp/Configuration/Config.xcconfig)

## 依赖关系

- 依赖 `composeApp` 生成的 iOS static framework
- 实际业务 UI 与状态仍主要来自共享代码

## 关键目录

- `iosApp/iosApp`
  SwiftUI 源码与资源
- `iosApp/iosApp.xcodeproj`
  Xcode 工程文件
- `iosApp/Configuration`
  工程配置

## 变更边界

- 改 iOS 宿主启动和系统能力接入时修改这里
- 改共享业务页面时不要优先从这里下手，应先检查 `composeApp`

## 常见任务

- 配置 Bundle、图标、签名
- 添加 iOS 原生容器层能力
- 处理共享页面在 iOS 上的宿主接入问题

## 注意事项

- 当前仓库的主业务逻辑不在 `iosApp`
- 如果 iOS 要接入更多原生能力，建议通过明确的桥接层暴露给共享代码，而不是直接耦合 domain/data
