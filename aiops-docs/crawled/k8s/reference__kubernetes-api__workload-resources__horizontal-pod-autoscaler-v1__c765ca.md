> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/workload-resources/horizontal-pod-autoscaler-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: autoscaling/v1`

`import "k8s.io/api/autoscaling/v1"`

## HorizontalPodAutoscaler {#HorizontalPodAutoscaler}

水平 Pod 自动缩放器的配置。

<hr>

- **apiVersion**: autoscaling/v1

- **kind**: HorizontalPodAutoscaler

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">HorizontalPodAutoscalerSpec</a>)，必需

  `spec` 定义自动缩放器的规约。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status.

- **status** (<a href="">HorizontalPodAutoscalerStatus</a>)

  `status` 是自动缩放器的当前信息。

## HorizontalPodAutoscalerSpec {#HorizontalPodAutoscalerSpec}

水平 Pod 自动缩放器的规约。

<hr>

- **maxReplicas** (int32)，必填

  `maxReplicas` 是自动扩缩器可以设置的 Pod 数量上限；
  不能小于 minReplicas。

- **scaleTargetRef** (CrossVersionObjectReference)，必填

  对被扩缩资源的引用；
  水平 Pod 自动缩放器将了解当前的资源消耗，并使用其 scale 子资源设置所需的 Pod 数量。

  <a name="CrossVersionObjectReference"></a>
  **CrossVersionObjectReference 包含足够的信息来让你识别出所引用的资源。**

  - **scaleTargetRef.kind** (string)，必填

    `kind` 是被引用对象的类别；更多信息：
    https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds

  - **scaleTargetRef.name** (string)，必填

    `name` 是被引用对象的名称；更多信息：
    https://kubernetes.io/docs/concepts/overview/working-with-objects/names/#names

  - **scaleTargetRef.apiVersion** (string)

    `apiVersion` 是被引用对象的 API 版本。

- **minReplicas** (int32)

  `minReplicas` 是自动缩放器可以缩减的副本数的下限。
  它默认为 1 个 Pod。
  如果启用了 Alpha 特性门控 HPAScaleToZero 并且配置了至少一个 Object 或 External 度量标准，
  则 `minReplicas` 允许为 0。
  只要至少有一个度量值可用，缩放就处于活动状态。

- **targetCPUUtilizationPercentage** (int32)

  `targetCPUUtilizationPercentage` 是所有 Pod 的目标平均 CPU 利用率（以请求 CPU 的百分比表示）；
  如果未指定，将使用默认的自动缩放策略。

## HorizontalPodAutoscalerStatus {#HorizontalPodAutoscalerStatus}

水平 Pod 自动缩放器的当前状态。

<hr>

- **currentReplicas** (int32)，必填

  `currentReplicas` 是此自动缩放器管理的 Pod 的当前副本数。

- **desiredReplicas** (int32)，必填

  `desiredReplicas` 是此自动缩放器管理的 Pod 副本的所需数量。

- **currentCPUUtilizationPercentage** (int32)

  `currentCPUUtilizationPercentage` 是当前所有 Pod 的平均 CPU 利用率，
  以请求 CPU 的百分比表示，
  例如：70 表示平均 Pod 现在正在使用其请求 CPU 的 70%。

- **lastScaleTime** (Time)

  `lastScaleTime` 是上次 HorizontalPodAutoscaler 缩放 Pod 的数量；
  自动缩放器用它来控制 Pod 数量的更改频率。

  <a name="Time"></a>
  **Time 是 time.Time 的包装类，支持正确地序列化为 YAML 和 JSON。
    为 time 包提供的许多工厂方法提供了包装类。**

- **observedGeneration** (int64)

  `observedGeneration` 是此自动缩放器观察到的最新一代。

## HorizontalPodAutoscalerList {#HorizontalPodAutoscalerList}

水平 Pod 自动缩放器对象列表。

<hr>

- **apiVersion**: autoscaling/v1

- **kind**: HorizontalPodAutoscalerList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。

- **items** ([]<a href="">HorizontalPodAutoscaler</a>), required

  `items` 是水平 Pod 自动缩放器对象的列表。

## 操作 {#Operations}

<hr>

### `get` 读取特定的 HorizontalPodAutoscaler

#### HTTP 请求

GET /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers/{name}

#### 参数

- **name**（**路径参数**）: string，必填

  HorizontalPodAutoscaler 的名称。

- **namespace**（**路径参数**）: string，必填

  <a href="">namespace</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">HorizontalPodAutoscaler</a>): OK

401: Unauthorized

### `get` 读取特定 HorizontalPodAutoscaler 的状态

#### HTTP 请求

GET /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers/{name}/status

#### 参数

- **name** （**路径参数**）: string，必填

  HorizontalPodAutoscaler 的名称。

- **namespace** （**路径参数**）: string，必填

  <a href="">namespace</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">HorizontalPodAutoscaler</a>): OK

401: Unauthorized

### `list` 列出或监视 HorizontalPodAutoscaler 类别的对象

#### HTTP 参数

GET /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers

#### 参数

- **namespace** （**路径参数**）: string，必填

  <a href="">namespace</a>

- **allowWatchBookmarks** （**查询参数**）: boolean

  <a href="">allowWatchBookmarks</a>

- **continue** （**查询参数**）: string

  <a href="">continue</a>

- **fieldSelector** （**查询参数**）: string

  <a href="">fieldSelector</a>

- **labelSelector** （**查询参数**）: string

  <a href="">labelSelector</a>

- **limit** （**查询参数**）: integer

  <a href="">limit</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

- **resourceVersion** （**查询参数**）: string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** （**查询参数**）: string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** （**查询参数**）： boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** (*查询参数**): integer

  <a href="">timeoutSeconds</a>

- **watch** （**查询参数**）: boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">HorizontalPodAutoscalerList</a>): OK

401: Unauthorized

### `list` 列出或监视 HorizontalPodAutoscaler 类别的对象

#### HTTP 请求

GET /apis/autoscaling/v1/horizontalpodautoscalers

#### 参数

- **allowWatchBookmarks** （**查询参数**）: boolean

  <a href="">allowWatchBookmarks</a>

- **continue** (*查询参数**): string

  <a href="">continue</a>

- **fieldSelector** （**查询参数**）: string

  <a href="">fieldSelector</a>

- **labelSelector** （**查询参数**）: string

  <a href="">labelSelector</a>

- **limit** （**查询参数**）: integer

  <a href="">limit</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

- **resourceVersion** （**查询参数**）: string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** （**查询参数**）: string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** （**查询参数**）： boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** （**查询参数**）: integer

  <a href="">timeoutSeconds</a>

- **watch** （**查询参数**）: boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">HorizontalPodAutoscalerList</a>): OK

401: Unauthorized

### `create` 创建一个 HorizontalPodAutoscaler

#### HTTP 请求

POST /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers

#### 参数

- **namespace** （**路径参数**）: string，必填

  <a href="">namespace</a>

- **body**: <a href="">HorizontalPodAutoscaler</a>，必填

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）: string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）: string

  <a href="">fieldValidation</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">HorizontalPodAutoscaler</a>): OK

201 (<a href="">HorizontalPodAutoscaler</a>): Created

202 (<a href="">HorizontalPodAutoscaler</a>): Accepted

401: Unauthorized

### `update` 替换特定的 HorizontalPodAutoscaler

#### HTTP 请求

PUT /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers/{name}

#### 参数

- **name** （**路径参数**）: string，必填

  HorizontalPodAutoscaler 的名称。

- **namespace** （**路径参数**）: string，必填

  <a href="">namespace</a>

- **body**: <a href="">HorizontalPodAutoscaler</a>，必填

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）: string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）: string

  <a href="">fieldValidation</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">HorizontalPodAutoscaler</a>): OK

201 (<a href="">HorizontalPodAutoscaler</a>): Created

401: Unauthorized

### `update` 替换特定 HorizontalPodAutoscaler 的状态

#### HTTP 请求

PUT /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers/{name}/status

#### 参数

- **name** （**路径参数**）: string，必填

  HorizontalPodAutoscaler 的名称。

- **namespace** （**路径参数**）: string，必填

  <a href="">namespace</a>

- **body**: <a href="">HorizontalPodAutoscaler</a>，必填

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **fieldManager** （**查询参数**）: string

  <a href="">fieldManager</a>

- **fieldValidation** （**查询参数**）: string

  <a href="">fieldValidation</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

#### 响应

200 (<a href="">HorizontalPodAutoscaler</a>): OK

201 (<a href="">HorizontalPodAutoscaler</a>): Created

401: Unauthorized

### `patch` 部分更新特定的 HorizontalPodAutoscaler

#### HTTP 请求

PATCH /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers/{name}

#### 参数

- **name** （**路径参数**）: string，必填

  HorizontalPodAutoscaler 的名称。

- **namespace** （**路径参数**）: string，必填

  <a href="">namespace</a>

- **body**: <a href="">Patch</a>，必填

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

200 (<a href="">HorizontalPodAutoscaler</a>): OK

201 (<a href="">HorizontalPodAutoscaler</a>): Created

401: Unauthorized

### `patch` 部分更新特定 HorizontalPodAutoscaler 的状态

#### HTTP 请求

PATCH /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers/{name}/status

#### 参数

- **name** （**路径参数**）: string，必填

  HorizontalPodAutoscaler 的名称。

- **namespace** （**路径参数**）: string，必填

  <a href="">namespace</a>

- **body**: <a href="">Patch</a>，必填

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

200 (<a href="">HorizontalPodAutoscaler</a>): OK

201 (<a href="">HorizontalPodAutoscaler</a>): Created

401: Unauthorized

### `delete` 删除一个 HorizontalPodAutoscaler

#### HTTP 请求

DELETE /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers/{name}

#### 参数

- **name** （**路径参数**）: string，必填

  HorizontalPodAutoscaler 的名称。

- **namespace** （**路径参数**）: string，必填

  <a href="">namespace</a>

- **body**: <a href="">DeleteOptions</a>

- **dryRun** （**查询参数**）: string

  <a href="">dryRun</a>

- **gracePeriodSeconds** （**查询参数**）: integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential**（**查询参数**）: boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **pretty** （**查询参数**）: string

  <a href="">pretty</a>

- **propagationPolicy** （**查询参数**）: string

  <a href="">propagationPolicy</a>

#### 响应

200 (<a href="">Status</a>): OK

202 (<a href="">Status</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 HorizontalPodAutoscaler 的集合

#### HTTP 请求

DELETE /apis/autoscaling/v1/namespaces/{namespace}/horizontalpodautoscalers

#### 参数

- **namespace** （**路径参数**）: string，必填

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

- **ignoreStoreReadErrorWithClusterBreakingPotential**（**查询参数**）: boolean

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

- **sendInitialEvents** （**查询参数**）： boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** （**查询参数**）: integer

  <a href="">timeoutSeconds</a>

#### 响应

200 (<a href="">Status</a>): OK

401: Unauthorized
