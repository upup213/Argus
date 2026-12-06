> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/workload-resources/binding-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## Binding {#Binding}

Binding 将一个对象与另一个对象绑定在一起；例如，调度程序将一个 Pod 绑定到一个节点。

<hr>

- **apiVersion**: v1

- **kind**: Binding

- **metadata** (<a href="">ObjectMeta</a>)

  标准的对象元数据。更多信息：
  https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#metadata

- **target** (<a href="">ObjectReference</a>), required

  想要绑定到标准对象的目标对象。

## 操作 {#Operations}

<hr>

### `create` 创建 Binding

POST /api/v1/namespaces/{namespace}/bindings

#### 参数

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">Binding</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Binding</a>): OK

201 (<a href="">Binding</a>): Created

202 (<a href="">Binding</a>): Accepted

401: Unauthorized

### `create` 创建 Pod 的 binding

POST /api/v1/namespaces/{namespace}/pods/{name}/binding

#### 参数

- **name** (**路径参数**): string，必需

  CronJob 的名称

- **namespace** (**路径参数**): string，必需

  <a href="">namespace</a>

- **body**: <a href="">Binding</a>，必需

- **dryRun** (**查询参数**): string

  <a href="">dryRun</a>

- **fieldManager** (**查询参数**): string

  <a href="">fieldManager</a>

- **fieldValidation** (**查询参数**): string

  <a href="">fieldValidation</a>

- **pretty** (**查询参数**): string

  <a href="">pretty</a>

#### 响应

200 (<a href="">Binding</a>): OK

201 (<a href="">Binding</a>): Created

202 (<a href="">Binding</a>): Accepted

401: Unauthorized
