> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/service-resources/endpoints-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## Endpoints {#Endpoints}

Endpoints 是实现实际 Service 的端点的集合。举例：

 ```
 Name: "mysvc",
 Subsets: [
   {
     Addresses: [{"ip": "10.10.1.1"}, {"ip": "10.10.2.2"}],
     Ports: [{"name": "a", "port": 8675}, {"name": "b", "port": 309}]
   },
   {
     Addresses: [{"ip": "10.10.3.3"}],
     Ports: [{"name": "a", "port": 93}, {"name": "b", "port": 76}]
   },
]
```

<hr>

Endpoints 是遗留 API，不包含所有 Service 特性的信息。使用 `discoveryv1.EndpointSlice`
获取关于 Service 端点的完整信息。

已弃用：此 API 在 v1.33+ 中已被弃用。请使用 `discoveryv1.EndpointSlice`。

- **apiVersion**: v1

- **kind**: Endpoints

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **subsets** ([]EndpointSubset)

  **原子性：将在合并期间被替换**

  所有端点的集合是所有 `subsets` 的并集。不同地址会根据其 IP 地址被放入不同子集。
  对于具有多个端口的单个地址，如果其中一些端口已就绪，而另一些端口未就绪（因为它们来自不同的容器），
  将导致地址显示在不同端口的不同子集中。
  任何地址都不可以同时出现在 `addresses` 和 `notReadyAddress` 中的相同子集内。

  <a name="EndpointSubset"></a>
  **EndpointSubset 是一组具有公共端口集的地址。扩展的端点集是 `addresses` 和 `ports`
  的笛卡尔乘积。例如假设：**

    ```
    {
      Addresses: [{"ip": "10.10.1.1"}, {"ip": "10.10.2.2"}],
      Ports:     [{"name": "a", "port": 8675}, {"name": "b", "port": 309}]
    }
    ```

  则最终的端点集可以看作：

    ```
    a: [ 10.10.1.1:8675, 10.10.2.2:8675 ],
    b: [ 10.10.1.1:309, 10.10.2.2:309 ]
    ```

  已弃用：此 API 在 v1.33+ 中已被弃用。

  - **subsets.addresses** ([]EndpointAddress)

    **原子性：将在合并期间被替换**

    提供标记为就绪的相关端口的 IP 地址。
    这些端点应该被认为是负载均衡器和客户端可以安全使用的。

    <a name="EndpointAddress"></a>
    **EndpointAddress 是描述单个 IP 地址的元组。已弃用：此 API 在 v1.33+ 中已被弃用。**

    - **subsets.addresses.ip** (string)，必需

      端点的 IP。不可以是本地回路（`127.0.0.0/8` 或 `::1`）、
      链路本地（`169.254.0.0/16` 或 `fe80::/10`）或链路本地多播（`224.0.0.0/24`
      或 `ff02::/16`））地址。

    - **subsets.addresses.hostname** (string)

      端点主机名称。

    - **subsets.addresses.nodeName** (string)

      可选：承载此端点的节点。此字段可用于确定一个节点的本地端点。

    - **subsets.addresses.targetRef** (<a href="">ObjectReference</a>)

      对提供端点的对象的引用。

  - **subsets.notReadyAddresses** ([]EndpointAddress)

    **原子性：将在合并期间被替换**

    提供相关端口但由于尚未完成启动、最近未通过就绪态检查或最近未通过活跃性检查而被标记为当前未就绪的 IP 地址。
    <a name="EndpointAddress"></a>
    **EndpointAddress 是描述单个 IP 地址的元组。已弃用：此 API 在 v1.33+ 中已被弃用。**

    - **subsets.notReadyAddresses.ip** (string)，必需

      端点的 IP。不可以是本地环路（`127.0.0.0/8` 或 `::1`）、
      链路本地（`169.254.0.0/16` 或 `fe80::/10`）或链路本地多播（`224.0.0.0/24`
      或 `ff02::/16`）地址。

    - **subsets.notReadyAddresses.hostname** (string)

      端点主机名称。

    - **subsets.notReadyAddresses.nodeName** (string)

      可选：承载此端点的节点。此字段可用于确定节点的本地端点。

    - **subsets.notReadyAddresses.targetRef** (<a href="">ObjectReference</a>)

      对提供端点的对象的引用。

  - **subsets.ports** ([]EndpointPort)

    **原子性：将在合并期间被替换**

    相关 IP 地址上可用的端口号。

    <a name="EndpointPort"></a>
    **EndpointPort 是描述单个端口的元组。已弃用：此 API 在 v1.33+ 中已被弃用。**

    - **subsets.ports.port** (int32)，必需

      端点的端口号。

    - **subsets.ports.protocol** (string)

      此端口的 IP 协议。必须是 UDP、TCP 或 SCTP。默认值为 TCP。

      可能的枚举值：
        - `"SCTP"` 是 SCTP 协议
        - `"TCP"` 是 TCP 协议
        - `"UDP"` 是 UDP 协议

    - **subsets.ports.name** (string)

      端口的名称。此字段必须与相应 ServicePort 中的 `name` 字段匹配。必须是 DNS_LABEL。
      仅当定义了一个端口时才可选。

    - **subsets.ports.appProtocol** (string)

      端口的应用程序协议。这被用作实现的提示，为他们理解的协议提供更丰富的行为。
      此字段遵循标准的 Kubernetes 标签语法。有效值为：

      * 未加前缀的名称保留给 IANA 标准服务名称（遵循 RFC-6335 和 https://www.iana.org/assignments/service-names)。

      * Kubernetes 定义的前缀名称
        * 'kubernetes.io/h2c' - HTTP/2 明文，如 https://www.rfc-editor.org/rfc/rfc7540 中所述
        * HTTP/2 通过明文预先了解知识，如 https://www.rfc-editor.org/rfc/rfc9113.html#name-starting-http-2-with-prior- 中所述
        * 'kubernetes.io/ws'  - WebSocket 明文，如 https://www.rfc-editor.org/rfc/rfc6455 中所述
        * 'kubernetes.io/wss' - WebSocket TLS 传输方式，如 https://www.rfc-editor.org/rfc/rfc6455 中所述

      * 其他协议应使用实现定义的前缀名称，如 `mycompany.com/my-custom-protocol`。

