> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/config-and-storage-resources/volume-attributes-class-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: storage.k8s.io/v1`

`import "k8s.io/api/storage/v1"`

## VolumeAttributesClass {#VolumeAttributesClass}

VolumeAttributesClass 表示由 CSI 驱动所定义的可变更卷属性的规约。
此类可以在动态制备 PersistentVolumeClaim 期间被指定，
并且可以在制备之后在 PersistentVolumeClaim 规约中更改。

<hr>

- **apiVersion**: storage.k8s.io/v1

- **kind**: VolumeAttributesClass

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **driverName** (string)，必需

  CSI 驱动的名称。此字段是不可变更的。

- **parameters** (map[string]string)

  `parameters` 保存由 CSI 驱动所定义的卷属性。这些值对 Kubernetes 是不透明的，被直接传递给 CSI 驱动。
  下层存储驱动支持更改现有卷的这些属性，但 `parameters` 字段本身是不可变更的。
  要触发一次卷更新，应该使用新的参数创建新的 VolumeAttributesClass，
  并且应更新 PersistentVolumeClaim，使之引用新的 VolumeAttributesClass。

  此字段是必需的，必须至少包含一个键/值对。键不能为空，参数最多 512 个，累计最大尺寸为 256K。
  如果 CSI 驱动拒绝无效参数，则目标 PersistentVolumeClaim 的状态中 `modifyVolumeStatus`
  字段将被设置为 `Infeasible`。

## VolumeAttributesClassList {#VolumeAttributesClassList}

VolumeAttributesClassList 是 VolumeAttributesClass 对象的集合。

<hr>

- **apiVersion**: storage.k8s.io/v1

- **kind**: VolumeAttributesClassList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **items** ([]<a href="">VolumeAttributesClass</a>)，必需

  `items` 是 VolumeAttributesClass 对象的列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 VolumeAttributesClass

#### HTTP 请求

GET /apis/storage.k8s.io/v1/volumeattributesclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttributesClass 的名称。

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">VolumeAttributesClass</a>): OK

401: Unauthorized

### `list` 列举或监视类别为 VolumeAttributesClass 的对象

#### HTTP 请求

GET /apis/storage.k8s.io/v1/volumeattributesclasses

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

200 (<a href="">VolumeAttributesClassList</a>): OK

401: Unauthorized

### `create` 创建 VolumeAttributesClass

#### HTTP 请求

POST /apis/storage.k8s.io/v1/volumeattributesclasses

#### 参数

- **body**: <a href="">VolumeAttributesClass</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">VolumeAttributesClass</a>): OK

201 (<a href="">VolumeAttributesClass</a>): Created

202 (<a href="">VolumeAttributesClass</a>): Accepted

401: Unauthorized

### `update` 替换指定的 VolumeAttributesClass

#### HTTP 请求

PUT /apis/storage.k8s.io/v1/volumeattributesclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttributesClass 的名称。

- **body**: <a href="">VolumeAttributesClass</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">VolumeAttributesClass</a>): OK

201 (<a href="">VolumeAttributesClass</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 VolumeAttributesClass

#### HTTP 请求

PATCH /apis/storage.k8s.io/v1/volumeattributesclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttributesClass 的名称。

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

200 (<a href="">VolumeAttributesClass</a>): OK

201 (<a href="">VolumeAttributesClass</a>): Created

401: Unauthorized

### `delete` 删除 VolumeAttributesClass

#### HTTP 请求

DELETE /apis/storage.k8s.io/v1/volumeattributesclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttributesClass 的名称。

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

200 (<a href="">VolumeAttributesClass</a>): OK

202 (<a href="">VolumeAttributesClass</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 VolumeAttributesClass 的集合

#### HTTP 请求

DELETE /apis/storage.k8s.io/v1/volumeattributesclasses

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
