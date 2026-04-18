# stocktrend-shared

## 基本信息

- 所在模块：`:composeApp`
- 代码范围：`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend` 与 `composeApp/src/commonMain/kotlin/org/example/project/trend`
- 角色：共享股票趋势分析能力

## 责任

这个共享模块承担两件事：

- `feature.stocktrend`
  管理股票列表、配置保存、价格区间批量选股、多周期分析请求、短线龙头池计算与 MVI 状态流
- `trend`
  提供 K 线模型、趋势识别、趋势线拟合与突破/跌破信号分析

当前实现上，`feature.stocktrend` 已按 `di / data / domain / presentation` 物理拆到 feature 目录树中。

## 核心文件

- DI 装配：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/di/StockTrendModule.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/di/StockTrendModule.kt)
- Domain Model：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/domain/StockTrendModels.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/domain/StockTrendModels.kt)
- Repository / UseCase：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/domain/StockTrendRepository.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/domain/StockTrendRepository.kt) 与 [`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/domain/StockTrendUseCases.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/domain/StockTrendUseCases.kt)
- Data Source / RepositoryImpl：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/StockTrendDataSources.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/StockTrendDataSources.kt) 与 [`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/StockTrendRepositoryImpl.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/StockTrendRepositoryImpl.kt)
- 龙头池 Data Source / RepositoryImpl：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/LeaderPoolDataSources.kt`](/Volumes/D/codex/kpgp/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/LeaderPoolDataSources.kt) 与 [`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/LeaderPoolRepositoryImpl.kt`](/Volumes/D/codex/kpgp/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/LeaderPoolRepositoryImpl.kt)
- Presentation Contract / Mapper / ViewModel：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendContract.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendContract.kt)、[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendPresentationMappers.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendPresentationMappers.kt)、[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendViewModel.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendViewModel.kt)
- 页面 UI：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/StockTrendScreen.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/StockTrendScreen.kt)、[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/StockTrendStatusPage.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/StockTrendStatusPage.kt)、[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/LeaderPoolPage.kt`](/Volumes/D/codex/kpgp/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/LeaderPoolPage.kt)、[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/TempAnalyzePage.kt`](/Volumes/D/codex/kpgp/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/TempAnalyzePage.kt)、[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/StockTrendSymbolManagePage.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/StockTrendSymbolManagePage.kt)、[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/StockTrendConfigPage.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/ui/StockTrendConfigPage.kt)
- 趋势算法：[`composeApp/src/commonMain/kotlin/org/example/project/trend/ShortTermTrendAnalyzer.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/trend/ShortTermTrendAnalyzer.kt)

## 依赖

### 向内

- `presentation` 依赖多个 `UseCase`
- `UseCase` 依赖 `StockTrendRepository`
- `StockTrendRepositoryImpl` 依赖 Ktor、Settings 与 `ShortTermTrendAnalyzer`

### 向外

- 被 `App.kt` 调用并驱动整个共享首页

## 内部规则

- 输入股票代码支持直接输入 `6 位数字`，确认时按沪深主板规则自动补 `.SH/.SZ`
- 上交所主板仅接受 `600/601/603/605`；深交所主板仅接受 `000`、`001200-001999`、`002/003/004`
- 已带 `.SH/.SZ` 的输入仍可接受，但必须与代码前缀推断出的交易所后缀一致
- 临时分析页支持一次输入多个股票代码，分隔符可为换行、空格、中英文逗号或分号
- Domain 使用 `DomainResult` + `StockTrendError` 传播业务结果
- Presentation 使用 `StockTrendUiState`、`StockTrendIntent`、`StockTrendEffect`
- 底部导航当前包含 `状态 / 龙头池 / 临时分析 / 股票增删 / 配置` 五个页面
- Presentation 现在同时负责状态页展示映射，包括筛选后的卡片列表、趋势徽标文案/颜色键和各周期结果文案，`App.kt` 只消费可渲染的 presentation model
- Data 层对远程错误做 `StockTrendError.Network` / `Unexpected` 映射
- `AnalyzeAll` 当前只拉取并分析 `DAY`
- “股票增删”页当前同时支持手动添加、按价格区间批量添加沪深主板非 ST 股票，以及一键清空全部已保存 symbols
- 价格区间批量添加通过 `hslt/list` + `hsrl/ssjy_more` 实现，本地按主板代码与 `ST/*ST` 规则过滤，再按最新价区间筛选并与已有 symbols 去重合并
- `RefreshLeaderPool` 通过独立仓储链路拉取近 5 个有效交易日的 `涨停 / 强势 / 炸板` 候选，补充题材后生成短线龙头池并缓存到本地
- 龙头池缓存当前只持久化最终结果快照，不持久化原始接口响应；刷新失败或无有效候选时保留旧结果
- `AnalyzeTemporarySymbols` 先解析并规范化临时输入，再复用现有分析链路生成与正式状态页隔离的临时结果列表
- 展开某只股票详情时，再按需并发拉取 `WEEK/MIN_30/MIN_5`
- 临时分析结果同样支持展开后懒加载详情，但展开集合、loading 集合与结果列表都单独保存在临时页状态中
- 详情周期一旦已经回填到 `UiState`，再次展开时直接复用，不重复远程拉取
- `SaveConfig` 会把非法或空的 `limit` 文本兜底为 `100`，并强制下限为 `1`

