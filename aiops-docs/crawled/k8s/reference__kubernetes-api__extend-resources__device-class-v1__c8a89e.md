> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/extend-resources/device-class-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: resource.k8s.io/v1`

`import "k8s.io/api/resource/v1"`

## DeviceClass {#DeviceClass}

DeviceClass 是由供应商或管理员提供的资源，包含设备配置和选择算符。
它可以在申领的设备请求中被引用，以应用预设值。作用域为集群范围。

<hr>

- **apiVersion**: resource.k8s.io/v1

- **kind**: DeviceClass

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。

- **spec** (<a href="">DeviceClassSpec</a>)，必需

  `spec` 定义可被分配的资源以及如何配置这类资源。

  此字段是可变更的。消费者必须准备好应对随时会变更的类，变更的原因可能是被更新或被替换。
  申领分配是基于分配之时类中所设置的内容而确定的。

  变更 `spec` 会让 `metadata.generation` 编号自动递增。

## DeviceClassSpec {#DeviceClassSpec}

DeviceClassSpec 在 DeviceClass 中用于定义可被分配的资源以及如何配置这类资源。

<hr>

- **config** ([]DeviceClassConfiguration)

  **原子：将在合并期间被替换**

  `config` 定义适用于通过此类申领的每个设备的配置参数。
  某些类可能会由多个驱动所满足，因此供应商配置的每个实例仅适用于一个驱动。

  这些配置参数被传递给驱动，但在分配申领时不考虑这些配置参数。

  <a name="DeviceClassConfiguration"></a>
  **DeviceClassConfiguration 在 DeviceClass 中使用。**

  - **config.opaque** (OpaqueDeviceConfiguration)

    `opaque` 提供特定于驱动的配置参数。

    <a name="OpaqueDeviceConfiguration"></a>
    **OpaqueDeviceConfiguration 以驱动供应商所定义的格式提供驱动的配置参数。**

    - **config.opaque.driver** (string)，必需

      `driver` 用于确定需要将这些配置参数传递给哪个 kubelet 插件。

      驱动开发者所提供的准入策略可以使用此字段来决定是否需要校验这些参数。

      必须是一个 DNS 子域，并且应以驱动供应商拥有的 DNS 域结尾。
      应当只使用小写字母。

    - **config.opaque.parameters** (RawExtension)，必需

      `parameters` 可以包含任意数据。处理校验和版本控制是驱动开发者的责任。
      通常这包括自我标识和版本信息（对 Kubernetes 而言即 "kind" + "apiVersion"），并在不同版本之间进行转换。

      原始数据的长度必须小于或等于 10 Ki。

      <a name="RawExtension"></a>
      **RawExtension 用于以外部版本来保存扩展数据。**

      要使用它，请在外部、版本化的结构中生成一个字段，以 RawExtension 作为其类型，在内部结构中以 Object 作为其类型。
      你还需要注册你的各个插件类型。

      // 内部包：

          ```go
          type MyAPIObject struct {
            runtime.TypeMeta `json:",inline"`
            MyPlugin runtime.Object `json:"myPlugin"`
          }

          type PluginA struct {
            AOption string `json:"aOption"`
          }
          ```

      // 外部包：

          ```go
          type MyAPIObject struct {
            runtime.TypeMeta `json:",inline"`
            MyPlugin runtime.RawExtension `json:"myPlugin"`
          }

          type PluginA struct {
            AOption string `json:"aOption"`
          }
          ```

      // 在网络上，JSON 看起来像这样：

          ```json
          {
            "kind": "MyAPIObject",
            "apiVersion": "v1",
            "myPlugin": {
              "kind": "PluginA",
              "aOption": "foo",
            },
          }
          ```

      那么会发生什么？解码首先使用 JSON 或 YAML 将序列化数据解组到你的外部 MyAPIObject 中。
      这会导致原始 JSON 被存储下来，但不会被解包。下一步是复制（使用 `pkg/conversion`）到内部结构中。
      `runtime` 包的 `DefaultScheme` 安装了转换函数，它将解析存储在 RawExtension 中的 JSON，
      将其转换为正确的对象类型，并将其存储在 Object 中。
      （TODO：如果对象是未知类型，将创建并存储一个 `runtime.Unknown` 对象。）

- **extendedResourceName** (string)

  `extendedResourceName` 是此类设备的扩展资源名称。
  此类中的设备可用于满足 Pod 的扩展资源请求。其格式与 Pod 扩展资源的名称相同。
  在一个集群中，它应当是唯一的。如果两个设备类具有相同的名称，则后创建的设备类将用于满足 Pod 的扩展资源请求。
  如果两个类被同时创建，则选择名称按字母排序后位于前面的类。

  这是 Beta 字段。

- **selectors** ([]DeviceSelector)

  **原子：将在合并期间被替换**

  通过此类所申领的设备必须满足这里的每个选择算符。

  <a name="DeviceSelector"></a>
  **DeviceSelector 中必须设置且仅设置一个字段。**

  - **selectors.cel** (CELDeviceSelector)

    `cel` 包含用于选择设备的 CEL 表达式。

    <a name="CELDeviceSelector"></a>
    **CELDeviceSelector 包含用于选择设备的 CEL 表达式。**

    - **selectors.cel.expression** (string)，必需

      `expression` 是一个 CEL 表达式，用于评估单个设备。
      当被考虑的设备满足所需条件时，表达式的求值结果必须为 `true`；当不满足时，结果应为 `false`。
      任何其他结果都是错误，会导致设备分配中止。

      表达式的输入是一个名为 "device" 的对象，具有以下属性：

      - driver (string)：定义此设备的驱动的名称。
      - attributes (map[string]object)：设备的属性，按前缀分组
        （例如，`device.attributes["dra.example.com"]` 评估为一个对象，包含所有以 "dra.example.com" 为前缀的属性。）
      - capacity (map[string]object)：设备的容量，按前缀分组。
      - allowMultipleAllocations (bool)：设备的 allowMultipleAllocations 属性
        （在 v1.34+ 中随 DRAConsumableCapacity 特性启用）。

      示例：考虑一个驱动为 "dra.example.com" 的设备，它暴露两个名为
      "model" 和 "ext.example.com/family" 的属性，
      并且暴露一个名为 "modules" 的容量。此表达式的输入将具有以下字段：

      ```
      device.driver
      device.attributes["dra.example.com"].model
      device.attributes["ext.example.com"].family
      device.capacity["dra.example.com"].modules
      ```

      `device.driver` 字段可用于检查特定驱动，既可以作为高层次的前提条件（即你只想考虑来自此驱动的设备），
      也可以作为考虑来自不同驱动的设备的多子句表达式的一部分。

      `attribute` 中每个元素的值类型由设备定义，编写这些表达式的用户必须查阅其特定驱动的文档。
      `capacity` 中元素的值类型为 Quantity。

      如果在 `device.attributes` 或 `device.capacity` 中使用未知前缀进行查找，
      将返回一个空映射。对未知字段的任何引用将导致评估错误和分配中止。

      一个健壮的表达式应在引用属性之前检查其是否存在。

      为了方便使用，`cel.bind()` 函数被启用，此函数可用于简化访问同一域的多个属性的表达式。例如：

      ```
      cel.bind(dra, device.attributes["dra.example.com"], dra.someBool && dra.anotherBool)
      ```

      启用 DRAListTypeAttributes 特性门控后，`includes()` 辅助函数即可使用，
      并且适用于标量属性和列表类型属性。引入此特性是为了支持从标量属性到列表类型属性的平滑迁移，
      同时保持 CEL 表达式的简洁性。例如：

          `device.attributes["dra.example.com"].models.includes("some-model")`

      表达式的长度必须小于或等于 10 Ki。根据估计的逻辑步骤数，其评估成本也受到限制。

## DeviceClassList {#DeviceClassList}

DeviceClassList 是类的集合。

<hr>

- **apiVersion**: resource.k8s.io/v1

- **kind**: DeviceClassList

- **metadata** (<a href="">ListMeta</a>)

  标准的列表元数据。

- **items** ([]<a href="">DeviceClass</a>)，必需

  `items` 是资源类的列表。

## 操作 {#Operations}

<hr>

### `get` 读取指定的 DeviceClass

#### HTTP 请求

GET /apis/resource.k8s.io/v1/deviceclasses/{name}

#### 参数

- **name**（**路径参数**）：string，必需

  DeviceClass 的名称。

- **pretty**（**查询参数**）：string

  <a href="">pretty</a>

#### 响应

200 (<a href="">DeviceClass</a>): OK

401: Unauthorized

### `list` 列举或监视 DeviceClass 类别的对象

#### HTTP 请求

GET /apis/resource.k8s.io/v1/deviceclasses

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

200 (<a href="">DeviceClassList</a>): OK

401: Unauthorized

### `create` 创建 DeviceClass

#### HTTP 请求

POST /apis/resource.k8s.io/v1/deviceclasses

#### 参数

- **body**: <a href="">DeviceClass</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">DeviceClass</a>): OK

201 (<a href="">DeviceClass</a>): Created

202 (<a href="">DeviceClass</a>): Accepted

401: Unauthorized

### `update` 替换指定的 DeviceClass

#### HTTP 请求

PUT /apis/resource.k8s.io/v1/deviceclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  DeviceClass 的名称。

- **body**: <a href="">DeviceClass</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">DeviceClass</a>): OK

201 (<a href="">DeviceClass</a>): Created

401: Unauthorized

### `patch` 部分更新指定的 DeviceClass

#### HTTP 请求

PATCH /apis/resource.k8s.io/v1/deviceclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  DeviceClass 的名称。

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

200 (<a href="">DeviceClass</a>): OK

201 (<a href="">DeviceClass</a>): Created

401: Unauthorized

### `delete` 删除 DeviceClass

#### HTTP 请求

DELETE /apis/resource.k8s.io/v1/deviceclasses/{name}

#### 参数

- **name** (**路径参数**): string，必需

  DeviceClass 的名称。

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

200 (<a href="">DeviceClass</a>): OK

202 (<a href="">DeviceClass</a>): Accepted

401: Unauthorized

### `deletecollection` 删除 DeviceClass 的集合

#### HTTP 请求

DELETE /apis/resource.k8s.io/v1/deviceclasses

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
