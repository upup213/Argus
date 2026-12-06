> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/workload-resources/priority-class-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: scheduling.k8s.io/v1`

`import "k8s.io/api/scheduling/v1"`

## PriorityClass {#PriorityClass}

PriorityClass 定义从优先级类名到优先级数值的映射。取值可以是任何有效的整数。

<hr>

- **apiVersion**: scheduling.k8s.io/v1

- **kind**: PriorityClass

- **metadata** (<a href="">ObjectMeta</a>)

  标准对象的元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **description** (string)

  `description` 是一个任意字符串，通常提供有关何时应使用此优先级的指南。

- **globalDefault** (boolean)

  `globalDefault` 指定是否应将此 PriorityClass 视为没有任何优先级类的 Pod 的默认优先级。
  只有一个 PriorityClass 可以标记为 `globalDefault`。
  但是，如果存在多个 PriorityClasses 且其 `globalDefault` 字段设置为 `true`，
  则将使用此类全局默认 PriorityClasses 的最小值作为默认优先级。

- **preemptionPolicy** (string)

  `preemptionPolicy` 是与抢占优先级较低的 Pod 相关的策略。
  可选值：Never、PreemptLowerPriority。
  如果未设置，则默认为 PreemptLowerPriority。

  可能的枚举值：

  - `"Never"` 表示 Pod 永远不会抢占其他低优先级的 Pod。
  - `"PreemptLowerPriority"` 表示 Pod 可以抢占其他低优先级的 Pod。

- **value** （int32），必需

  `value` 表示此优先级的整数值。这是 Pod 在其 Pod 规约中有此类名称时收到的实际优先级。

## PriorityClassList {#PriorityClassList}

PriorityClassList 是优先级类的集合。

<hr>

- **apiVersion**: scheduling.k8s.io/v1

- **kind**: PriorityClassList

- **metadata** (<a href="">ListMeta</a>)

  标准列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **items** ([]<a href="">PriorityClass</a>)，必需

  `items` 是 PriorityClass 的列表。

## 操作 {#Operations}

<hr>

### `get` 读取特定的 PriorityClass

#### HTTP 请求

GET /apis/scheduling.k8s.io/v1/priorityclasses/{name}

#### 参数

- **name** （**路径参数**）：string，必需

  PriorityClass 的名称。

- **pretty** （**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">PriorityClass</a>): OK

401: Unauthorized

### `list` 列出或观察 PriorityClass 类别的对象

#### HTTP 请求

GET /apis/scheduling.k8s.io/v1/priorityclasses

#### 参数

- **allowWatchBookmarks** （**查询参数**）：boolean

  <a href="">allowWatchBookmarks</a>

- **continue**（**查询参数**）：string

  <a href="">continue</a>

- **fieldSelector**（**查询参数**）：string

  <a href="">fieldSelector</a>

- **labelSelector**（**查询参数**）：string

  <a href="">labelSelector</a>

- **limit**（**查询参数**）：integer

  <a href="">limit</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

- **resourceVersion**（**查询参数**）：string

  <a href="">resourceVersion</a>

- **resourceVersionMatch**（**查询参数**）：string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents**（**查询参数**）：boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds**（**查询参数**）：integer

  <a href="">timeoutSeconds</a>

- **watch**（**查询参数**）：boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">PriorityClassList</a>): OK

401: Unauthorized

### `create` 创建一个 PriorityClass

#### HTTP 请求

POST /apis/scheduling.k8s.io/v1/priorityclasses

#### 参数

- **body**: <a href="">PriorityClass</a>，必需

- **dryRun**（**查询参数**）：string

  <a href="">dryRun</a>

- **fieldManager**（**查询参数**）：string

  <a href="">fieldManager</a>

- **fieldValidation**（**查询参数**）：string

  <a href="">fieldValidation</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">PriorityClass</a>): OK

201 (<a href="">PriorityClass</a>): Created

202 (<a href="">PriorityClass</a>): Accepted

401: Unauthorized

### `update` 替换指定的 PriorityClass

#### HTTP 请求

PUT /apis/scheduling.k8s.io/v1/priorityclasses/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  PriorityClass 的名称。

- **body**: <a href="">PriorityClass</a>，必需

- **dryRun**（**查询参数**）：string

  <a href="">dryRun</a>

- **fieldManager**（**查询参数**）：string

  <a href="">fieldManager</a>

- **fieldValidation**（**查询参数**）：string

  <a href="">fieldValidation</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">PriorityClass</a>): OK

201 (<a href="">PriorityClass</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 PriorityClass

#### HTTP 请求

PATCH /apis/scheduling.k8s.io/v1/priorityclasses/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  PriorityClass 的名称。

- **body**: <a href="">Patch</a>，必需

- **dryRun**（**查询参数**）：string

  <a href="">dryRun</a>

- **fieldManager**（**查询参数**）：string

  <a href="">fieldManager</a>

- **fieldValidation**（**查询参数**）：string

  <a href="">fieldValidation</a>

- **force**（**查询参数**）：boolean

  <a href="">force</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">PriorityClass</a>): OK

201 (<a href="">PriorityClass</a>): Created

401: Unauthorized

### `delete` 删除一个 PriorityClass

#### HTTP 请求

DELETE /apis/scheduling.k8s.io/v1/priorityclasses/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  PriorityClass 的名称。

- **body**: <a href="">DeleteOptions</a>

- **dryRun**（**查询参数**）：string

  <a href="">dryRun</a>

- **gracePeriodSeconds**（**查询参数**）：integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential** (**查询参数**): boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

- **propagationPolicy**（**查询参数**）：string

  <a href="">propagationPolicy</a>

#### 响应

200 (<a href="">Status</a>): OK

202 (<a href="">Status</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 PriorityClass 集合

#### HTTP 请求

DELETE /apis/scheduling.k8s.io/v1/priorityclasses

#### 参数

- **body**: <a href="">DeleteOptions</a>

- **continue**（**查询参数**）：string

  <a href="">continue</a>

- **dryRun**（**查询参数**）：string

  <a href="">dryRun</a>

- **fieldSelector**（**查询参数**）：string

  <a href="">fieldSelector</a>

- **gracePeriodSeconds**（**查询参数**）：integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential** (**查询参数**): boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **labelSelector**（**查询参数**）：string

  <a href="">labelSelector</a>

- **limit**（**查询参数**）：integer

  <a href="">limit</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

- **propagationPolicy**（**查询参数**）：string

  <a href="">propagationPolicy</a>

- **resourceVersion** （**查询参数**）：string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** （**查询参数**）：string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** (**查询参数**): boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** （**查询参数**）：integer

  <a href="">timeoutSeconds</a>

#### 响应

200 (<a href="">Status</a>): OK

401: Unauthorized
