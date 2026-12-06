> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/config-and-storage-resources/storage-class-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: storage.k8s.io/v1`

`import "k8s.io/api/storage/v1"`

## StorageClass {#StorageClass}

StorageClass 为可以动态制备 PersistentVolume 的存储类描述参数。

StorageClass 是不受名字空间作用域限制的；按照 etcd 设定的存储类的名称位于 `ObjectMeta.Name` 中。

<hr>

- **apiVersion**: storage.k8s.io/v1

- **kind**: StorageClass

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **provisioner** (string)，必需

  `provisioner` 表示制备器的类别。

- **allowVolumeExpansion** (boolean)

  `allowVolumeExpansion` 显示存储类是否允许卷扩充。

- **allowedTopologies** ([]TopologySelectorTerm)

  **原子性：将在合并期间被替换**

  `allowedTopologies` 限制可以动态制备卷的节点拓扑。每个卷插件定义其自己支持的拓扑规约。
  空的 TopologySelectorTerm 列表意味着没有拓扑限制。
  只有启用 VolumeScheduling 功能特性的服务器才能使用此字段。

  <a name="TopologySelectorTerm"></a>
  **拓扑选择器条件表示标签查询的结果。
  一个 `null` 或空的拓扑选择器条件不会匹配任何对象。各个条件的要求按逻辑与的关系来计算。
  此选择器作为 `NodeSelectorTerm` 所提供功能的子集。这是一个 Alpha 特性，将来可能会变更。**

  - **allowedTopologies.matchLabelExpressions** ([]TopologySelectorLabelRequirement)

    **原子性：将在合并期间被替换**

    按标签设置的拓扑选择器要求的列表。

    <a name="TopologySelectorLabelRequirement"></a>
    **拓扑选择器要求是与给定标签匹配的一个选择器。这是一个 Alpha 特性，将来可能会变更。**

    - **allowedTopologies.matchLabelExpressions.key** (string)，必需

      选择器所针对的标签键。

    - **allowedTopologies.matchLabelExpressions.values** ([]string)，必需

      **原子性：将在合并期间被替换**

      字符串值的数组。一个值必须与要选择的标签匹配。values 中的每个条目按逻辑或的关系来计算。

- **mountOptions** ([]string)

  **原子性：将在合并期间被替换**

  `mountOptions` 控制此存储类动态制备的 PersistentVolume 的挂载配置，例如 ["ro", "soft"]。
  针对此字段无合法性检查 —— 如果有一个选项无效，则这些 PV 的挂载将失败。

- **parameters** (map[string]string)

  `parameters` 包含应创建此存储类卷的制备器的参数。

- **reclaimPolicy** (string)

  `reclaimPolicy` 控制此存储类动态制备的 PersistentVolume 的 `reclaimPolicy`。默认为 `Delete`。

  可能的枚举值：

  - `"Delete"` 表示当卷被从其申领中释放时，将被从 Kubernetes 中删除。卷插件必须支持删除。
  - `"Recycle"` 表示当卷被从其申领中释放时，将被回收回到未绑定的持久卷池中。卷插件必须支持回收。
  - `"Retain"` 表示卷将在其当前阶段（已释放）中保留，以供管理员手动回收。默认策略是 `"Retain"`。

- **volumeBindingMode** (string)

  `volumeBindingMode` 指示应该如何制备和绑定 PersistentVolumeClaim。
  未设置时，将使用 VolumeBindingImmediate。
  只有启用 VolumeScheduling 功能特性的服务器才能使用此字段。

  可能的枚举值：
  - `"Immediate"` 表示应立即制备并绑定持久卷申领。这是默认模式。
  - `"WaitForFirstConsumer"` 表示直到引用了持久卷申领的第一个 Pod 被创建之前，
    不应制备或绑定持久卷申领。卷的制备和绑定将在 Pod 调度期间发生。

## StorageClassList {#StorageClassList}

StorageClassList 是存储类的集合。

<hr>

- **apiVersion**: storage.k8s.io/v1

- **kind**: StorageClassList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **items** ([]<a href="">StorageClass</a>)，必需

  `items` 是 StorageClass 的列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 StorageClass

#### HTTP 请求

GET /apis/storage.k8s.io/v1/storageclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  StorageClass 的名称。

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">StorageClass</a>): OK

401: Unauthorized

### `list` 列举或观测类别为 StorageClass 的对象

#### HTTP 请求

GET /apis/storage.k8s.io/v1/storageclasses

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

200 (<a href="">StorageClassList</a>): OK

401: Unauthorized

### `create` 创建 StorageClass

#### HTTP 请求

POST /apis/storage.k8s.io/v1/storageclasses

#### 参数

- **body**: <a href="">StorageClass</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">StorageClass</a>): OK

201 (<a href="">StorageClass</a>): Created

202 (<a href="">StorageClass</a>): Accepted

401: Unauthorized

### `update` 替换指定的 StorageClass

#### HTTP 请求

PUT /apis/storage.k8s.io/v1/storageclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  StorageClass 的名称。

- **body**: <a href="">StorageClass</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">StorageClass</a>): OK

201 (<a href="">StorageClass</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 StorageClass

#### HTTP 请求

PATCH /apis/storage.k8s.io/v1/storageclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  StorageClass 的名称。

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

200 (<a href="">StorageClass</a>): OK

201 (<a href="">StorageClass</a>): Created

401: Unauthorized

### `delete` 删除 StorageClass

#### HTTP 请求

DELETE /apis/storage.k8s.io/v1/storageclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  StorageClass 的名称。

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

200 (<a href="">StorageClass</a>): OK

202 (<a href="">StorageClass</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 StorageClass 的集合

#### HTTP 请求

DELETE /apis/storage.k8s.io/v1/storageclasses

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
