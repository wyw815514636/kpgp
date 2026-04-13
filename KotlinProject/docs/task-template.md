# Task Template

开始当前任务前，按下面顺序读取最少必要上下文：

1. `docs/ai-context.md`
2. 相关 `docs/features/*.md`
3. 相关 `docs/apps/*.md`
4. 相关 `docs/modules/*.md`
5. `docs/refactor-log.md`

然后只继续读取与当前任务直接相关的源码、测试和构建文件，避免全仓重复扫描。

## 默认工作方式

- 优先基于现有架构和模块边界工作
- 如果任务落在股票趋势分析功能，先检查 `stock-trend-console.md`
- 如果任务涉及共享 KMP 模块结构，先检查 `composeApp.md` 和 `stocktrend-shared.md`
- 如果任务涉及 iOS 宿主接入，补读 `iosApp.md`

## 当前仓库提醒

- 主业务集中在 `:composeApp`
- 当前核心功能是股票趋势分析控制台
- 会话中的代码改动默认遵守 `android-clean-mvi` 约束
