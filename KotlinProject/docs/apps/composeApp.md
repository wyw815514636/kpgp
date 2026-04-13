# composeApp

## 基本信息

- 类型：Kotlin Multiplatform 共享应用模块
- Gradle 模块：`:composeApp`
- 目标平台：Android、iOS Framework、Desktop JVM
- 主要职责：共享 UI、业务逻辑、数据访问、平台适配入口

## 责任边界

`composeApp` 是仓库的核心实现区。当前它同时承载：

- 共享 Compose 页面与状态管理
- 股票趋势业务的 domain/data/presentation 代码
- Android Activity 与 Desktop main 入口
- iOS `UIViewController` 桥接入口

当前代码已经同时在逻辑 package 与物理目录上拆成 `feature/stocktrend/{di,data,domain,presentation}` 与 `trend`。`App.kt` 主要保留应用入口与宿主装配，页面 UI 已拆到 `feature.stocktrend.presentation.ui`。

如果未来仓库规模变大，这个模块最可能先拆出 `core` 或独立 feature module。

## 启动 / 构建 / 测试

```bash
./gradlew :composeApp:assembleDebug
./gradlew :composeApp:run
./gradlew :composeApp:allTests
```

## 入口点

- Android: [`composeApp/src/androidMain/kotlin/org/example/project/MainActivity.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/androidMain/kotlin/org/example/project/MainActivity.kt)
- Desktop: [`composeApp/src/jvmMain/kotlin/org/example/project/main.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/jvmMain/kotlin/org/example/project/main.kt)
- iOS bridge: [`composeApp/src/iosMain/kotlin/org/example/project/MainViewController.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/iosMain/kotlin/org/example/project/MainViewController.kt)
- Shared app root: [`composeApp/src/commonMain/kotlin/org/example/project/App.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/App.kt)

## 依赖地图

### 外部依赖

- Compose Runtime / Foundation / Material 3 / UI
- AndroidX Lifecycle Compose
- Ktor Client
- Kotlinx Serialization
- Multiplatform Settings

### 内部依赖关系

- `App.kt` 依赖 `feature.stocktrend.presentation`
- `feature.stocktrend.presentation` 依赖 `feature.stocktrend.domain`
- `feature.stocktrend.data` 实现 `feature.stocktrend.domain.StockTrendRepository`
- `feature.stocktrend.data` 调用 `trend.ShortTermTrendAnalyzer`

## 关键目录

- `composeApp/src/commonMain/kotlin/org/example/project`
  共享代码根目录，包含 `App.kt` 与按 feature 分层后的业务目录
- `composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend`
  股票趋势功能目录，按 `di / data / domain / presentation / presentation/ui` 组织
- `composeApp/src/commonMain/kotlin/org/example/project/trend`
  趋势分析算法与 K 线服务
- `composeApp/src/commonTest/kotlin/org/example/project`
  共享测试
- `composeApp/src/androidMain`
  Android 平台代码与资源
- `composeApp/src/iosMain`
  iOS 平台桥接
- `composeApp/src/jvmMain`
  Desktop 平台入口

## 集成点

- Android 通过 `ComponentActivity#setContent { App() }` 承载共享 UI
- Desktop 通过 Compose Window 直接渲染 `App()`
- iOS 通过共享 Framework 提供 `MainViewController`
- 远程行情来自 Mairui API
- 本地持久化通过 Multiplatform Settings

## 变更边界

- 改 UI 交互或页面结构：优先检查 `feature.stocktrend.presentation`、`feature.stocktrend.presentation.ui` 与 `App.kt`
- 改业务规则：优先检查 `feature.stocktrend.domain`
- 改接口调用或缓存策略：优先检查 `feature.stocktrend.data`
- 改趋势算法：优先检查 `trend/ShortTermTrendAnalyzer.kt`

## 常见任务

- 新增一个股票趋势相关 intent/effect/state
- 调整 Token、limit 等配置保存逻辑
- 扩展时间周期或趋势计算规则
- 为多平台入口增加启动参数或平台特有适配

## 注意事项

- 当前 DI 为轻量 object 装配，不是完整的依赖注入框架
- `App.kt` 已明显收敛为入口与宿主层，继续扩展时应优先把页面交互和展示映射留在 `presentation` / `presentation.ui`
- 共享业务代码已经完成 feature 目录物理落地，但仍处于单 Gradle 模块内；如果后续功能继续增长，再考虑拆出 `core` 或独立 feature module
- 若继续遵循本会话的 `android-clean-mvi`，新增功能时应优先按 `feature/<name>/{presentation,domain,data}` 组织
