> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/cluster-resources/ip-address-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: networking.k8s.io/v1`

`import "k8s.io/api/networking/v1"`

## IPAddress {#IPAddress}

IPAddress 表示单个 IP 族的单个 IP。此对象旨在供操作 IP 地址的 API 使用。
此对象由 Service 核心 API 用于分配 IP 地址。
IP 地址可以用不同的格式表示，为了保证 IP 地址的唯一性，此对象的名称是格式规范的 IP 地址。
IPv4 地址由点分隔的四个十进制数字组成，前导零可省略；IPv6 地址按照 RFC 5952 的定义来表示。
有效值：192.168.1.5、2001:db8::1 或 2001:db8:aaaa:bbbb:cccc:dddd:eeee:1。
无效值：10.01.2.3 或 2001:db8:0:0:0::1。

<hr>

- **apiVersion**: networking.k8s.io/v1

- **kind**: IPAddress

- **metadata** (<a href="">ObjectMeta</a>)，必需

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **spec** (<a href="">IPAddressSpec</a>)

  `spec` 是 IPAddress 的预期状态。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#spec-and-status

## IPAddressSpec {#IPAddressSpec}

IPAddressSpec 描述 IP 地址中的属性。

<hr>

- **parentRef** (ParentReference)，必需

  parentRef 引用挂接 IPAddress 的资源。IPAddress 必须引用一个父对象。

  <a name="ParentReference"></a>
  **ParentReference 描述指向父对象的引用。**

  - **parentRef.name** (string)，必需

    `name` 是被引用的对象的名称。

  - **parentRef.resource** (string)，必需

    `resource` 是被引用的对象的资源。

  - **parentRef.group** (string)

    `group` 是被引用的对象的组。

  - **parentRef.namespace** (string)

    `namespace` 是被引用的对象的名字空间。

## IPAddressList {#IPAddressList}

IPAddressList 包含 IPAddress 的列表。

<hr>

- **apiVersion**: networking.k8s.io/v1

- **kind**: IPAddressList

- **metadata** (<a href="">ListMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **items** ([]<a href="">IPAddress</a>)，必需

  `items` 是 IPAddresses 的列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 IPAddress

#### HTTP 请求

GET /apis/networking.k8s.io/v1/ipaddresses/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  IPAddress 的名称。

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">IPAddress</a>): OK

401: Unauthorized

### `list` 列举或监视类别为 IPAddress 的对象

#### HTTP 请求

GET /apis/networking.k8s.io/v1/ipaddresses

#### 参数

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

200 (<a href="">IPAddressList</a>): OK

401: Unauthorized

### `create` 创建 IPAddress

#### HTTP 请求

POST /apis/networking.k8s.io/v1/ipaddresses

#### 参数

- **body**: <a href="">IPAddress</a>，必需

- **dryRun**（**查询参数**）：string

  <a href="">dryRun</a>

- **fieldManager**（**查询参数**）：string

  <a href="">fieldManager</a>

- **fieldValidation**（**查询参数**）：string

  <a href="">fieldValidation</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">IPAddress</a>): OK

201 (<a href="">IPAddress</a>): Created

202 (<a href="">IPAddress</a>): Accepted

401: Unauthorized

### `update` 替换指定的 IPAddress

#### HTTP 请求

PUT /apis/networking.k8s.io/v1/ipaddresses/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  IPAddress 的名称。

- **body**: <a href="">IPAddress</a>，必需

- **dryRun**（**查询参数**）：string

  <a href="">dryRun</a>

- **fieldManager**（**查询参数**）：string

  <a href="">fieldManager</a>

- **fieldValidation**（**查询参数**）：string

  <a href="">fieldValidation</a>

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">IPAddress</a>): OK

201 (<a href="">IPAddress</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 IPAddress

#### HTTP 请求

PATCH /apis/networking.k8s.io/v1/ipaddresses/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  IPAddress 的名称。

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

200 (<a href="">IPAddress</a>): OK

201 (<a href="">IPAddress</a>): Created

401: Unauthorized

### `delete` 删除 IPAddress

#### HTTP 请求

DELETE /apis/networking.k8s.io/v1/ipaddresses/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  IPAddress 的名称。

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

### `deletecollection` 删除 IPAddress 的集合

#### HTTP 请求

DELETE /apis/networking.k8s.io/v1/ipaddresses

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

#### 响应

200 (<a href="">Status</a>): OK

401: Unauthorized