## EndpointsList {#EndpointsList}

EndpointsList 是端点列表。已弃用：此 API 在 v1.33+ 中已被弃用。

<hr>

- **apiVersion**: v1

- **kind**: EndpointsList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds

- **items** ([]<a href="">Endpoints</a>)，必需

  端点列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 Endpoints

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/endpoints/{name}

#### 参数

- **name** (**路径参数**)：string，必需

  Endpoints 的名称。

- **namespace** (**路径参数**)：string，必需

  <a href="">namespace</a>

- **pretty** (**查询参数**)：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Endpoints</a>): OK

401: Unauthorized

### `list` 列出或监测 Endpoints 类型的对象

#### HTTP 请求

GET /api/v1/namespaces/{namespace}/endpoints

#### 参数

- **namespace** (**路径参数**)：string，必需

  <a href="">namespace</a>

- **allowWatchBookmarks** (**查询参数**)：boolean

  <a href="">allowWatchBookmarks</a>

- **continue** (**查询参数**)：string

  <a href="">continue</a>

- **fieldSelector** (**查询参数**)：string

  <a href="">fieldSelector</a>

- **labelSelector** (**查询参数**)：string

  <a href="">labelSelector</a>

- **limit** (**查询参数**)：integer

  <a href="">limit</a>

- **pretty** (**查询参数**)：string

  <a href="">pretty</a>

- **resourceVersion** (**查询参数**)：string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** (**查询参数**)：string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** (**查询参数**): boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** (**查询参数**)：integer

  <a href="">timeoutSeconds</a>

- **watch** (**查询参数**)：boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">EndpointsList</a>): OK

401: Unauthorized

### `list` 列出或监测 Endpoints 类型的对象

#### HTTP 请求

GET /api/v1/endpoints

GET /api/v1/endpoints

#### 参数

- **allowWatchBookmarks** (**查询参数**)：boolean

  <a href="">allowWatchBookmarks</a>

- **continue** (**查询参数**)：string

  <a href="">continue</a>

- **fieldSelector** (**查询参数**)：string

  <a href="">fieldSelector</a>

- **labelSelector** (**查询参数**)：string

  <a href="">labelSelector</a>

- **limit** (**查询参数**)：integer

  <a href="">limit</a>

- **pretty** (**查询参数**)：string

  <a href="">pretty</a>

- **resourceVersion** (**查询参数**)：string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** (**查询参数**)：string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** (**查询参数**): boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** (**查询参数**)：integer

  <a href="">timeoutSeconds</a>

