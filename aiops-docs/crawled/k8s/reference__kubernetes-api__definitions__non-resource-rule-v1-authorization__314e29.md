> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/non-resource-rule-v1-authorization.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: authorization.k8s.io/v1`

`import "k8s.io/api/authorization/v1"`

## NonResourceRule {#NonResourceRule}

NonResourceRule 包含描述非资源规则的信息。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>nonResourceURLs</code><br/><em>string array</em></td>
      <td>

      nonResourceURLs 是一组用户应有权访问的部分 URL。允许使用 "*"，但仅限于作为路径的完整末尾部分；"*" 表示所有动词。
      </td>
    </tr>
    <tr>
      <td><code>verbs</code>&nbsp;<strong>*</strong><br/><em>string array</em></td>
      <td>

      verbs 是 Kubernetes 非资源 API 动词的列表，例如：get、post、put、delete、patch、head、options。其中 "*" 表示所有动词。
      </td>
    </tr>
  </tbody>
</table>
