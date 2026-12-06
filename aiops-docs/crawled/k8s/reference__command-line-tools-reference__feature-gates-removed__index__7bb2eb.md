> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/command-line-tools-reference/feature-gates-removed/index.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本页包含了已移除的特性门控的列表。本页的信息仅供参考。
已移除的特性门控不同于正式发布（GA）或废弃的特性门控，因为已移除的特性门控将不再被视为有效的特性门控。
然而，正式发布或废弃的特性门控仍然能被对应的 Kubernetes 组件识别，这些特性门控在集群中不会造成任何行为差异。

有关 Kubernetes 组件仍可识别的特性门控，请参阅
[Alpha 和 Beta 状态的特性门控](/zh-cn/docs/reference/command-line-tools-reference/feature-gates/#feature-gates-for-alpha-or-beta-features)或
[已毕业和已废弃的特性门控](/zh-cn/docs/reference/command-line-tools-reference/feature-gates/#feature-gates-for-graduated-or-deprecated-features)。

### 已移除的特性门控   {#feature-gates-that-are-removed}

在下表中，

- “开始（From）” 列包含了引入某个特性或其发布状态发生变更时的 Kubernetes 版本。
- “结束（To）” 列（如果不为空）包含你仍然可以使用某个特性门控的最后一个 Kubernetes 版本。
  如果对应特性处于 “废弃” 或 “GA” 状态，则 “结束（To）” 列是该特性被移除时的 Kubernetes 版本。

## 已移除的特性门控的说明   {#description-for-removed-feature-gates}
