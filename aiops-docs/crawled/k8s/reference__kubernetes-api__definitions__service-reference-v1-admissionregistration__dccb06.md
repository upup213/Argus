> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/service-reference-v1-admissionregistration.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: admissionregistration.k8s.io/v1`

`import "k8s.io/api/admissionregistration/v1"`

## ServiceReference {#ServiceReference}

ServiceReference 持有对 Service.legacy.k8s.io 的引用。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>name</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      Service 的名称。必填。
      </td>
    </tr>
    <tr>
      <td><code>namespace</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      Service 的命名空间。必填。
      </td>
    </tr>
    <tr>
      <td><code>path</code><br/><em>string</em></td>
      <td>

      服务的可选 URL 路径。在任何请求中都会发送此路径。
      </td>
    </tr>
    <tr>
      <td><code>port</code><br/><em>integer</em></td>
      <td>

      服务上主机 Webhook 的端口。默认值为 443。`port` 必须是一个有效的端口号（1-65535，包括）。
      </td>
    </tr>
  </tbody>
</table>
