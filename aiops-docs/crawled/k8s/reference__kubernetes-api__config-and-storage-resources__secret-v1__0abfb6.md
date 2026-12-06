> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/config-and-storage-resources/secret-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## Secret {#Secret}

Secret 包含某些类别的秘密数据。
data 字段值的总字节必须小于 MaxSecretSize 字节。

<hr>

- **apiVersion**: v1

- **kind**: Secret

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **data** (map[string][]byte)

  `data` 包含秘密数据。
  每个键必须由字母、数字、“-”、“_” 或 “.” 组成。
  秘密数据的序列化格式是 base64 编码的字符串，表示此处的任意（可能是非字符串）数据值。
  请参阅 https://tools.ietf.org/html/rfc4648#section-4

- **immutable** (boolean)

  如果 `immutable` 设为 true，则确保不会更新 Secret 中存储的数据（只能修改对象元数据）。
  如果未设为 true，则可以随时修改此字段。
  默认为 nil。

- **stringData** (map[string]string)

  `stringData` 允许指定字符串格式的非二进制秘密数据。
  为了方便起见，它作为只写输入字段提供。
  写入时将所有键和值合并到 `data` 字段，且覆盖任何现有的值。
  从 API 读取时绝不会输出 `stringData` 字段。

- **type** (string)

  用于满足程序化方式处理秘密数据。更多信息：
  https://kubernetes.io/zh-cn/docs/concepts/configuration/secret/#secret-types

## SecretList {#SecretList}

SecretList 是 Secret 的列表。

<hr>

- **apiVersion**: v1

- **kind**: SecretList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds

- **items** ([]<a href="">Secret</a>)，必需

  `items` 是 Secret 对象的列表。更多信息：
  https://kubernetes.io/zh-cn/docs/concepts/configuration/secret

## 操作 {#Operations}

<hr>

### `get` 读取指定的 Secret

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/secrets/{name}

#### 参数

- **name** (**路径参数**): string，必需

  Secret 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Secret</a>): OK

401: Unauthorized

### `list` 列举或观测类别为 Secret 的对象

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/secrets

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

200 (<a href="">SecretList</a>): OK

401: Unauthorized

### `list` 列举或观测类别为 Secret 的对象

#### HTTP 请求

GET /api/v1/secrets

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

200 (<a href="">SecretList</a>): OK

401: Unauthorized

### `create` 创建 Secret

#### HTTP 请求

POST /api/v1/namespaces/{namespace}/secrets

#### 参数

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">Secret</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Secret</a>): OK

201 (<a href="">Secret</a>): Created

202 (<a href="">Secret</a>): Accepted

401: Unauthorized

### `update` 替换指定的 Secret

#### HTTP 请求

PUT /api/v1/namespaces/{namespace}/secrets/{name}

#### 参数

- **name** (**路径参数**): string，必需

  Secret 的名称。

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">Secret</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Secret</a>): OK

201 (<a href="">Secret</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 Secret

#### HTTP 请求

PATCH /api/v1/namespaces/{namespace}/secrets/{name}

#### 参数

- **name** (**路径参数**): string，必需

  Secret 的名称。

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

200 (<a href="">Secret</a>): OK

201 (<a href="">Secret</a>): Created

401: Unauthorized

### `delete` 删除 Secret

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/secrets/{name}

#### 参数

- **name** (**路径参数**): string，必需

  Secret 的名称。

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

### `deletecollection` 删除 Secret 的集合

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/secrets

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