- **watch** (**查询参数**)：boolean

  <a href="">watch</a>

#### 响应

200 (<a href="">EndpointsList</a>): OK

401: Unauthorized

### `create` 创建 Endpoints

#### HTTP 请求

POST /api/v1/namespaces/{namespace}/endpoints

#### 参数

- **namespace** (**路径参数**)：string，必需

  <a href="">namespace</a>

- **body**: <a href="">Endpoints</a>，必需

- **dryRun** (**查询参数**)：string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**)：string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**)：string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**)：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Endpoints</a>): OK

201 (<a href="">Endpoints</a>): Created

202 (<a href="">Endpoints</a>): Accepted

401: Unauthorized

### `update` 替换指定的 Endpoints

#### HTTP 请求

PUT /api/v1/namespaces/{namespace}/endpoints/{name}

#### 参数

- **name** (**路径参数**)：string，必需

  Endpoints 名称。

- **namespace** (**路径参数**)：string，必需

  <a href="">namespace</a>

- **body**: <a href="">Endpoints</a>, required

- **dryRun** (**查询参数**)：string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**)：string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**)：string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**)：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Endpoints</a>): OK

201 (<a href="">Endpoints</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 Endpoints

#### HTTP 请求

PATCH /api/v1/namespaces/{namespace}/endpoints/{name}

#### 参数

- **name** (**路径参数**)：string，必需

  Endpoints 名称。

- **namespace** (**路径参数**)：string，必需

  <a href="">namespace</a>

- **body**: <a href="">Patch</a>，必需

- **dryRun** (**查询参数**)：string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**)：string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**)：string

  <a href="">fieldValidation</a>

- **force** (**查询参数**)：boolean

  <a href="">force</a>

- **pretty** (**查询参数**)：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Endpoints</a>): OK

201 (<a href="">Endpoints</a>): Created

401: Unauthorized

### `delete` 删除 Endpoints

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/endpoints/{name}

#### 参数

- **name** (**路径参数**)：string，必需

  Endpoints 名称。

- **namespace** (**路径参数**)：string，必需

  <a href="">namespace</a>

- **body**: <a href="">DeleteOptions</a>

- **dryRun** (**查询参数**)：string

  <a href="">dryRun</a>

- **gracePeriodSeconds** (**查询参数**)：integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential**（**查询参数**）：boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **pretty** (**查询参数**)：string

  <a href="">pretty</a>

- **propagationPolicy** (**查询参数**)：string

  <a href="">propagationPolicy</a>

#### 响应

200 (<a href="">Status</a>): OK

202 (<a href="">Status</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 Endpoints 组

#### HTTP 请求

DELETE /api/v1/namespaces/{namespace}/endpoints

#### 参数

- **namespace** (**路径参数**)：string，必需

  <a href="">namespace</a>

- **body**: <a href="">DeleteOptions</a>

- **continue** (**查询参数**)：string

  <a href="">continue</a>

- **dryRun** (**查询参数**)：string

  <a href="">dryRun</a>

- **fieldSelector** (**查询参数**)：string

  <a href="">fieldSelector</a>

- **gracePeriodSeconds** (**查询参数**)：integer

  <a href="">gracePeriodSeconds</a>

- **ignoreStoreReadErrorWithClusterBreakingPotential**（**查询参数**）：boolean

  <a href="">ignoreStoreReadErrorWithClusterBreakingPotential</a>

- **labelSelector** (**查询参数**)：string

  <a href="">labelSelector</a>

- **limit** (**查询参数**)：integer

  <a href="">limit</a>

- **pretty** (**查询参数**)：string

  <a href="">pretty</a>

- **propagationPolicy** (**查询参数**)：string

  <a href="">propagationPolicy</a>

- **resourceVersion** (**查询参数**)：string

  <a href="">resourceVersion</a>

- **resourceVersionMatch** (**查询参数**)：string

  <a href="">resourceVersionMatch</a>

- **sendInitialEvents** (**查询参数**): boolean

  <a href="">sendInitialEvents</a>

- **shardSelector** (**查询参数**): string

  <a href="">shardSelector</a>

- **timeoutSeconds** (**查询参数**)：integer

  <a href="">timeoutSeconds</a>

#### 响应

200 (<a href="">Status</a>): OK

401: Unauthorized
