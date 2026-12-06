> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/encodings/kyaml.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

**KYAML** 是一个更安全、歧义更少的 YAML 子集，最初在 Kubernetes v1.34 中引入（Alpha），并在
v1.35 中默认启用（Beta）。KYAML 专为 Kubernetes 设计，在完全兼容现有 YAML 解析器和工具链的同时，解决了
YAML 中常见的问题，例如对空白的敏感性以及隐式类别转换。

本文说明了 KYAML 的语法。

## KYAML 入门  {#getting-started-with-kyaml}

YAML 对缩进和隐式类别转换的依赖常常会导致配置错误，尤其是在 CI/CD 流水线和 Helm 等模板化体系中。
KYAML 通过强制使用显式语法和显式结构来消除这些问题，使配置更可靠，调试更容易。

### 基本结构  {#basic-structure}

KYAML 使用**流式**语法：对象使用 `{}`，数组使用 `[]`。所有字符串的取值都必须使用**双引号**。

```yaml
---
{
  apiVersion: "v1",
  kind: "Pod",
  metadata: {
    name: "my-pod",
    labels: {
      app: "demo"
    },
  },
  spec: {
    containers: [{
      name: "nginx",
      image: "nginx:1.20"
    }]
  }
}
```
