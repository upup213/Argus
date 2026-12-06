> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/authentication-resources/service-account-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## ServiceAccount {#ServiceAccount}

ServiceAccount 将以下内容绑定在一起：

* 用户可以理解的名称，也可能是外围系统理解的身份标识
* 可以验证和授权的主体
* 一组 Secret

<hr>

- **apiVersion**: v1

- **kind**: ServiceAccount

- **metadata** (<a href="">ObjectMeta</a>)

  标准对象的元数据，更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **automountServiceAccountToken** (boolean)

  AutomountServiceAccountToken 指示作为此服务帐户运行的 Pod
  是否应自动挂载 API 令牌，可以在 Pod 级别覆盖。

- **imagePullSecrets** ([]<a href="">LocalObjectReference</a>)

  **原子：将在合并期间被替换**

  `imagePullSecrets` 是对同一命名空间中 Secret 的引用列表，用于拉取引用此 ServiceAccount
  的 Pod 中的任何镜像。`imagePullSecrets` 与 Secret 不同，因为 Secret 可以挂载在 Pod 中，
  但 `imagePullSecrets` 只能由 kubelet 访问。更多信息：
  https://kubernetes.io/zh-cn/docs/concepts/containers/images/#specifying-imagepullsecrets-on-a-pod

- **secrets** ([]<a href="">ObjectReference</a>)

  **补丁策略：基于键 `name` 合并**

  **映射：键 `name` 的唯一值将在合并过程中保留**

  `secrets` 是允许使用此 ServiceAccount 运行的 Pod 使用的同一命名空间中的秘密列表。
  仅当此服务帐户的 “kubernetes.io/enforce-mountable-secrets” 注释设置为 “true” 时，Pod 才限于此列表。
  **已弃用：**自 v1.32 起，`kubernetes.io/enforce-mountable-secrets` 注解已被弃用。
  建议使用单独的命名空间来隔离对挂载密钥的访问。
  此字段不应用于查找自动生成的服务帐户令牌机密以在 Pod 之外使用。
  相反，可以使用 TokenRequest API 直接请求令牌，或者可以手动创建服务帐户令牌 Secret。更多信息：
  https://kubernetes.io/zh-cn/docs/concepts/configuration/secret

## ServiceAccountList {#ServiceAccountList}

ServiceAccountList 是 ServiceAccount 对象的列表。

<hr>

- **apiVersion**: v1

- **kind**: ServiceAccountList

- **metadata** (<a href="">ListMeta</a>)

  标准列表元数据, 更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds

- **items** ([]<a href="">ServiceAccount</a>)，必需

  ServiceAccount 列表，更多信息：
  https://kubernetes.io/zh-cn/docs/tasks/configure-pod-container/configure-service-account/

## 操作 {#Operations}

<hr>

### `get` 读取指定的 ServiceAccount

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/serviceaccounts/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ServiceAccount 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ServiceAccount</a>): OK

401: Unauthorized

### `list` 列出或监控 ServiceAccount 类型的对象

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/serviceaccounts

#### 参数

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **allowWatchBookmarks** (**查询参数**): boolean

  <a href="">allowWatchBookmarks</a>

- **continue** (**查询参数**): string

  <a href="">continue</a>

- **fieldSelector** (**查询参数**): string

  <a href="">fieldSelector</a>

- **labelSelector** (**查询参数**): string

  <a href="">labelSelector</a>

- **limit** (**查询参数**): integer

  <a href="">limit</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

- **resourceVersion** (**查询参数**): string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** (**查询参数**): string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** (**查询参数**): boolean

<a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** (**查询参数**): integer

  <a href="">timeoutSeconds</a>

- **watch** (**查询参数**): boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">ServiceAccountList</a>): OK

401: Unauthorized

### `list` 列出或监控 ServiceAccount 类型的对象

#### HTTP 请求

GET /api/v1/serviceaccounts

#### 参数

- **allowWatchBookmarks** (**查询参数**): boolean

  <a href="">allowWatchBookmarks</a>

- **continue** (**查询参数**): string

  <a href="">continue</a>

- **fieldSelector** (**查询参数**): string

  <a href="">fieldSelector</a>

- **labelSelector** (**查询参数**): string

  <a href="">labelSelector</a>

- **limit** (**查询参数**): integer

  <a href="">limit</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

- **resourceVersion** (**查询参数**): string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** (**查询参数**): string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** (**查询参数**): boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** (**查询参数**): integer

  <a href="">timeoutSeconds</a>

- **watch** (**查询参数**): boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">ServiceAccountList</a>): OK

401: Unauthorized

### `create` 创建一个 ServiceAccount

#### HTTP 请求

POST /api/v1/namespaces/{namespace}/serviceaccounts

#### 参数

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">ServiceAccount</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ServiceAccount</a>): OK

201 (<a href="">ServiceAccount</a>): Created

202 (<a href="">ServiceAccount</a>): Accepted

401: Unauthorized

### `update` 替换指定的 ServiceAccount

#### HTTP 请求

PUT /api/v1/namespaces/{namespace}/serviceaccounts/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ServiceAccount 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">ServiceAccount</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ServiceAccount</a>): OK

201 (<a href="">ServiceAccount</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 ServiceAccount

#### HTTP 请求

PATCH /api/v1/namespaces/{namespace}/serviceaccounts/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ServiceAccount 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">Patch</a>, required

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **force** (**查询参数**): boolean

  <a href="">force</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ServiceAccount</a>): OK

201 (<a href="">ServiceAccount</a>): Created

401: Unauthorized

### `delete` 删除一个 ServiceAccount

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/serviceaccounts/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ServiceAccount 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">DeleteOptions</a>

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **gracePeriodSeconds** (**查询参数**): integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential** (**查询参数**): boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

- **propagationPolicy** (*in query*): string

  <a href="">propagationPolicy</a>

#### 响应

200 (<a href="">ServiceAccount</a>): OK

202 (<a href="">ServiceAccount</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 ServiceAccount 的集合

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/serviceaccounts

#### 参数

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">DeleteOptions</a>

- **continue** (**查询参数**): string

  <a href="">continue</a>

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldSelector** (**查询参数**): string

  <a href="">fieldSelector</a>

- **gracePeriodSeconds** (**查询参数**): integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential** (**查询参数**): boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **labelSelector** (**查询参数**): string

  <a href="">labelSelector</a>

- **limit** (**查询参数**): integer

  <a href="">limit</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

- **propagationPolicy** (**查询参数**): string

  <a href="">propagationPolicy</a>

- **resourceVersion** (**查询参数**): string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** (**查询参数**): string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** (**查询参数**): boolean

<a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** (**查询参数**): integer

  <a href="">timeoutSeconds</a>

#### 响应

200 (<a href="">Status</a>): OK

401: Unauthorized
