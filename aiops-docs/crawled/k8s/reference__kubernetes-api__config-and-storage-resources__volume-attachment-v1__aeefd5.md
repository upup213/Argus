> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/config-and-storage-resources/volume-attachment-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: storage.k8s.io/v1`

`import "k8s.io/api/storage/v1"`

## VolumeAttachment {#VolumeAttachment}

VolumeAttachment 抓取将指定卷挂接到指定节点或从指定节点解除挂接指定卷的意图。

VolumeAttachment 对象未划分命名空间。

<hr>

- **apiVersion**: storage.k8s.io/v1

- **kind**: VolumeAttachment

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">VolumeAttachmentSpec</a>)，必需

  `spec` 表示期望的挂接/解除挂接卷行为的规约。由 Kubernetes 系统填充。

- **status** (<a href="">VolumeAttachmentStatus</a>)

  `status` 表示 VolumeAttachment 请求的状态。由完成挂接或解除挂接操作的实体
 （即外部挂接器）进行填充。

## VolumeAttachmentSpec {#VolumeAttachmentSpec}

VolumeAttachmentSpec 是 VolumeAttachment 请求的规约。

<hr>

- **attacher** (string)，必需

  `attacher` 表示必须处理此请求的卷驱动的名称。这是由 GetPluginName() 返回的名称。

- **nodeName** (string)，必需

  `nodeName` 表示卷应挂接到的节点。

- **source** (VolumeAttachmentSource)，必需

  `source` 表示应挂接的卷。

  <a name="VolumeAttachmentSource"></a>
  **VolumeAttachmentSource 表示应挂接的卷。现在只能通过外部挂接器挂接 PersistentVolume，
  将来我们可能还允许 Pod 中的内联卷。只能设置一个成员。**

  - **source.inlineVolumeSpec** (<a href="">PersistentVolumeSpec</a>)

    `inlineVolumeSpec` 包含挂接由 Pod 的内联 VolumeSource 定义的持久卷时所有必需的信息。
    仅为 CSIMigation 特性填充此字段。
    它包含从 Pod 的内联 VolumeSource 转换为 PersistentVolumeSpec 的字段。
    此字段处于 Beta 阶段，且只有启用 CSIMigration 特性的服务器才能使用此字段。

  - **source.persistentVolumeName** (string)

    `persistentVolumeName` 是要挂接的持久卷的名称。

## VolumeAttachmentStatus {#VolumeAttachmentStatus}

VolumeAttachmentStatus 是 VolumeAttachment 请求的状态。

<hr>

- **attached** (boolean)，必需

  `attached` 表示卷被成功挂接。此字段只能由完成挂接操作的实体（例如外部挂接器）进行设置。

- **attachError** (VolumeError)

  `attachError` 表示挂接操作期间遇到的最后一个错误，如果有。
  此字段只能由完成挂接操作的实体（例如外部挂接器）进行设置。

  <a name="VolumeError"></a>
  **VolumeError 抓取卷操作期间遇到的一个错误。**

  - **attachError.errorCode** (int32)

    `errorCode` 是一个 gRPC 错误码，代表在 Attach 或 Detach 操作期间遇到的错误。

    此字段要求启用了 MutableCSINodeAllocatableCount 特性门控才能设置。

  - **attachError.message** (string)

    `message` 表示挂接或解除挂接操作期间遇到的错误。
    此字符串可以放入日志，因此它不应包含敏感信息。

  - **attachError.time** (Time)

    遇到错误的时间。

    <a name="Time"></a>
    **time 是 time.Time 的包装类，支持正确地序列化为 YAML 和 JSON。
    为 time 包提供的许多工厂方法提供了包装类。**

- **attachmentMetadata** (map[string]string)

  成功挂接时，`attachmentMetadata` 字段将由挂接操作返回的任何信息进行填充，
  这些信息必须传递到后续的 WaitForAttach 或 Mount 调用中。
  此字段只能由完成挂接操作的实体（例如外部挂接器）进行设置。

- **detachError** (VolumeError)

  `detachError` 表示解除挂接操作期间遇到的最后一个错误，如果有。
  此字段只能由完成解除挂接操作的实体（例如外部挂接器）进行设置。

  <a name="VolumeError"></a>
  **VolumeError 抓取卷操作期间遇到的一个错误。**

  - **attachError.errorCode** (int32)

    `errorCode` 是一个 gRPC 错误码，代表在 Attach 或 Detach 操作期间遇到的错误。

    此字段要求启用了 MutableCSINodeAllocatableCount 特性门控才能设置。

  - **detachError.message** (string)

    `message` 表示挂接或解除挂接操作期间遇到的错误。
    此字符串可以放入日志，因此它不应包含敏感信息。

  - **detachError.time** (Time)

    time 表示遇到错误的时间。

    <a name="Time"></a>
    **time 是 time.Time 的包装类，支持正确地序列化为 YAML 和 JSON。
    为 time 包提供的许多工厂方法提供了包装类。**

## VolumeAttachmentList {#VolumeAttachmentList}

VolumeAttachmentList 是 VolumeAttachment 对象的集合。

<hr>

- **apiVersion**: storage.k8s.io/v1

- **kind**: VolumeAttachmentList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **items** ([]<a href="">VolumeAttachment</a>)，必需

  `items` 是 VolumeAttachment 的列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 VolumeAttachment

#### HTTP 请求

GET /apis/storage.k8s.io/v1/volumeattachments/{name}

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttachment 的名称。

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">VolumeAttachment</a>): OK

401: Unauthorized

### `get` 读取指定的 VolumeAttachment 的状态

#### HTTP 请求

GET /apis/storage.k8s.io/v1/volumeattachments/{name}/status

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttachment 的名称。

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">VolumeAttachment</a>): OK

401: Unauthorized

### `list` 列举或观测类别为 VolumeAttachment 的对象

#### HTTP 请求

GET /apis/storage.k8s.io/v1/volumeattachments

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

200 (<a href="">VolumeAttachmentList</a>): OK

401: Unauthorized

### `create` 创建 VolumeAttachment

#### HTTP 请求

POST /apis/storage.k8s.io/v1/volumeattachments

#### 参数

- **body**: <a href="">VolumeAttachment</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">VolumeAttachment</a>): OK

201 (<a href="">VolumeAttachment</a>): Created

202 (<a href="">VolumeAttachment</a>): Accepted

401: Unauthorized

### `update` 替换指定的 VolumeAttachment

#### HTTP 请求

PUT /apis/storage.k8s.io/v1/volumeattachments/{name}

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttachment 的名称。

- **body**: <a href="">VolumeAttachment</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">VolumeAttachment</a>): OK

201 (<a href="">VolumeAttachment</a>): Created

401: Unauthorized

### `update` 替换指定的 VolumeAttachment 的状态

#### HTTP 请求

PUT /apis/storage.k8s.io/v1/volumeattachments/{name}/status

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttachment 的名称。

- **body**: <a href="">VolumeAttachment</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">VolumeAttachment</a>): OK

201 (<a href="">VolumeAttachment</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 VolumeAttachment

#### HTTP 请求

PATCH /apis/storage.k8s.io/v1/volumeattachments/{name}

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttachment 的名称。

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

200 (<a href="">VolumeAttachment</a>): OK

201 (<a href="">VolumeAttachment</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 VolumeAttachment 的状态

#### HTTP 请求

PATCH /apis/storage.k8s.io/v1/volumeattachments/{name}/status

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttachment 的名称。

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

200 (<a href="">VolumeAttachment</a>): OK

201 (<a href="">VolumeAttachment</a>): Created

401: Unauthorized

### `delete` 删除 VolumeAttachment

#### HTTP 请求

DELETE /apis/storage.k8s.io/v1/volumeattachments/{name}

#### 参数

- **name** (**路径参数**): string，必需

  VolumeAttachment 的名称。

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

200 (<a href="">VolumeAttachment</a>): OK

202 (<a href="">VolumeAttachment</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 VolumeAttachment 的集合

#### HTTP 请求

DELETE /apis/storage.k8s.io/v1/volumeattachments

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
