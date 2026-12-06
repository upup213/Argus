> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/authorization-resources/local-subject-access-review-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: authorization.k8s.io/v1`

`import "k8s.io/api/authorization/v1"`

## LocalSubjectAccessReview   {#LocalSubjectAccessReview}

LocalSubjectAccessReview 检查用户或组是否可以在给定的命名空间内执行某操作。
划分命名空间范围的资源简化了命名空间范围的策略设置，例如权限检查。

<hr>

- **apiVersion**: authorization.k8s.io/v1
- **kind**: LocalSubjectAccessReview
- **metadata** (<a href="">ObjectMeta</a>)

  `metadata` 是标准的列表元数据。
  更多信息：https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">SubjectAccessReviewSpec</a>)，必需

  `spec` 包含有关正在评估的请求的信息。
  `spec.namespace` 必须是你的请求所针对的命名空间。
  如果留空，则会被设置默认值。

- **status** (<a href="">SubjectAccessReviewStatus</a>)

  `status` 由服务器填写，表示请求是否被允许。

## 操作 {#Operations}

<hr>

### `create` 创建 LocalSubjectAccessReview

#### HTTP 请求

POST /apis/authorization.k8s.io/v1/namespaces/{namespace}/localsubjectaccessreviews

#### 参数

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">LocalSubjectAccessReview</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">LocalSubjectAccessReview</a>): OK

201 (<a href="">LocalSubjectAccessReview</a>): Created

202 (<a href="">LocalSubjectAccessReview</a>): Accepted

401: Unauthorized
