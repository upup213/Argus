> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/policy-resources/resource-quota-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## ResourceQuota {#ResourceQuota}

ResourceQuota 设置每个命名空间强制执行的聚合配额限制。

<hr>

- **apiVersion**: v1

- **kind**: ResourceQuota

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">ResourceQuotaSpec</a>)

  `spec` 定义所需的配额。
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status

- **status** (<a href="">ResourceQuotaStatus</a>)

  `status` 定义实际执行的配额及其当前使用情况。
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status

## ResourceQuotaSpec {#ResourceQuotaSpec}

ResourceQuotaSpec 定义为 Quota 强制执行所需的硬限制。

<hr>

- **hard** (map[string]<a href="">Quantity</a>)

  `hard` 是每种指定资源所需的硬性限制集合。更多信息：
  https://kubernetes.io/docs/concepts/policy/resource-quotas/

- **scopeSelector** (ScopeSelector)

  `scopeSelector` 也是一组过滤器的集合，和 `scopes` 类似，
  必须匹配配额所跟踪的每个对象，但使用 ScopeSelectorOperator 结合可能的值来表示。
  对于要匹配的资源，必须同时匹配 scopes 和 `scopeSelector`（如果在 `spec` 中设置了的话）。

  <a name="ScopeSelector"></a>

  `scope` 选择算符表示的是由限定范围的资源选择算符进行**逻辑与**运算得出的结果。

  - **scopeSelector.matchExpressions** ([]ScopedResourceSelectorRequirement)

    **原子：将在合并期间被替换**

    按资源范围划分的范围选择算符需求列表。

    <a name="ScopedResourceSelectorRequirement"></a>

    限定范围的资源选择算符需求是一种选择算符，包含值、范围名称和将二者关联起来的运算符。

    - **scopeSelector.matchExpressions.operator** (string)，必需

      表示范围与一组值之间的关系。有效的运算符为 `In`、`NotIn`、`Exists`、`DoesNotExist`。

      可能的枚举值：
        - `"DoesNotExist"`
        - `"Exists"`
        - `"In"`
        - `"NotIn"`

    - **scopeSelector.matchExpressions.scopeName** (string)，必需

      选择器所适用的范围的名称。

      可能的枚举值：

        - `"BestEffort"` 匹配所有 BestEffort 服务质量的 Pod 对象
        - `"CrossNamespacePodAffinity"` 匹配所有提到跨命名空间 Pod（反）亲和性的 Pod 对象
        - `"NotBestEffort"` 匹配所有非 BestEffort 服务质量的 Pod 对象
        - `"NotTerminating"` 匹配所有 `spec.activeDeadlineSeconds` 为 nil 的 Pod 对象
        - `"PriorityClass"` 匹配所有指定了优先级类的 Pod 对象
        - `"Terminating"` 匹配所有 `spec.activeDeadlineSeconds >=0` 的 Pod 对象
        - `"VolumeAttributesClass"` 匹配所有指定了卷属性类的 PVC 对象

    - **scopeSelector.matchExpressions.values** ([]string)

      **原子：将在合并期间被替换**

      字符串值数组。
      如果操作符是 `In` 或 `NotIn`，`values` 数组必须是非空的。
      如果操作符是 `Exists` 或 `DoesNotExist`，`values` 数组必须为空。
      该数组将在策略性合并补丁操作期间被替换。

- **scopes** ([]string)

  **原子：将在合并期间被替换**

  一个匹配被配额跟踪的所有对象的过滤器集合。
  如果没有指定，则默认匹配所有对象。

## ResourceQuotaStatus {#ResourceQuotaStatus}

ResourceQuotaStatus 定义硬性限制和观测到的用量。

<hr>

- **hard** (map[string]<a href="">Quantity</a>)

  `hard` 是每种指定资源所强制实施的硬性限制集合。更多信息：
  https://kubernetes.io/docs/concepts/policy/resource-quotas/

- **used** (map[string]<a href="">Quantity</a>)

  `used` 是当前命名空间中所观察到的资源总用量。

## ResourceQuotaList {#ResourceQuotaList}

ResourceQuotaList 是 ResourceQuota 列表。

<hr>

- **apiVersion**：v1

- **kind**：ResourceQuotaList

- **metadata** (<a href="">ListMeta</a>)

  标准列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds

- **items** ([]<a href="">ResourceQuota</a>)，必需

  `items` 是 ResourceQuota 对象的列表。更多信息：
  https://kubernetes.io/docs/concepts/policy/resource-quotas/

## 操作 {#Operations}

<hr>

### `get` 读取指定的 ResourceQuota

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/resourcequotas/{name}

#### 参数

- **name** （**路径参数**）: string，必需

  ResourceQuota 的名称。

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ResourceQuota</a>): OK

401: Unauthorized

### `get` 读取指定的 ResourceQuota 的状态

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/resourcequotas/{name}/status

#### 参数

- **name** （**路径参数**）: string，必需

  ResourceQuota 的名称。

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ResourceQuota</a>): OK

401: Unauthorized

### `list` 列出或监视 ResourceQuota 类别的对象

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/resourcequotas

#### 参数

- **namespace**（**路径参数**）: string，必需

  <a href="">namespace</a>

- **allowWatchBookmarks**（**查询参数**）: boolean

  <a href="">allowWatchBookmarks</a>

- **continue**（**查询参数**）: string

  <a href="">continue</a>

- **fieldSelector**（**查询参数**）: string

  <a href="">fieldSelector</a>

- **labelSelector**（**查询参数**）: string

  <a href="">labelSelector</a>

