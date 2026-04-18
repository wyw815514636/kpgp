# KotlinProject AI Context

## 项目概览

`KotlinProject` 是一个 Kotlin Multiplatform 项目，当前面向 Android、iOS 和 Desktop (JVM) 三端。仓库目前只有一个 Gradle 模块 `:composeApp`，共享 Compose UI、业务逻辑和数据访问；`iosApp` 作为 SwiftUI 宿主承载 iOS 启动入口。

当前仓库已不再是纯模板工程，`composeApp` 中已经实现了一个“股票趋势分析控制台”功能，用于维护 A 股股票列表、保存 API Token/参数，并按多周期 K 线计算趋势与突破/跌破信号。
当前该控制台还新增了一个“短线 5 天龙头池”tab，可从麦蕊接口拉取近 5 个有效交易日的涨停/强势/炸板候选，计算龙头池并本地缓存结果。
“股票增删”tab 目前还支持按价格区间批量筛选沪深主板非 ST 股票并写入本地保存列表，同时支持一键清空全部已保存股票。

## 技术栈

- Kotlin `2.3.20`
- Compose Multiplatform `1.10.3`
- Android Gradle Plugin `8.11.2`
- Kotlinx Serialization `1.9.0`
- Ktor Client `3.3.1`
- Multiplatform Settings `1.1.1`
- Material 3
- Kotlin Coroutines + Flow

## 仓库结构

```text
.
├── composeApp/        # 共享 KMP 模块，包含 Android/Desktop/iOS 共享代码与 Android 入口
├── iosApp/            # iOS SwiftUI 宿主工程
├── gradle/            # 版本目录与 wrapper
├── docs/              # 项目接管与 AI 上下文文档
├── build.gradle.kts   # 根项目插件声明
└── settings.gradle.kts
```

## App / Module 地图

### Apps

- `composeApp`
  共享 Compose Multiplatform 应用模块，承担 Android APK、Desktop 可执行程序、iOS Framework 输出。
- `iosApp`
  iOS 宿主工程，负责 Xcode 工程、SwiftUI 启动和集成共享 `ComposeApp` Framework。

### 关键模块/能力

- `feature.stocktrend`
  当前最核心的业务功能，已按 `di / data / domain / presentation` 物理拆分到 `feature/stocktrend` 目录树。
- `trend`
  趋势分析算法与 K 线模型，供 `feature.stocktrend` 数据层/领域层组合使用。
- 平台入口
  Android `MainActivity`、Desktop `main.kt`、iOS `MainViewController.kt` + SwiftUI 宿主。

## 核心功能地图

- 股票趋势分析控制台
  维护股票代码列表
  支持直接输入 6 位沪深主板代码，确认时自动补 `.SH/.SZ`
  支持在“股票增删”页输入最低价/最高价，按价格区间批量添加沪深主板非 ST 股票
  支持一键清空全部已保存股票
  保存 Mairui API Token 与拉取条数
  “一键刷新”优先拉取并计算日 K
  支持在“龙头池”页刷新近 5 个有效交易日的短线龙头池，并显示实际查得数量
  龙头池结果会缓存到本地，刷新失败时保留上次成功结果
  支持在临时分析页输入一次性股票代码并独立计算
  展开详情后按需拉取周/30 分/5 分 K 线并计算
  在共享 Compose UI 中展示状态、龙头池、临时分析、股票管理、配置五个页面

## 架构约束

- 当前会话所有代码改动默认遵循 `android-clean-mvi`
- 依赖方向应保持 `presentation -> domain -> data`
- `domain` 不依赖 Android SDK
- `presentation` 通过 `UseCase` 驱动状态变更，不直接触达数据实现
- 页面状态使用 `UiState`
- 一次性消息通过 `UiEffect`
- DTO / Entity / UI 状态应明确分离

## 代码事实与推断

### 代码事实

