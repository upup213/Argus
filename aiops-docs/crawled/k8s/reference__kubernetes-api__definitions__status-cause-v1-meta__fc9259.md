> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/status-cause-v1-meta.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: meta/v1`

`import "k8s.io/apimachinery/pkg/apis/meta/v1"`

## StatusCause {#StatusCause}

StatusCause 提供了关于 `api.Status` 失败的更多信息，包括遇到多个错误的情况。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>field</code><br/><em>string</em></td>
      <td>

      导致此错误的资源字段名称（基于其 JSON 序列化形式）。
      对于嵌套属性，可使用点号（dot notation）和后缀表示法（postfix notation）。
      数组索引从 0 开始。若某字段存在多个错误，则该字段可能在错误原因列表中多次出现。
      可选字段。示例：
      "name" 表示当前资源上的 "name" 字段；
      "items[0].name" 表示 "items" 数组中第一个元素里的 "name" 字段。
      </td>
    </tr>
    <tr>
      <td><code>message</code><br/><em>string</em></td>
      <td>

      关于错误原因的人类可读描述。
      该字段可按原样呈现给读者。
      </td>
    </tr>
    <tr>
      <td><code>reason</code><br/><em>string</em></td>
      <td>

      错误原因的机器可读描述。如果该值为空，则无可用信息。
      </td>
    </tr>
  </tbody>
</table>
