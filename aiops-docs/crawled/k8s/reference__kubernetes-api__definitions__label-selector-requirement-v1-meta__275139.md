> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/label-selector-requirement-v1-meta.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: meta/v1`

`import "k8s.io/apimachinery/pkg/apis/meta/v1"`

## LabelSelectorRequirement {#LabelSelectorRequirement}

标签选择器需求是一种包含键、值以及用于关联键与值的运算符的选择器。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>key</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      key 是选择器所作用的标签键（label key）。
      </td>
    </tr>
    <tr>
      <td><code>operator</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      运算符表示与一组值之间的关键关系。有效的运算符包括 In、Not、Exists 和 DoesNotExist。
      </td>
    </tr>
    <tr>
      <td><code>values</code><br/><em>string array</em></td>
      <td>

      values 是一个字符串值数组。如果运算符为 In 或 NotIn，则 values 数组不能为空；如果运算符为
      Exists 或 DoesNotExist，则 values 数组必须为空。在执行策略性合并补丁（strategic merge patch）操作时，该数组会被替换。
      </td>
    </tr>
  </tbody>
</table>