- `settings.gradle.kts` 当前只包含 `:composeApp`
- `composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend` 下已按 `di / data / domain / presentation` 拆分股票趋势功能源码
- `composeApp/src/commonTest` 下已存在 UseCase、ViewModel、Repository、算法相关测试
- `App.kt` 当前直接通过 `StockTrendModule.provideViewModel()` 组装依赖并渲染首页
- 状态页的结果筛选、趋势文案和周期说明已下沉到 presentation，`App.kt` 更接近只做渲染与 Intent 分发
- `App.kt` 当前已收敛为应用入口与宿主装配，状态页/股票管理页/配置页 UI 已拆到 `feature/stocktrend/presentation/ui`
- 股票趋势功能当前新增“龙头池”tab，通过独立的 `LeaderPoolRepository` / `UseCase` 链路拉取近 5 个有效交易日的涨停/强势/炸板候选，计算短线龙头池并缓存到 `Settings`
- 股票趋势功能当前在“股票增删”tab 额外提供价格区间批量添加与一键删除全部能力；批量添加通过远端列表 + 批量实时价格接口筛出符合条件的沪深主板非 ST 股票，并与现有 symbols 去重合并
- 股票趋势功能当前额外提供“临时分析”tab，可输入多个一次性股票代码做独立分析；结果与详情展开只保存在临时 `UiState`，不会写入已保存 symbols
- 股票代码输入规则当前已收敛到 domain：支持纯 6 位数字输入，并在确认时按沪深主板规则自动补 `.SH/.SZ`；不接受创业板、科创板和深市主板存托凭证区间
- 股票趋势状态页当前采用“两阶段加载”：`AnalyzeAll` 只回填日 K 结果，周/30 分/5 分详情在展开卡片时懒加载，并在当前会话内复用已加载结果
- `composeApp/build.gradle.kts` 当前声明 Android、iOS Arm64/iOS Simulator Arm64、Desktop JVM 三个目标，并为不同平台接入 OkHttp / Darwin / CIO Ktor Client

### 推断

- 仓库仍处于单功能快速演进阶段，尚未拆分成独立 `core`、`domain`、`data` Gradle 模块，且共享业务代码仍偏向“单模块内按 package 分层”
- iOS 目前主要作为共享 UI/逻辑的宿主接入，业务入口仍以 `composeApp` 为中心

## 常用命令

```bash
./gradlew :composeApp:assembleDebug
./gradlew :composeApp:run
./gradlew :composeApp:allTests
```

iOS 运行方式：在 Xcode 中打开 [`iosApp`](../iosApp) 并运行。

## 已知风险

- `StockTrendViewModel` 当前不再在类内硬编码默认 `CoroutineScope/Dispatcher`，改为由装配层注入运行 scope 与时间提供器，便于测试与生命周期托管
- `StockTrendModule` 直接 new `StockTrendRepositoryImpl()`，依赖注入还未抽象成可替换装配层
- `trend` 包与 `feature.stocktrend` 包并存，未来如果功能继续扩张，可能需要更清晰的共享算法边界
- 虽然股票趋势功能已完成 feature 目录拆分，但仍处于单 Gradle 模块内；若继续扩张，后续仍可能需要把共享能力上移到 `core` 或独立模块
- 远程 API 依赖 Mairui 服务与用户 Token，可用性受外部网络与密钥影响
- 价格区间批量添加当前通过多批次实时接口聚合结果；若部分批次失败，当前实现会导致本次查得股票数量波动，后续仍需补失败批次提示或重试策略

## 当前接管目标

- 为整个仓库建立持久化项目文档基线
- 明确多平台入口、共享模块职责和股票趋势分析主流程
- 降低后续继续按 Clean Architecture + MVI 演进时的重复扫描成本

## 会话启动建议

1. 先读本文件，把握仓库范围与核心模块
2. 如果改动股票趋势功能，继续读 `docs/features/stock-trend-console.md`
3. 如果改共享模块结构，读 `docs/apps/composeApp.md` 与 `docs/modules/stocktrend-shared.md`
4. 若涉及 iOS 宿主接入，再读 `docs/apps/iosApp.md`
5. 最后查看 `docs/refactor-log.md` 获取最近一次文档/改动记录
