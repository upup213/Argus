> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/status-details-v1-meta.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: meta/v1`

`import "k8s.io/apimachinery/pkg/apis/meta/v1"`

## StatusDetails {#StatusDetails}

StatusDetails 是一组由服务器设置的附加属性，用于提供关于响应的额外信息。
Status 对象的 Reason 字段定义了将设置哪些属性。
客户端必须忽略那些与各属性定义类型不符的字段，并应假定任何属性都可能为空、无效或未定义。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>causes</code><br/><em><a href="">StatusCause array</a></em></td>
      <td>

      causes 数组包含与 StatusReason 故障相关的更多详细信息。
      并非所有 StatusReason 都会提供详细的故障原因。
      </td>
    </tr>
    <tr>
      <td><code>group</code><br/><em>string</em></td>
      <td>

      与 StatusReason 状态关联的资源的组属性。
      </td>
    </tr>
    <tr>
      <td><code>kind</code><br/><em>string</em></td>
      <td>

      与 StatusReason 状态相关联的资源的 kind（类型）属性。在某些操作中，
      该值可能与请求的资源 kind 不同。更多信息请参阅：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds
      </td>
    </tr>
    <tr>
      <td><code>name</code><br/><em>string</em></td>
      <td>

      与 StatusReason 状态关联的资源的名称属性。当资源只有一个名称时。
      </td>
    </tr>
    <tr>
      <td><code>retryAfterSeconds</code><br/><em>integer</em></td>
      <td>

      如果指定，操作在指定的秒数后应重试。
      一些错误可能指示客户端必须采取替代操作，对于这些错误，此字段可能指示在采取替代操作之前等待的秒数。
      </td>
    </tr>
    <tr>
      <td><code>uid</code><br/><em>string</em></td>
      <td>

      与 StatusReason 状态关联的资源的唯一标识符（UID）。当资源只有一个时。
      </td>
    </tr>
  </tbody>
</table>
