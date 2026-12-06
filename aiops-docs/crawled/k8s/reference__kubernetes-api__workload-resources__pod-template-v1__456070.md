> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/workload-resources/pod-template-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## PodTemplate {#PodTemplate}

PodTemplate 描述一种模板，用来为预定义的 Pod 生成副本。

<hr>

- **apiVersion**: v1

- **kind**: PodTemplate

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **template** (<a href="">PodTemplateSpec</a>)

  `template` 定义将基于此 Pod 模板所创建的 Pod。
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status

## PodTemplateSpec {#PodTemplateSpec}

PodTemplateSpec 描述基于某模板所创建的 Pod 所应具有的数据。

<hr>

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">PodSpec</a>)

  Pod 预期行为的规约。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status

## PodTemplateList {#PodTemplateList}

PodTemplateList 是 PodTemplate 对象的列表。

<hr>

- **apiVersion**: v1

- **kind**: PodTemplateList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds

- **items** ([]<a href="">PodTemplate</a>)，必需

  PodTemplate 对象列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 PodTemplate

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/podtemplates/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  PodTemplate 的名称。

- **namespace**（**路径参数**）：string，必需

  <a href="">namespace</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">PodTemplate</a>): OK

401: Unauthorized

### `list` 列出或监视 PodTemplate 类型的对象

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/podtemplates

#### 参数

- **namespace**（**路径参数**）：string，必需

  <a href="">namespace</a>

- **allowWatchBookmarks**（**查询参数**）：boolean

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

- **resourceVersion**（**查询参数**）：string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents**（**查询参数**）: boolean

  <a href="">sendInitialEvents</a>

- **shardSelector**（**查询参数**）: string

  <a href="">shardSelector</a>

- **timeoutSeconds**（**查询参数**）：integer

  <a href="">timeoutSeconds</a>

- **watch**（**查询参数**）：boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">PodTemplateList</a>): OK

401: Unauthorized

### `list` 列出或监视 PodTemplate 类型的对象

#### HTTP 请求

GET /api/v1/podtemplates

#### 参数

- **allowWatchBookmarks**（**查询参数**）：boolean

  <a href="">allowWatchBookmarks</a>

- **continue**（**查询参数**）：string

  <a href="">continue</a>

- **fieldSelector** （**查询参数**）：string

  <a href="">fieldSelector</a>

- **labelSelector** （**查询参数**）：string

  <a href="">labelSelector</a>

- **limit** （**查询参数**）：integer

  <a href="">limit</a>

- **pretty** （**查询参数**）：string

  <a href="">pretty</a>

- **resourceVersion** （**查询参数**）：string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** （**查询参数**）：string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents**（**查询参数**）: boolean

  <a href="">sendInitialEvents</a>

- **shardSelector**（**查询参数**）: string

  <a href="">shardSelector</a>

- **timeoutSeconds** （**查询参数**）：integer

  <a href="">timeoutSeconds</a>

- **watch** （**查询参数**）：boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">PodTemplateList</a>): OK

401: Unauthorized

### `create` 创建一个 PodTemplate

#### HTTP 请求

POST /api/v1/namespaces/{namespace}/podtemplates

#### 参数

- **namespace** （**路径参数**）：string，必需

  <a href="">namespace</a>

- **body**: <a href="">PodTemplate</a>，必需

- **dryRun** （**查询参数**）：string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）：string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）：string

  <a href="">fieldValidation</a>

- **pretty** （**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">PodTemplate</a>): OK

201 (<a href="">PodTemplate</a>): Created

202 (<a href="">PodTemplate</a>): Accepted

401: Unauthorized

### `update` 替换指定的 PodTemplate

#### HTTP 请求

PUT /api/v1/namespaces/{namespace}/podtemplates/{name}

#### 参数

- **name** （**路径参数**）：string，必需

  PodTemplate 的名称。

- **namespace** （**路径参数**）：string，必需

  <a href="">namespace</a>

- **body**: <a href="">PodTemplate</a>，必需

- **dryRun** （**查询参数**）：string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）：string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）：string

  <a href="">fieldValidation</a>

- **pretty** （**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">PodTemplate</a>): OK

201 (<a href="">PodTemplate</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 PodTemplate

#### HTTP 请求

PATCH /api/v1/namespaces/{namespace}/podtemplates/{name}

#### 参数

- **name** （**路径参数**）：string，必需

  PodTemplate 的名称。

- **namespace** （**路径参数**）：string，必需

  <a href="">namespace</a>

- **body**: <a href="">Patch</a>，必需

- **dryRun** （**查询参数**）：string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）：string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）：string

  <a href="">fieldValidation</a>

- **force** （**查询参数**）：boolean

  <a href="">force</a>

- **pretty** （**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">PodTemplate</a>): OK

201 (<a href="">PodTemplate</a>): Created

401: Unauthorized

### `delete` 删除一个 PodTemplate

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/podtemplates/{name}

#### 参数

- **name** （**路径参数**）：string，必需

  PodTemplate 的名称。

- **namespace** （**路径参数**）：string，必需

  <a href="">namespace</a>

- **body**: <a href="">DeleteOptions</a>

- **dryRun** （**查询参数**）：string

  <a href="">dryRun</a>

- **gracePeriodSeconds** （**查询参数**）：integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential** (**查询参数**): boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

- **propagationPolicy**（**查询参数**）：string

  <a href="">propagationPolicy</a>

#### 响应

200 (<a href="">PodTemplate</a>): OK

202 (<a href="">PodTemplate</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 PodTemplate 的集合

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/podtemplates

#### 参数

- **namespace**（**路径参数**）：string，必需

  <a href="">namespace</a>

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

- **resourceVersion**（**查询参数**）：string

  <a href="">resourceVersion</a>

- **resourceVersionMatch**（**查询参数**）：string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents**（**查询参数**）: boolean

  <a href="">sendInitialEvents</a>

- **shardSelector**（**查询参数**）: string

  <a href="">shardSelector</a>

- **timeoutSeconds**（**查询参数**）：integer

  <a href="">timeoutSeconds</a>

#### 响应

200 (<a href="">Status</a>): OK

401: Unauthorized