## 高风险区域

- `StockTrendRepositoryImpl.analyzeSymbols`
  现在只负责日 K summary 拉取与分析；详情周期改由 `loadSymbolDetails` 单独编排
- `StockTrendViewModel.toggleExpand`
  当前除展开收起外，还承担详情懒加载触发与“只加载一次”的状态判断，后续继续扩展时要小心状态复杂度
- `StockTrendViewModel`
  现在同时维护正式结果、龙头池和临时分析三套状态分支；后续继续加交互时要留意状态分支膨胀
- `LeaderPoolRepositoryImpl`
  负责近 5 个有效交易日候选池拉取、题材补充、打分排序和快照缓存；若后续继续增强算法，需要小心控制外部接口耗时与错误降级策略
- `StockTrendRepositoryImpl.loadMainBoardSymbolsByPriceRange`
  负责全市场主板列表拉取、批量实时价格聚合和区间筛选；当前若部分批次实时接口失败，会导致本次结果数量波动，后续仍需补失败批次重试或显式提示
- `ShortTermTrendAnalyzer`
  算法参数较多，改动可能影响所有平台输出与测试稳定性
- `App.kt`
  当前主要负责应用入口、主题宿主与 effect 收集，页面容器已拆入 `presentation/ui`

## 常见改动路径

- 增加新的校验规则：改 domain use case
- 调整股票代码所属市场推断：改 `normalizeStockSymbol`
- 调整 API 参数或本地存储：改 data
- 调整价格区间批量添加策略：优先改 `AddSymbolsByPriceRangeUseCase` 与 `StockTrendRepositoryImpl.loadMainBoardSymbolsByPriceRange`
- 增加页面交互：优先改 presentation / `presentation.ui`，必要时再动 `App.kt`
- 调整龙头池规则或缓存策略：优先改 `LeaderPoolRepository` / `LeaderPoolRepositoryImpl`
- 增加临时分析相关规则：优先改 `ParseTemporarySymbolsUseCase`、`StockTrendViewModel` 与 `TempAnalyzePage`
- 调整状态页展示文案/筛选：优先改 presentation 映射，再改 `App.kt` 渲染
- 调整刷新/展开加载策略：优先改 `AnalyzeStockTrendsUseCase`、`LoadStockTrendDetailsUseCase` 与 `StockTrendViewModel`
- 调整趋势分析策略：改 `trend`

## 不要破坏

- `presentation -> domain -> data` 单向依赖
- `UseCase` 作为 presentation 到 domain 的唯一业务入口
- 一次性消息必须走 `StockTrendEffect`
- Domain 层不能直接依赖平台 SDK

## 验证

现有测试文件：

- [`composeApp/src/commonTest/kotlin/org/example/project/StockTrendUseCaseTest.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonTest/kotlin/org/example/project/StockTrendUseCaseTest.kt)
- [`composeApp/src/commonTest/kotlin/org/example/project/StockTrendViewModelTest.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonTest/kotlin/org/example/project/StockTrendViewModelTest.kt)
- [`composeApp/src/commonTest/kotlin/org/example/project/StockTrendRepositoryTest.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonTest/kotlin/org/example/project/StockTrendRepositoryTest.kt)
- [`composeApp/src/commonTest/kotlin/org/example/project/LeaderPoolRepositoryTest.kt`](/Volumes/D/codex/kpgp/KotlinProject/composeApp/src/commonTest/kotlin/org/example/project/LeaderPoolRepositoryTest.kt)

当前缺口：

- `ShortTermTrendAnalyzer` 关键边界条件没有单独测试文档
- 价格区间批量添加当前没有对“部分批次实时接口失败”做显式告警或失败批次重试
- 临时分析页当前没有独立的信号筛选能力，如需与正式状态页对齐仍需继续扩展
- 详情加载失败后的局部重试交互还没有单独测试说明

## 备注

- 当前股票趋势代码已经完成 `feature/<name>/{presentation,domain,data,di}` 物理落地；后续如果继续重构，优先保持单向依赖和小文件边界，不要回退到跨层聚合