- **limit**（**查询参数**）: integer

  <a href="">limit</a>

- **pretty**（**查询参数**）: string

  <a href="">pretty</a>

- **resourceVersion**（**查询参数**）: string

  <a href="">resourceVersion</a>

- **resourceVersionMatch**（**查询参数**）: string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents**（**查询参数**）: boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds**（**查询参数**）: integer

  <a href="">timeoutSeconds</a>

- **watch**（**查询参数**）: boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">ResourceQuotaList</a>): OK

401: Unauthorized

### `list` 列出或监视 ResourceQuota 类别的对象

#### HTTP 请求

GET /api/v1/resourcequotas

#### 参数

- **allowWatchBookmarks**（**查询参数**）: boolean

  <a href="">allowWatchBookmarks</a>

- **continue**（**查询参数**）: string

  <a href="">continue</a>

- **fieldSelector**（**查询参数**）: string

  <a href="">fieldSelector</a>

- **labelSelector**（**查询参数**）: string

  <a href="">labelSelector</a>

- **limit**（**查询参数**）: integer

  <a href="">limit</a>

- **pretty**（**查询参数**）: string

  <a href="">pretty</a>

- **resourceVersion**（**查询参数**）: string

  <a href="">resourceVersion</a>

- **resourceVersionMatch**（**查询参数**）: string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents**（**查询参数**）: boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds**（**查询参数**）: integer

  <a href="">timeoutSeconds</a>

- **watch**（**查询参数**）: boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">ResourceQuotaList</a>): OK

401: Unauthorized

### `create` 创建一个 ResourceQuota

#### HTTP 请求

POST /api/v1/namespaces/{namespace}/resourcequotas

#### 参数

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **body**: <a href="">ResourceQuota</a>，必需

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）: string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）: string

  <a href="">fieldValidation</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ResourceQuota</a>): OK

201 (<a href="">ResourceQuota</a>): Created

202 (<a href="">ResourceQuota</a>): Accepted

401: Unauthorized

### `update` 更新指定的 ResourceQuota

#### HTTP 请求

PUT /api/v1/namespaces/{namespace}/resourcequotas/{name}

#### 参数

- **name** （**路径参数**）: string，必需

  ResourceQuota 的名称。

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **body**: <a href="">ResourceQuota</a>，必需

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）: string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）: string

  <a href="">fieldValidation</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ResourceQuota</a>): OK

201 (<a href="">ResourceQuota</a>): Created

401: Unauthorized

### `update` 更新指定 ResourceQuota 的状态

#### HTTP 请求

PUT /api/v1/namespaces/{namespace}/resourcequotas/{name}/status

#### 参数

- **name** （**路径参数**）: string，必需

  ResourceQuota 的名称。

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **body**: <a href="">ResourceQuota</a>，必需

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）: string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）: string

  <a href="">fieldValidation</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ResourceQuota</a>): OK

201 (<a href="">ResourceQuota</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 ResourceQuota

#### HTTP 请求

PATCH /api/v1/namespaces/{namespace}/resourcequotas/{name}

#### 参数

- **name** （**路径参数**）: string，必需

  ResourceQuota 的名称。

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **body**: <a href="">Patch</a>，必需

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）: string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）: string

  <a href="">fieldValidation</a>

- **force** （**查询参数**）: boolean

  <a href="">force</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ResourceQuota</a>): OK

201 (<a href="">ResourceQuota</a>): Created

401: Unauthorized

### `patch` 部分更新指定 ResourceQuota 的状态

#### HTTP 请求

PATCH /api/v1/namespaces/{namespace}/resourcequotas/{name}/status

#### 参数

- **name** （**路径参数**）: string，必需

  ResourceQuota 的名称。

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **body**: <a href="">Patch</a>，必需

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）: string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）: string

  <a href="">fieldValidation</a>

- **force** （**查询参数**）: boolean

  <a href="">force</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ResourceQuota</a>): OK

201 (<a href="">ResourceQuota</a>): Created

401: Unauthorized

### `delete` 删除 ResourceQuota

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/resourcequotas/{name}

#### 参数

- **name** （**路径参数**）: string，必需

  ResourceQuota 的名称。

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **body**: <a href="">DeleteOptions</a>

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **gracePeriodSeconds** （**查询参数**）: integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential** （**查询参数**）: boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

- **propagationPolicy** （**查询参数**）: string

  <a href="">propagationPolicy</a>

#### 响应

200 (<a href="">ResourceQuota</a>): OK

202 (<a href="">ResourceQuota</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 ResourceQuota 的集合

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/resourcequotas

#### 参数

- **namespace** （**路径参数**）: string，必需

  <a href="">namespace</a>

- **body**: <a href="">DeleteOptions</a>

- **continue** （**查询参数**）: string

  <a href="">continue</a>

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldSelector** （**查询参数**）: string

  <a href="">fieldSelector</a>

- **gracePeriodSeconds** （**查询参数**）: integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential** （**查询参数**）: boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **labelSelector** （**查询参数**）: string

  <a href="">labelSelector</a>

- **limit** （**查询参数**）: integer

  <a href="">limit</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

- **propagationPolicy** （**查询参数**）: string

  <a href="">propagationPolicy</a>

- **resourceVersion** （**查询参数**）: string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** （**查询参数**）: string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** (**查询参数**): boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** （**查询参数**）: integer

  <a href="">timeoutSeconds</a>

#### 响应

200 (<a href="">Status</a>): OK

401: Unauthorized
