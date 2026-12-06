> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/authorization-resources/cluster-role-binding-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: rbac.authorization.k8s.io/v1`

`import "k8s.io/api/rbac/v1"`

## ClusterRoleBinding {#ClusterRoleBinding}

ClusterRoleBinding 引用 ClusterRole，但不包含它。
它可以引用全局命名空间中的 ClusterRole，并通过 Subject 添加主体信息。

<hr>

- **apiVersion**: rbac.authorization.k8s.io/v1

- **kind**: ClusterRoleBinding

- **metadata** (<a href="">ObjectMeta</a>)

  标准对象的元数据。

- **roleRef** (RoleRef)，必需

  `roleRef` 只能引用全局命名空间中的 ClusterRole。
  如果无法解析 `roleRef`，则 Authorizer 必定返回一个错误。这个字段是不可变的。

  <a name="RoleRef"></a>
  **RoleRef 包含指向正被使用的角色的信息。**

  - **roleRef.kind** (string)，必需

    `kind` 是被引用的资源的类别

  - **roleRef.name** (string)，必需

    `name` 是被引用的资源的名称

  - **roleRef.apiGroup** (string)，必需

    `apiGroup` 是被引用资源的组

- **subjects** ([]Subject)

  **原子性：将在合并期间被替换**

  `subjects` 包含角色所适用的对象的引用。

  <a name="Subject"></a>
  **Subject 包含对角色绑定所适用的对象或用户标识的引用。其中可以包含直接 API 对象的引用或非对象（如用户名和组名）的值。**

  - **subjects.kind** (string)，必需

    被引用的对象的类别。这个 API 组定义的值是 `User`、`Group` 和 `ServiceAccount`。
    如果 Authorizer 无法识别类别值，则 Authorizer 应报告一个错误。

  - **subjects.name** (string)，必需

    被引用的对象的名称。

  - **subjects.apiGroup** (string)

    `apiGroup` 包含被引用主体的 API 组。对于 ServiceAccount 主体默认为 ""。
    对于 User 和 Group 主体，默认为 "rbac.authorization.k8s.io"。

  - **subjects.namespace** (string)

    被引用对象的命名空间。
    如果对象类别是 "User" 或 "Group" 等非命名空间作用域的对象且该值不为空，
    则 Authorizer 应报告一个错误。

## ClusterRoleBindingList {#ClusterRoleBindingList}

ClusterRoleBindingList 是 ClusterRoleBinding 的集合。

<hr>

- **apiVersion**: rbac.authorization.k8s.io/v1
- **kind**: ClusterRoleBindingList

- **metadata** (<a href="">ListMeta</a>)

  标准的对象元数据。

- **items** ([]<a href="">ClusterRoleBinding</a>)，必需

  `items` 是 ClusterRoleBindings 的列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 ClusterRoleBinding

#### HTTP 请求

GET /apis/rbac.authorization.k8s.io/v1/clusterrolebindings/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ClusterRoleBinding 的名称。

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ClusterRoleBinding</a>): OK

401: Unauthorized

### `list` 列出或观测类别为 ClusterRoleBinding 的对象

#### HTTP 请求

GET /apis/rbac.authorization.k8s.io/v1/clusterrolebindings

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

200 (<a href="">ClusterRoleBindingList</a>): OK

401: Unauthorized

### `create` 创建 ClusterRoleBinding

#### HTTP 请求

POST /apis/rbac.authorization.k8s.io/v1/clusterrolebindings

#### 参数

- **body**: <a href="">ClusterRoleBinding</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ClusterRoleBinding</a>): OK

201 (<a href="">ClusterRoleBinding</a>): Created

202 (<a href="">ClusterRoleBinding</a>): Accepted

401: Unauthorized

### `update` 替换指定的 ClusterRoleBinding

#### HTTP 请求

PUT /apis/rbac.authorization.k8s.io/v1/clusterrolebindings/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ClusterRoleBinding 的名称。

- **body**: <a href="">ClusterRoleBinding</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ClusterRoleBinding</a>): OK

201 (<a href="">ClusterRoleBinding</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 ClusterRoleBinding

#### HTTP 请求

PATCH /apis/rbac.authorization.k8s.io/v1/clusterrolebindings/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ClusterRoleBinding 的名称。

- **body**: <a href="">Patch</a>，必需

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

200 (<a href="">ClusterRoleBinding</a>): OK

201 (<a href="">ClusterRoleBinding</a>): Created

401: Unauthorized

### `delete` 删除 ClusterRoleBinding

#### HTTP 请求

DELETE /apis/rbac.authorization.k8s.io/v1/clusterrolebindings/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ClusterRoleBinding 的名称。

- **body**: <a href="">DeleteOptions</a>

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **gracePeriodSeconds** (**查询参数**): integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential** (**查询参数**): boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

- **propagationPolicy** (**查询参数**): string

  <a href="">propagationPolicy</a>

#### 响应

200 (<a href="">Status</a>): OK

202 (<a href="">Status</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 ClusterRoleBinding 的集合

#### HTTP 请求

DELETE /apis/rbac.authorization.k8s.io/v1/clusterrolebindings

#### 参数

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
