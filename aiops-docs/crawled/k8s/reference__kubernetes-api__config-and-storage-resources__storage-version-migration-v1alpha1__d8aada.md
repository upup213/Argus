> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/config-and-storage-resources/storage-version-migration-v1alpha1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: storagemigration.k8s.io/v1alpha1`

`import "k8s.io/api/storagemigration/v1alpha1"`

## StorageVersionMigration {#StorageVersionMigration}

StorageVersionMigration 表示存储的数据向最新存储版本的一次迁移。

<hr>

- **apiVersion**: storagemigration.k8s.io/v1alpha1

- **kind**: StorageVersionMigration

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">StorageVersionMigrationSpec</a>)

  迁移的规约。

- **status** (<a href="">StorageVersionMigrationStatus</a>)

  迁移的状态。

## StorageVersionMigrationSpec {#StorageVersionMigrationSpec}

存储版本迁移的规约。

<hr>

- **continueToken** (string)

  在 list 操作中用来获取下一批要迁移的对象时所用的令牌。
  当 `.status.conditions` 指示迁移处于 “Running” 状态时，用户可以使用此令牌检查迁移的进度。

- **resource** (GroupVersionResource)，必需

  正在被迁移的资源。迁移程序向提供资源的端点发送请求。不可变更。

  <a name="GroupVersionResource"></a>
  **组、版本和资源的名称。**

  - **resource.group** (string)

    组的名称。

  - **resource.resource** (string)

    资源的名称。

  - **resource.version** (string)

    版本的名称。

## StorageVersionMigrationStatus {#StorageVersionMigrationStatus}

存储版本迁移的状态。

<hr>

- **conditions** ([]MigrationCondition)

  **补丁策略：基于键 `type` 合并**

  **Map：合并时将保留 type 键的唯一值**

  迁移当前状态的最新可用观察结果。

  <a name="MigrationCondition"></a>
  **描述迁移在某一时间点的状态。**

  - **conditions.status** (string)，必需

    状况的状态，可选值为 True、False 或 Unknown。

  - **conditions.type** (string)，必需

    状况的类别。

  - **conditions.lastUpdateTime** (Time)

    上一次更新此状况的时间。

    <a name="Time"></a>
    **Time 是 time.Time 的包装器，支持正确编码为 YAML 和 JSON。为 time 包提供的许多工厂方法提供了包装器。**

  - **conditions.message** (string)

    一条人类可读的消息，指示关于转换的细节。

  - **conditions.reason** (string)

    上次状况转换的原因。

- **resourceVersion** (string)

  在执行迁移时，要与垃圾收集（GC）缓存进行比较的资源版本（ResourceVerion）。
  这是 kube-controller-manager 第一次观察到 StorageVersionMigration
  资源时所给定组、版本和资源的当前资源版本。

## StorageVersionMigrationList {#StorageVersionMigrationList}

StorageVersionMigrationList 是 StorageVersionMigration 对象的集合。

<hr>

- **apiVersion**: storagemigration.k8s.io/v1alpha1

- **kind**: StorageVersionMigrationList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **items** ([]<a href="">StorageVersionMigration</a>)，必需

  **补丁策略：基于键 `type` 合并**

  **Map：合并时将保留 type 键的唯一值**

  items 是 StorageVersionMigration 的列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 StorageVersionMigration

#### HTTP 请求

GET /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations/{name}

#### 参数

- **name** (**路径参数**): string，必需

  StorageVersionMigration 的名称。

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">StorageVersionMigration</a>): OK

401: Unauthorized

### `get` 读取指定 StorageVersionMigration 的状态

#### HTTP 请求

GET /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations/{name}/status

#### 参数

- **name** (**路径参数**): string，必需

  StorageVersionMigration 的名称。

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">StorageVersionMigration</a>): OK

401: Unauthorized

### `list` 列举或监视类别为 StorageVersionMigration 的对象

#### HTTP 请求

GET /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations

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

- **timeoutSeconds** (**查询参数**): integer

  <a href="">timeoutSeconds</a>

- **watch** (**查询参数**): boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">StorageVersionMigrationList</a>): OK

401: Unauthorized

### `create` 创建 StorageVersionMigration

#### HTTP 请求

POST /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations

#### 参数

- **body**: <a href="">StorageVersionMigration</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">StorageVersionMigration</a>): OK

201 (<a href="">StorageVersionMigration</a>): Created

202 (<a href="">StorageVersionMigration</a>): Accepted

401: Unauthorized

### `update` 替换指定的 StorageVersionMigration

#### HTTP 请求

PUT /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations/{name}

#### 参数

- **name** (**路径参数**): string，必需

  StorageVersionMigration 的名称。

- **body**: <a href="">StorageVersionMigration</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">StorageVersionMigration</a>): OK

201 (<a href="">StorageVersionMigration</a>): Created

401: Unauthorized

### `update` 替换指定 StorageVersionMigration 的状态

#### HTTP 请求

PUT /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations/{name}/status

#### 参数

- **name** (**路径参数**): string，必需

  StorageVersionMigration 的名称。

- **body**: <a href="">StorageVersionMigration</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">StorageVersionMigration</a>): OK

201 (<a href="">StorageVersionMigration</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 StorageVersionMigration

#### HTTP 请求

PATCH /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations/{name}

#### 参数

- **name** (**路径参数**): string，必需

  StorageVersionMigration 的名称。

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

200 (<a href="">StorageVersionMigration</a>): OK

201 (<a href="">StorageVersionMigration</a>): Created

401: Unauthorized

### `patch` 部分更新指定 StorageVersionMigration 的状态

#### HTTP 请求

PATCH /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations/{name}/status

#### 参数

- **name** (**路径参数**): string，必需

  StorageVersionMigration 的名称。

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

200 (<a href="">StorageVersionMigration</a>): OK

201 (<a href="">StorageVersionMigration</a>): Created

401: Unauthorized

### `delete` 删除 StorageVersionMigration

#### HTTP 请求

DELETE /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations/{name}

#### 参数

- **name** (**路径参数**): string，必需

  StorageVersionMigration 的名称。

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

### `deletecollection` 删除 StorageVersionMigration 的集合

#### HTTP 请求

DELETE /apis/storagemigration.k8s.io/v1alpha1/storageversionmigrations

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

- **timeoutSeconds** (**查询参数**): integer

  <a href="">timeoutSeconds</a>

#### 响应

200 (<a href="">Status</a>): OK

401: Unauthorized
