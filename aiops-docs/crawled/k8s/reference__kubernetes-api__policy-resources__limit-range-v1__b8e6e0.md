> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/policy-resources/limit-range-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## LimitRange {#LimitRange}

LimitRange 设置名字空间中每个资源类别的资源用量限制。

<hr>

- **apiVersion**: v1

- **kind**: LimitRange

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">LimitRangeSpec</a>)

  `spec` 定义强制执行的限制。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status

## LimitRangeSpec {#LimitRangeSpec}

LimitRangeSpec 定义与类别匹配的资源的最小/最大使用限制。

<hr>

- **limits** ([]LimitRangeItem)，必需

  **原子：将在合并期间被替换**

  `limits` 是强制执行的 LimitRangeItem 对象的列表。

  <a name="LimitRangeItem"></a>
  **LimitRangeItem 定义与类别匹配的任意资源的最小/最大使用限制。**

  - **limits.type** (string)，必需

    此限制应用到的资源的类型。

  - **limits.default** (map[string]<a href="">Quantity</a>)

    资源限制被省略时按资源名称设定的默认资源要求限制值。

  - **limits.defaultRequest** (map[string]<a href="">Quantity</a>)

    `defaultRequest` 是资源请求被省略时按资源名称设定的默认资源要求请求值。

  - **limits.max** (map[string]<a href="">Quantity</a>)

    按资源名称针对这种类别的最大使用约束。

  - **limits.maxLimitRequestRatio** (map[string]<a href="">Quantity</a>)

    如果指定 `maxLimitRequestRatio`，则所指定的资源必须设置非零的请求和限制值，
    且限制除以请求小于或等于这里列举的值；此属性用来表示所指定资源的最大突发用量。

  - **limits.min** (map[string]<a href="">Quantity</a>)

    按资源名称区分的，针对这种类别对象的最小用量约束。

## LimitRangeList {#LimitRangeList}

LimitRangeList 是 LimitRange 项的列表。

<hr>

- **apiVersion**: v1

- **kind**: LimitRangeList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds

- **items** ([]<a href="">LimitRange</a>)，必需

  `items` 是 LimitRange 对象的列表。更多信息：
  https://kubernetes.io/zh-cn/docs/concepts/configuration/manage-resources-containers/

## 操作 {#Operations}

<hr>

### `get` 读取指定的 LimitRange

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/limitranges/{name}

#### 参数

- **name** (**路径参数**): string，必需

  LimitRange 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">LimitRange</a>): OK

401: Unauthorized

### `list` 列出或监视 LimitRange 类别的对象

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/limitranges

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

200 (<a href="">LimitRangeList</a>): OK

401: Unauthorized

### `list` 列出或监视 LimitRange 类别的对象

#### HTTP 请求

GET /api/v1/limitranges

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

200 (<a href="">LimitRangeList</a>): OK

401: Unauthorized

### `create` 创建 LimitRange

#### HTTP 请求

POST /api/v1/namespaces/{namespace}/limitranges

#### 参数

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">LimitRange</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">LimitRange</a>): OK

201 (<a href="">LimitRange</a>): Created

202 (<a href="">LimitRange</a>): Accepted

401: Unauthorized

### `update` 替换指定的 LimitRange

#### HTTP 请求

PUT /api/v1/namespaces/{namespace}/limitranges/{name}

#### 参数

- **name** (**路径参数**): string，必需

  LimitRange 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">LimitRange</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">LimitRange</a>): OK

201 (<a href="">LimitRange</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 LimitRange

#### HTTP 请求

PATCH /api/v1/namespaces/{namespace}/limitranges/{name}

#### 参数

- **name** (**路径参数**): string，必需

  LimitRange 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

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

200 (<a href="">LimitRange</a>): OK

201 (<a href="">LimitRange</a>): Created

401: Unauthorized

### `delete` 删除 LimitRange

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/limitranges/{name}

#### 参数

- **name** (**路径参数**): string，必需

  LimitRange 的名称。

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

- **propagationPolicy** (**查询参数**): string

  <a href="">propagationPolicy</a>

#### 响应

200 (<a href="">Status</a>): OK

202 (<a href="">Status</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 LimitRange 的集合

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/limitranges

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
