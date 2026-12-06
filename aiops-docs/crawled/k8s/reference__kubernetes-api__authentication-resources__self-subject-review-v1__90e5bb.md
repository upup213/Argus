> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/authentication-resources/self-subject-review-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: authentication.k8s.io/v1`

`import "k8s.io/api/authentication/v1"`

## SelfSubjectReview {#SelfSubjectReview}

SelfSubjectReview 包含 kube-apiserver 所拥有的与发出此请求的用户有关的用户信息。
使用伪装时，用户将收到被伪装用户的用户信息。
如果使用伪装或请求头部进行身份验证，则所有额外的键都将被忽略大小写并以小写形式返回结果。

<hr>

- **apiVersion**: authentication.k8s.io/v1

- **kind**: SelfSubjectReview

- **metadata** (<a href="">ObjectMeta</a>)

  `metadata` 是标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **status** (<a href="">SelfSubjectReviewStatus</a>)

  `status` 由服务器以用户属性进行填充。

## SelfSubjectReviewStatus {#SelfSubjectReviewStatus}

SelfSubjectReviewStatus 由 kube-apiserver 进行填充并发送回用户。

<hr>

- **userInfo** (UserInfo)

  `userInfo` 是属于发出此请求的用户的一组属性。

  <a name="UserInfo"></a>

  **userInfo 包含实现 user.Info 接口所需的用户相关信息。**

  - **userInfo.extra** (map[string][]string)

    `extra` 是指身份验证器提供的任何附加信息。

  - **userInfo.groups** ([]string)

    **原子性：合并期间将被替换**

    `groups` 是该用户所属的群组名称。

  - **userInfo.uid** (string)

    `uid` 是跨时间标识此用户的唯一值。如果此用户被删除且另一个同名用户被添加，他们将具有不同的 UID。

  - **userInfo.username** (string)

    `username` 是在所有活跃用户中标识此用户的名称。

## 操作 {#Operations}

<hr>

### `create` 创建 SelfSubjectReview

#### HTTP 请求

POST /apis/authentication.k8s.io/v1/selfsubjectreviews

#### 参数

- **body**: <a href="">SelfSubjectReview</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">SelfSubjectReview</a>): OK

201 (<a href="">SelfSubjectReview</a>): Created

202 (<a href="">SelfSubjectReview</a>): Accepted

401: Unauthorized
