# stock-trend-console

## 基本信息

- 功能名称：股票趋势分析控制台
- 所属应用：`composeApp`
- 主要入口：[`composeApp/src/commonMain/kotlin/org/example/project/App.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/App.kt)
- 主要 ViewModel：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendViewModel.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendViewModel.kt)

## 用户流程

1. 用户进入应用，初始化加载已保存的股票列表与配置
2. 在“股票增删”页输入股票代码并添加或删除
3. 用户也可以在“股票增删”页输入最低价和最高价，按价格区间批量添加沪深主板非 ST 股票
4. 用户可以一键清空全部已保存股票
5. 在“配置”页保存 Mairui API Token 与拉取条数
6. 在“股票状态”页触发“一键刷新”
7. 系统优先拉取并计算日 K，尽快回填列表 summary
8. 页面展示趋势状态、突破/跌破信号，并支持按信号筛选
9. 用户展开某只股票时，再按需拉取周 K / 30 分 K / 5 分 K 详情
10. 详情加载成功后保留在当前内存状态中，再次展开时直接复用
11. 用户也可以切到“龙头池”页，手动刷新近 5 个有效交易日的短线龙头池
12. 系统从涨停/强势/炸板候选中计算龙头池，并把结果缓存到本地；若刷新失败则保留旧结果
13. 用户也可以在“临时分析”页一次输入一个或多个股票代码，直接生成临时结果
14. 临时结果支持和正式结果相同的详情展开懒加载，但不会写入已保存股票列表

## 范围

包含：

- 股票代码输入与校验
- 沪深主板代码自动补全 `.SH/.SZ`
- 按价格区间批量筛选沪深主板非 ST 股票并写入本地保存列表
- 一键清空已保存股票
- 临时股票代码批量解析与去重
- 本地保存 symbols/token/limit
- 本地缓存短线龙头池结果
- 多周期 K 线远程请求
- 趋势状态与信号分析
- 近 5 个有效交易日的短线龙头池计算与展示
- 页面状态、过滤、展开、提示消息

不包含：

- 账户体系
- 真正的行情缓存过期策略
- 后台定时任务
- 指标上报与埋点

## 参与模块

- `App.kt`
  当前主要承担应用入口、主题宿主与 effect 收集，页面容器和子页面 UI 已拆到 `feature.stocktrend.presentation.ui`
- `feature.stocktrend.presentation`
  定义 MVI 状态流与 ViewModel，并负责状态页、龙头池页、临时分析页的展示映射、趋势徽标和周期结果文案
- `feature.stocktrend.presentation.ui`
  承载状态页、龙头池页、临时分析页、股票管理页、配置页和页面导航 UI，只消费 `UiState` 并派发 `Intent`；股票管理页当前额外包含价格区间批量添加与一键删除全部
- `feature.stocktrend.domain`
  定义 Entity、Error、Repository 接口与 UseCase，包括龙头池、价格区间批量添加与临时输入解析 UseCase
- `feature.stocktrend.data`
  处理远程请求、本地持久化、龙头池打分、价格区间批量筛选与分析编排
- `trend`
  计算趋势状态、支撑/阻力线和突破/跌破信号

## 代码入口点

- 页面装配：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/di/StockTrendModule.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/di/StockTrendModule.kt)
- 业务入口：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/domain/StockTrendUseCases.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/domain/StockTrendUseCases.kt)
- 数据编排：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/StockTrendRepositoryImpl.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/data/StockTrendRepositoryImpl.kt)
- 状态流：[`composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendViewModel.kt`](/Volumes/D/codex/KotlinProject/composeApp/src/commonMain/kotlin/org/example/project/feature/stocktrend/presentation/StockTrendViewModel.kt)

## 数据流

### Intent -> State / Effect

- `Initialize`
  加载已保存 symbols 和配置
- `AddSymbol`
  校验输入；若是 6 位沪深主板代码则自动补后缀，再写入本地 symbols
- `AddSymbolsByPriceRange`
  校验最低价/最高价输入；按价格区间拉取并筛选沪深主板非 ST 股票，和已有 symbols 去重后批量写入本地
- `ClearAllSymbols`
  清空已保存股票列表，并清掉正式状态页中已加载的对应结果
- `RemoveSymbol`
  删除本地 symbols 并收起对应展开项
- `SaveConfig`
  校验并保存 token / limit，成功后发出“配置已保存”效果
- `AnalyzeAll`
  标记全局刷新中，只拉取日 K summary 并回填结果
- `RefreshLeaderPool`
  拉取近 5 个有效交易日的涨停/强势/炸板候选，计算龙头池并更新本地缓存；失败时保留旧结果
- `ToggleExpand`
  先切换展开状态；如果该股票详情尚未加载，则触发详情懒加载
- `UpdateTempInputSymbols`
  更新临时分析页的多股票输入文本
- `AnalyzeTemporarySymbols`
  解析临时输入、按沪深主板规则自动补后缀、规范化并去重后，复用现有分析链路生成临时结果
- `ToggleTempExpand`
  管理临时结果卡片展开；若详情尚未加载，则触发临时结果详情懒加载

### Domain 流

- `LoadSavedSymbolsUseCase`
- `LoadLeaderPoolSnapshotUseCase`
- `RefreshLeaderPoolUseCase`
- `AddStockSymbolUseCase`
- `AddSymbolsByPriceRangeUseCase`
- `ClearStockSymbolsUseCase`
- `normalizeStockSymbol`
- `RemoveStockSymbolUseCase`
- `SaveStockTrendConfigUseCase`
- `AnalyzeStockTrendsUseCase`
- `LoadStockTrendDetailsUseCase`
- `ParseTemporarySymbolsUseCase`

### Data 流

1. 从 `Settings` 读取 symbols、config 与已缓存的龙头池快照
2. 点击“一键刷新”时，仅通过 Mairui HTTP API 获取日 K DTO
3. DTO 映射为 `KLine`
4. 调用 `ShortTermTrendAnalyzer.analyze`
5. 将日 K 结果组装成 `StockTrendEntity.day`，周/30 分/5 分先保持未加载
6. 展开某只股票时，再单独拉取 `WEEK/MIN_30/MIN_5`
7. 将详情结果组装为 `StockTrendDetailEntity` 回填到对应 `StockTrendEntity`
8. 点击“刷新龙头池”时，拉取近 5 个有效交易日的 `涨停 / 强势 / 炸板` 候选，过滤沪深主板股票，补充题材后按规则打分排序
9. 龙头池结果以快照形式持久化到本地；刷新失败或无有效候选时保留旧快照
10. 点击“按价格区间批量添加”时，先拉取全市场股票列表，再筛出沪深主板非 ST 股票，并按 20 只一批调用批量实时接口获取最新价
11. 满足 `最低价 <= 最新价 <= 最高价` 的股票会与当前本地 symbols 去重合并后写回 `Settings`
12. 点击“一键删除全部”时，清空本地 symbols，并同步清掉正式状态页已加载的结果
13. `normalizeStockSymbol` 支持纯 6 位数字输入，并按沪深主板规则自动补 `.SH/.SZ`
14. 临时分析页先通过 `ParseTemporarySymbolsUseCase` 把多股票输入拆分、自动补后缀、规范化并去重
15. 临时分析成功后写入临时结果状态，而不是本地保存的 symbols 列表
16. 临时结果展开详情时，仍复用同一条详情加载链路

## 变更影响

- 改股票代码格式/所属市场规则会影响添加逻辑、临时输入解析与相关测试
- 改 `StockTrendConfig` 会影响本地存储、页面输入和分析请求参数
- 改临时输入分隔/规范化规则会影响 `ParseTemporarySymbolsUseCase`、临时页交互与相关测试
- 改 `TrendConfig` 或算法阈值会直接改变展示结果与测试断言
- 改 `UiState` 字段会影响 `App.kt` 四个页面及过滤交互
- 改价格区间筛选规则、批次大小或批量接口失败策略会直接影响股票增删页批量添加结果的完整性与稳定性
- 改龙头池评分、回溯日期窗口、题材补充策略或缓存策略会直接影响龙头池结果稳定性与刷新耗时
- 改详情懒加载判定会影响展开行为、重复请求控制和局部 loading 提示
- 改状态页展示规则会优先影响 presentation 映射，再影响 `App.kt` 的渲染结构

## 验证

已有验证：

- UseCase 测试覆盖股票代码自动补后缀、错误后缀、不属于沪深主板以及深市主板存托凭证区间失败
- UseCase 测试覆盖临时多股票输入的分隔、规范化、去重与空输入失败
- UseCase 测试覆盖详情加载时的空 token 失败分支
- ViewModel 测试覆盖初始化、添加股票、删除股票、保存配置、`AnalyzeAll` 成功/失败、`UiEffect` 发射，以及正式结果/临时结果首次展开触发详情加载且再次展开不重复加载
- ViewModel / presentation 测试覆盖初始化、添加股票、删除股票、保存配置、`AnalyzeAll` 成功/失败、`UiEffect` 发射以及状态页筛选/展示映射
- Repository 测试覆盖本地 source 编排、日 K summary 请求、详情周期请求、远程失败映射和并发子任务异常收敛
- 龙头池 UseCase / ViewModel / Repository 测试覆盖缓存读取、刷新成功/失败、失败保留旧结果，以及主板过滤与缓存回退
- 价格区间批量添加与一键删除全部当前已覆盖 UseCase / ViewModel / Repository 的主要路径，以及主板过滤、区间筛选与本地去重

建议补强：

- `AnalyzeAll` 成功/失败的状态迁移测试
- 价格区间批量添加当前缺少“部分批次接口失败时的用户提示 / 重试策略”测试与设计
- 龙头池评分权重与题材加分规则的边界测试
- 算法边界输入测试，例如不足 `minBars`、无 pivot、突破/跌破边界
- 详情加载失败后的卡片级重试交互测试

## 指标 / 可观测性

- 当前没有埋点或日志文档化方案
- 最近刷新时间通过 `lastUpdatedAt` 存在内存状态中，但没有持久化
- 龙头池最近刷新时间与结果快照会持久化到本地；页面显示的是当前缓存中的实际条数
- 股票增删页当前展示已保存股票数量；价格区间批量添加命中数通过一次性消息提示给用户
- 详情已加载结果目前只保存在内存态 `UiState` 中，不做跨会话缓存；临时分析结果同样只存在内存中

## 备注

- 从架构意图看，该功能已经大体符合 Clean Architecture + MVI；`App.kt` 已收敛为宿主入口，页面 UI 已拆入 `feature.stocktrend.presentation.ui`，后续可继续细化共享组件与设计系统层
- 代码 package 与物理目录现在都已按 feature 分层；后续接手时优先从 `feature/stocktrend` 目录树进入，再按 layer 定位
