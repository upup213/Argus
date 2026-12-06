> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/authentication-resources/token-review-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: authentication.k8s.io/v1`

`import "k8s.io/api/authentication/v1"`

## TokenReview {#TokenReview}

TokenReview 尝试通过验证令牌来确认已知用户。
注意：TokenReview 请求可能会被 kube-apiserver 中的 Webhook 令牌验证器插件缓存。

<hr>

- **apiVersion**: authentication.k8s.io/v1

- **kind**: TokenReview

- **metadata** (<a href="">ObjectMeta</a>)

  `metadata` 是标准对象的元数据，更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">TokenReviewSpec</a>)，必需

  `spec` 保存有关正在评估的请求的信息

- **status** (<a href="">TokenReviewStatus</a>)

  `status` 由服务器填写，指示请求是否可以通过身份验证。

## TokenReviewSpec {#TokenReviewSpec}

TokenReviewPec 是对令牌身份验证请求的描述。

<hr>

- **token** (string)

  `token` 是不透明的持有者令牌（Bearer Token）。

- **audiences** ([]string)

  **原子性：将在合并期间被替换**

  `audiences` 是带有令牌的资源服务器标识为受众的标识符列表。
  受众感知令牌身份验证器将验证令牌是否适用于此列表中的至少一个受众。
  如果未提供受众，受众将默认为 Kubernetes API 服务器的受众。

## TokenReviewStatus {#TokenReviewStatus}

TokenReviewStatus 是令牌认证请求的结果。

<hr>

- **audiences** ([]string)

  **原子性：将在合并期间被替换**

  `audiences` 是身份验证者选择的与 TokenReview 和令牌兼容的受众标识符。标识符是
  TokenReviewSpec 受众和令牌受众的交集中的任何标识符。设置 `spec.audiences`
  字段的 TokenReview API 的客户端应验证在 `status.audiences` 字段中返回了兼容的受众标识符，
  以确保 TokenReview 服务器能够识别受众。如果 TokenReview
  返回一个空的 `status.audience` 字段，其中 `status.authenticated` 为 “true”，
  则该令牌对 Kubernetes API 服务器的受众有效。

- **authenticated** (boolean)

  `authenticated` 表示令牌与已知用户相关联。

- **error** (string)

  `error` 表示无法检查令牌

- **user** (UserInfo)

  `user` 是与提供的令牌关联的 UserInfo。

  <a name="UserInfo"></a>

  **UserInfo 保存实现 `user.Info` 接口所需的用户信息**

  - **user.extra** (map[string][]string)

    `extra` 是验证者提供的任何附加信息。

  - **user.groups** ([]string)

    **原子性：将在合并期间被替换**

    `groups` 是此用户所属的组的名称。

  - **user.uid** (string)

    `uid` 是跨时间标识此用户的唯一值。如果删除此用户并添加另一个同名用户，他们将拥有不同的 UID。

  - **user.username** (string)

    `username` 是在所有活跃用户中唯一标识此用户的名称。

## 操作 {#Operations}

<hr>

### `create` 创建一个TokenReview

#### HTTP 请求

POST /apis/authentication.k8s.io/v1/tokenreviews

#### 参数

- **body**: <a href="">TokenReview</a>，必需

- **dryRun** (*in query*): string

  <a href="">dryRun</a>

- **fieldManager** (*in query*): string

  <a href="">fieldManager</a>

- **fieldValidation** (*in query*): string

  <a href="">fieldValidation</a>

- **pretty** (*in query*): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">TokenReview</a>): OK

201 (<a href="">TokenReview</a>): Created

202 (<a href="">TokenReview</a>): Accepted

401: Unauthorized
