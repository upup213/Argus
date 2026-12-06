> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/scale-v1-autoscaling.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: autoscaling/v1`

`import "k8s.io/api/autoscaling/v1"`

## Scale {#Scale}

Scale 表示针对资源的扩缩容请求。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>apiVersion</code><br/><em>string</em></td>
      <td>

      apiVersion 定义了该对象表示形式的版本化模式（schema）。服务器应将已识别的模式转换为最新的内部值，
      并可拒绝无法识别的值。更多信息：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#resources
      </td>
    </tr>
    <tr>
      <td><code>kind</code><br/><em>string</em></td>
      <td>

      kind 是一个字符串值，用于标识该对象所代表的 REST 资源。服务器可以根据客户端提交请求的端点推断出该值。
      该字段不可更新。采用驼峰命名法（CamelCase）。更多信息请参阅：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds
      </td>
    </tr>
    <tr>
      <td><code>metadata</code><br/><em><a href="">ObjectMeta</a></em></td>
      <td>

      标准对象元数据；更多信息：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata。
      </td>
    </tr>
    <tr>
      <td><code>spec</code><br/><em><a href="">ScaleSpec</a></em></td>
      <td>

      spec 定义了伸缩（scale）的行为。更多信息：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status。
      </td>
    </tr>
    <tr>
      <td><code>status</code><br/><em><a href="">ScaleStatus</a></em></td>
      <td>

      status 表示伸缩（scale）的当前状态。更多信息：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status。
      </td>
    </tr>
  </tbody>
</table>

## ScaleSpec {#ScaleSpec}

ScaleSpec 描述了伸缩（scale）子资源的属性。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>replicas</code><br/><em>integer</em></td>
      <td>

      replicas 表示伸缩（scale）的目标实例数。
      </td>
    </tr>
  </tbody>
</table>

## ScaleStatus {#ScaleStatus}

ScaleStatus 表示伸缩（scale）子资源的当前状态。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>replicas</code>&nbsp;<strong>*</strong><br/><em>integer</em></td>
      <td>

      replicas 表示伸缩（scale）的当前实例数。
      </td>
    </tr>
    <tr>
      <td><code>selector</code><br/><em>string</em></td>
      <td>

      selector 是针对 Pod 的标签查询，用于匹配副本数量。它与标签选择器（label selector）相同，
      但采用字符串格式，以避免客户端进行内省（introspection）。该字符串的格式与查询参数（query-param）语法一致。
      关于标签选择器的更多信息，请参阅：
      https://kubernetes.io/zh-cn/docs/concepts/overview/working-with-objects/labels/
      </td>
    </tr>
  </tbody>
</table>
