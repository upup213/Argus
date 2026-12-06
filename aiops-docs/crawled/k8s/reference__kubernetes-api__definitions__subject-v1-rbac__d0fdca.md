> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/subject-v1-rbac.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: rbac.authorization.k8s.io/v1`

`import "k8s.io/api/rbac/v1"`

## Subject {#Subject}

Subject 包含对角色绑定所适用的对象或用户身份的引用。
它可以是直接的 API 对象引用，也可以是针对非对象（如用户和组名称）的值。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>apiGroup</code><br/><em>string</em></td>
      <td>

      apiGroup 包含所引用主体的 API 组。
      对于 ServiceAccount 主体，默认为 ""；
      对于 User 和 Group 主体，默认为
      "rbac.authorization.k8s.io"。
      </td>
    </tr>
    <tr>
      <td><code>kind</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      所引用对象的类型。该 API 组定义的取值为 "User"、"Group"
      和 "ServiceAccount"。如果授权器（Authorizer）无法识别该类型值，
      则应报错。
      </td>
    </tr>
    <tr>
      <td><code>name</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      所引用对象的名称。
      </td>
    </tr>
    <tr>
      <td><code>namespace</code><br/><em>string</em></td>
      <td>

      被引用对象的命名空间。如果对象类型属于非命名空间类型（例如
      "User" 或 "Group"）且该值非空，则授权器应报错。
      </td>
    </tr>
  </tbody>
</table>
