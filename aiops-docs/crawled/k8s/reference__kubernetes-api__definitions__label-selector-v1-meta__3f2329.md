> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/label-selector-v1-meta.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: meta/v1`

`import "k8s.io/apimachinery/pkg/apis/meta/v1"`

## LabelSelector {#LabelSelector}

标签选择器是对一组资源进行的标签查询。`matchLabels` 和 `matchExpressions` 的结果会进行“与”（AND）运算。
空的标签选择器匹配所有对象；为 `null` 的标签选择器不匹配任何对象。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>matchExpressions</code><br/><em><a href="">LabelSelectorRequirement array</a></em></td>
      <td>

      matchExpressions 是一组标签选择器要求。这些要求之间是“与”（AND）的关系。
      </td>
    </tr>
    <tr>
      <td><code>matchLabels</code><br/><em>object</em></td>
      <td>

      matchLabels 是一个 {key, value} 键值对映射。matchLabels 映射中的单个 {key, value}
      等同于 matchExpressions 中的一个元素，该元素的 key 字段为 "key"，operator 为 "In"，且
      values 数组仅包含 "value"。各项要求之间为“与”（AND）的关系。
      </td>
    </tr>
  </tbody>
</table>
