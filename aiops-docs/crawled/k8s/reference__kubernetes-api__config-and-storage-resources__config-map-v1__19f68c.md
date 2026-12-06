> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/config-and-storage-resources/config-map-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## ConfigMap {#ConfigMap}

ConfigMap 包含供 Pod 使用的配置数据。

<hr>

- **apiVersion**: v1

- **kind**: ConfigMap

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。
  更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **binaryData** (map[string][]byte)

  `binaryData` 包含二进制数据。
  每个键必须由字母、数字、“-”、“\_” 或 “.” 组成。
  `binaryData` 可以包含不在 UTF-8 范围中的字节序列。
  `binaryData` 中存储的键不得与 `data` 字段中的键重叠，这在验证过程中是强制要求。
  使用此字段需要 apiserver 和 kubelet 的版本高于 1.10。

- **data** (map[string]string)

  `data` 包含配置数据。
  每个键必须由字母、数字、“-”、“\_” 或 “.” 组成。
  如果值包含非 UTF-8 字节序列，则必须使用 binaryData 字段。
  `data` 中存储的键不得与 binaryData 字段中的键重叠，这在验证过程中是强制要求。

- **immutable** (boolean)

  如果 `immutable` 设为 true，
  则确保不会更新 ConfigMap 中存储的数据（只能修改对象元数据）。
  如果未设为 true，则可以随时修改此字段。
  默认为 nil。

## ConfigMapList {#ConfigMapList}

ConfigMapList 是包含 ConfigMap 对象列表的资源。

<hr>

- **apiVersion**: v1

- **kind**: ConfigMapList

- **metadata** (<a href="">ListMeta</a>)

  更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **items** ([]<a href="">ConfigMap</a>)，必需

  `items` 是 ConfigMap 的列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 ConfigMap

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/configmaps/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ConfigMap 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ConfigMap</a>): OK

401: Unauthorized

### `list` 列出或观测类别为 ConfigMap 的对象

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/configmaps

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

200 (<a href="">ConfigMapList</a>): OK

401: Unauthorized

### `list` 列出或观测类别为 ConfigMap 的对象

#### HTTP 请求

GET /api/v1/configmaps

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

200 (<a href="">ConfigMapList</a>): OK

401: Unauthorized

### `create` 创建 ConfigMap

#### HTTP 请求

POST /api/v1/namespaces/{namespace}/configmaps

#### 参数

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">ConfigMap</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ConfigMap</a>): OK

201 (<a href="">ConfigMap</a>): Created

202 (<a href="">ConfigMap</a>): Accepted

401: Unauthorized

### `update` 替换指定的 ConfigMap

#### HTTP 请求

PUT /api/v1/namespaces/{namespace}/configmaps/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ConfigMap 的名称

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">ConfigMap</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">ConfigMap</a>): OK

201 (<a href="">ConfigMap</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 ConfigMap

#### HTTP 请求

PATCH /api/v1/namespaces/{namespace}/configmaps/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ConfigMap 的名称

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

200 (<a href="">ConfigMap</a>): OK

201 (<a href="">ConfigMap</a>): Created

401: Unauthorized

### `delete` 删除 ConfigMap

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/configmaps/{name}

#### 参数

- **name** (**路径参数**): string，必需

  ConfigMap 的名称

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

### `deletecollection` 删除 ConfigMap 的集合

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/configmaps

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
