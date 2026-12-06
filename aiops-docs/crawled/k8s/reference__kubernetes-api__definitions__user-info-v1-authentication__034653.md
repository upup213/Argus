> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/user-info-v1-authentication.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: authentication.k8s.io/v1`

`import "k8s.io/api/authentication/v1"`

## UserInfo {#UserInfo}

UserInfo 包含实现 `user.Info` 接口所需的用户信息。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>extra</code><br/><em>object</em></td>
      <td>

      extra 是由认证器提供的任何附加信息。
      </td>
    </tr>
    <tr>
      <td><code>groups</code><br/><em>string array</em></td>
      <td>

      groups 是该用户所属群组的名称。
      </td>
    </tr>
    <tr>
      <td><code>uid</code><br/><em>string</em></td>
      <td>

      uid 是一个用于在不同时间段内唯一标识该用户的数值。
      如果该用户被删除，随后又添加了同名用户，这两个用户将拥有不同的 UID。
      </td>
    </tr>
    <tr>
      <td><code>username</code><br/><em>string</em></td>
      <td>

      username 是在所有活跃用户中唯一标识该用户的名称。
      </td>
    </tr>
  </tbody>
</table>
