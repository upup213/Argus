> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/concepts/policy/resource-quotas.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

当多个用户或团队共享具有固定节点数目的集群时，人们会担心有人使用超过其基于公平原则所分配到的资源量。

**资源配额**是帮助管理员解决这一问题的工具。

资源配额，由 ResourceQuota 对象定义，
提供了限制每个的资源总消耗的约束。
资源配额还可以限制在命名空间中可以创建的[对象数量](#quota-on-object-count)（按 API 类型计算），
以及该命名空间中存在的 API
对象可能消耗的的总量。

不同的资源争用，或者资源配额的更改不会影响已经创建的资源。

## Kubernetes ResourceQuota 的工作原理 {#how-kubernetes-resourcequotas-work}

ResourceQuota 的工作方式如下：

- 不同团队在不同的命名空间中工作。
  这种分离可以通过 [RBAC](/zh-cn/docs/reference/access-authn-authz/rbac/)
  或任何其他[鉴权](/zh-cn/docs/reference/access-authn-authz/authorization/)机制来强制执行。

- 集群管理员为每个命名空间创建至少一个 ResourceQuota。
  - 为了确保强制执行不被解除，集群管理员还应限制对删除或更新此 ResourceQuota 的访问；
    例如，通过定义一个[验证准入策略](/zh-cn/docs/reference/access-authn-authz/validating-admission-policy/)来实现这点。

- 当用户在命名空间下创建资源（如 Pod、Service 等）时，Kubernetes 的配额系统会跟踪集群的资源使用情况，
  以确保使用的资源用量不超过 ResourceQuota 中定义的硬性资源限额。

  你可以对 ResourceQuota 应用一个[范围](#quota-scopes)，以限制其适用的地方。

- 如果创建或更新资源违反了配额约束，控制平面将使用 HTTP 状态码
  `403 Forbidden` 拒绝该请求。错误信息包括解释将要违反的约束的说明。

- 如果在命名空间中为诸如 `cpu` 和 `memory`
  的启用了配额，
  用户在定义 Pod 时必须指定这些值的请求或限制；否则，配额系统可能会拒绝 Pod 创建。

  资源配额[演练](/zh-cn/docs/tasks/administer-cluster/manage-resources/quota-memory-cpu-namespace/)展示了一个如何避免此问题的示例。

你通常不会直接创建 Pod；例如，你更常创建一个[工作负载管理](/zh-cn/docs/concepts/workloads/controllers/)对象，
如 。
如果你创建了一个尝试使用超出可用资源的 Deployment（或其他工作负载管理对象），
其创建**会成功**，但 Deployment 可能无法使其管理的所有 Pod 都运行起来。
在这种情况下，你可以使用 `kubectl describe` 等命令检查 Deployment 的状态，
以查看发生了什么。

- 对于 `cpu` 和 `memory` 资源：ResourceQuota 强制该命名空间中的**每个**（新）Pod 为该资源设置限制。
  如果你在命名空间中为 `cpu` 和 `memory` 实施资源配额，
  你或其他客户端**必须**为你提交的每个新 Pod 指定该资源的 `requests` 或 `limits`。
  否则，控制平面可能会拒绝接纳该 Pod
- 对于其他资源：ResourceQuota 可以工作，并且会忽略命名空间中的 Pod，而无需为该资源设置限制或请求。
  这意味着，如果资源配额限制了此命名空间的临时存储，则可以创建没有限制/请求临时存储的新 Pod。

你可以使用 [LimitRange](/zh-cn/docs/concepts/policy/limit-range/) 自动设置对这些资源的默认请求。

ResourceQuota 对象的名称必须是合法的
[DNS 子域名](/zh-cn/docs/concepts/overview/working-with-objects/names#dns-subdomain-names)。

下面是使用命名空间和配额构建策略的示例：

- 在具有 32 GiB 内存和 16 核 CPU 资源的集群中，允许 A 团队使用 20 GiB 内存 和 10 核的 CPU 资源，
  允许 B 团队使用 10 GiB 内存和 4 核的 CPU 资源，并且预留 2 GiB 内存和 2 核的 CPU 资源供将来分配。
- 限制 "testing" 命名空间使用 1 核 CPU 资源和 1GiB 内存。允许 "production" 命名空间使用任意数量。

在集群容量小于各命名空间配额总和的情况下，可能存在资源竞争。资源竞争时，Kubernetes 系统会遵循先到先得的原则。

## 启用资源配额  {#enabling-resource-quota}

ResourceQuota 的支持在很多 Kubernetes 版本中是默认启用的。
当
的命令行标志 `--enable-admission-plugins=` 中包含 `ResourceQuota` 时，
资源配额会被启用。

当命名空间中存在一个 ResourceQuota 对象时，对于该命名空间而言，资源配额就是开启的。

## 资源配额的类型 {#types-of-resource-quota}

ResourceQuota 机制允许你执行不同类别的限制。本节说明你可以执行的限制类型。

### 基础设施资源的配额  {#compute-resource-quota}

用户可以对给定命名空间下的可被请求的[计算资源](/zh-cn/docs/concepts/configuration/manage-resources-containers/)总量进行限制。

配额机制所支持的资源类型：

| 资源名称 | 描述 |
| ------------- | ----------- |
| `limits.cpu` | 所有非终止状态的 Pod，其 CPU 限额总量不能超过该值。 |
| `limits.memory` | 所有非终止状态的 Pod，其内存限额总量不能超过该值。 |
| `requests.cpu` | 所有非终止状态的 Pod，其 CPU 需求总量不能超过该值。 |
| `requests.memory` | 所有非终止状态的 Pod，其内存需求总量不能超过该值。 |
| `hugepages-<size>` | 对于所有非终止状态的 Pod，针对指定尺寸的巨页请求总数不能超过此值。 |
| `cpu` | 与 `requests.cpu` 相同。 |
| `memory` | 与 `requests.memory` 相同。 |

### 扩展资源的配额  {#quota-for-extended-resources}

除上述资源外，在 Kubernetes 1.10 版本中，
还添加了对[扩展资源](/zh-cn/docs/concepts/configuration/manage-resources-containers/#extended-resources)的支持。

由于扩展资源不可超量分配，因此没有必要在配额中为同一扩展资源同时指定 `requests` 和 `limits`。
对于扩展资源而言，仅允许使用前缀为 `requests.` 的配额项。

以 GPU 拓展资源为例，如果资源名称为 `nvidia.com/gpu`，并且要将命名空间中请求的 GPU
资源总数限制为 4，则可以如下定义配额：

* `requests.nvidia.com/gpu: 4`

有关更多详细信息，请参阅[查看和设置配额](#viewing-and-setting-quotas)。

### DRA 资源申领的配额  {#quota-for-dra-resource-claims}

DRA（动态资源分配）资源申领可以按设备类（device class）请求 DRA 资源。
例如对于一个名为 `examplegpu` 的设备类，如果你希望将一个命名空间中所请求的 GPU 总数限制为 4 个，
你可以这样定义配额：

* `examplegpu.deviceclass.resource.k8s.io/devices: 4`

当启用[通过 DRA 进行扩展资源分配](/zh-cn/docs/concepts/scheduling-eviction/dynamic-resource-allocation/#extended-resource)时，
名为 `examplegpu` 的同一设备类可以通过扩展资源来请求，
其方式既可以是显式地（通过设备类的 `ExtendedResourceName` 字段，例如设置为 `example.com/gpu`），
此时你可以这样定义配额：

* `requests.example.com/gpu: 4`

也可以是隐式的，使用从设备类名 `examplegpu` 派生而来的扩展资源名，此时可以这样定义配额：

* `requests.deviceclass.resource.kubernetes.io/examplegpu: 4`

所有从资源申领或扩展资源中请求的设备都会被计入上述三种配额。
扩展资源配额（例如 `requests.example.com/gpu: 4`）也会计入由设备插件所提供的设备。

有关更多详细信息，请参阅[查看和设置配额](#viewing-and-setting-quotas)。

### 存储的配额  {#quota-for-storage}

你可以对给定命名空间下可以请求的[存储卷](/zh-cn/docs/concepts/storage/persistent-volumes/)总量进行限制。

此外，你还可以基于关联的 [StorageClass](/zh-cn/docs/concepts/storage/storage-classes/) 来限制存储资源的消耗。

| 资源名称 | 描述 |
| ------------- | ----------- |
| `requests.storage` | 所有 PVC，存储资源的需求总量不能超过该值。 |
| `persistentvolumeclaims` | 在该命名空间中所允许的 [PVC](/zh-cn/docs/concepts/storage/persistent-volumes/#persistentvolumeclaims) 总量。 |
| `<storage-class-name>.storageclass.storage.k8s.io/requests.storage` | 在所有与 `<storage-class-name>` 相关的持久卷申领中，存储请求的总和不能超过该值。 |
| `<storage-class-name>.storageclass.storage.k8s.io/persistentvolumeclaims` | 在与 storage-class-name 相关的所有持久卷申领中，命名空间中可以存在的[持久卷申领](/zh-cn/docs/concepts/storage/persistent-volumes/#persistentvolumeclaims)总数。 |

例如，如果你想要将 `gold` StorageClass 与 `bronze` StorageClass 分开进行存储配额配置，
则可以按如下方式定义配额：

* `gold.storageclass.storage.k8s.io/requests.storage: 500Gi`
* `bronze.storageclass.storage.k8s.io/requests.storage: 100Gi`

#### 本地临时存储的配额

| 资源名称 | 描述 |
| ------------- | ----------- |
| `requests.ephemeral-storage` | 在命名空间的所有 Pod 中，本地临时存储请求的总和不能超过此值。 |
| `limits.ephemeral-storage` | 在命名空间的所有 Pod 中，本地临时存储限制值的总和不能超过此值。 |
| `ephemeral-storage` | 与 `requests.ephemeral-storage` 相同。 |

如果所使用的是 CRI 容器运行时，容器日志会被计入临时存储配额，
这可能会导致存储配额耗尽的 Pod 被意外地驱逐出节点。

参考[日志架构](/zh-cn/docs/concepts/cluster-administration/logging/)了解详细信息。

### 对象数量的配额  {#quota-on-object-count}

你可以使用以下语法为 Kubernetes API
中**一种特定类型的总数**设置配额：

* `count/<resource>.<group>`：用于非核心 API 组的资源
* `count/<resource>`：用于核心 API 组的资源

例如，PodTemplate API 属于核心 API 组，因此如果你想限制某个命名空间中的
PodTemplate 对象的数量，你可以使用 `count/podtemplates`。

这类配额非常有助于防止控制平面存储资源耗尽。
例如，由于某台服务器上的 Secret 较大，你可能希望对其进行限制。
集群中 Secret 过多实际上可能导致服务器和控制器无法启动。
你也可以为 Job 设置配额，以防止出现配置不当的 CronJob。
某些 CronJob 如果在一个命名空间中创建了过多的 Job，可能会引发 DoS 攻击。

如果你以这种方式定义配额，它将应用于属于 API 服务器一部分的 Kubernetes API，以及 CustomResourceDefinition
支持的任何自定义资源。例如，要在 `example.com` API 组中创建 `widgets` 定制资源的配额，可以使用 `count/widgets.example.com`。
如果你使用[聚合 API](/zh-cn/docs/concepts/extend-kubernetes/api-extension/apiserver-aggregation/)
添加未定义为 CustomResourceDefinitions 的其他自定义 API，则核心 Kubernetes 控制平面不会对聚合 API 实施配额管理。
如果合适，扩展 API 服务器需要为自定义 API 提供配额管理。

##### 通用语法   {#resource-quota-object-count-generic}

以下是一些常见对象类别的示例，建议你为这些对象设置数量配额。每一项后面列出了相应的配置字符串：

* `count/pods`
* `count/persistentvolumeclaims`
* `count/services`
* `count/secrets`
* `count/configmaps`
* `count/deployments.apps`
* `count/replicasets.apps`
* `count/statefulsets.apps`
* `count/jobs.batch`
* `count/cronjobs.batch`

##### 特殊语法   {#resource-quota-object-count-specialized}

还有另一种语法只能设置相同类型的配额，只对某些 API 类别起作用。
支持以下类型：

| 资源名称 | 描述 |
| ------------------------------- | ------------------------------------------------- |
| `configmaps` | 在该命名空间中允许存在的 ConfigMap 总数上限。 |
| `persistentvolumeclaims` | 在该命名空间中允许存在的 [PVC](/zh-cn/docs/concepts/storage/persistent-volumes/#persistentvolumeclaims) 的总数上限。 |
| `pods` | 在该命名空间中允许存在的非终止状态的 Pod 总数上限。Pod 终止状态等价于 Pod 的 `.status.phase in (Failed, Succeeded)` 为真。 |
| `replicationcontrollers` | 在该命名空间中允许存在的 ReplicationController 总数上限。 |
| `resourcequotas` | 在该命名空间中允许存在的 ResourceQuota 总数上限。 |
| `services` | 在该命名空间中允许存在的 Service 总数上限。 |
| `services.loadbalancers` | 在该命名空间中允许存在的 LoadBalancer 类型的 Service 总数上限。 |
| `services.nodeports` | 在该命名空间中允许存在的 NodePort 或 LoadBalancer 类型的 Service 的 NodePort 总数上限。 |
| `secrets` | 在该命名空间中允许存在的 Secret 总数上限。 |

例如，`pods` 配额统计某个命名空间中所创建的、非终止状态的 `pods` 个数并确保其不超过某上限值。
用户可能希望在某命名空间中设置 `pods` 配额，以避免有用户创建很多小的 Pod，
从而耗尽集群所能提供的 Pod IP 地址。

你可以在[查看和设置配额](#viewing-and-setting-quotas)一节查看更多示例。

## 查看和设置配额   {#viewing-and-setting-quotas}

kubectl 支持创建、更新和查看配额：

```shell
kubectl create namespace myspace
```

```shell
cat <<EOF > compute-resources.yaml
apiVersion: v1
kind: ResourceQuota
metadata:
  name: compute-resources
spec:
  hard:
    requests.cpu: "1"
    requests.memory: "1Gi"
    limits.cpu: "2"
    limits.memory: "2Gi"
    requests.nvidia.com/gpu: 4
EOF
```

```shell
kubectl create -f ./compute-resources.yaml --namespace=myspace
```

```shell
cat <<EOF > object-counts.yaml
apiVersion: v1
kind: ResourceQuota
metadata:
  name: object-counts
spec:
  hard:
    configmaps: "10"
    persistentvolumeclaims: "4"
    pods: "4"
    replicationcontrollers: "20"
    secrets: "10"
    services: "10"
    services.loadbalancers: "2"
EOF
```

```shell
kubectl create -f ./object-counts.yaml --namespace=myspace
```

```shell
kubectl get quota --namespace=myspace
```

```none
NAME                    AGE
compute-resources       30s
object-counts           32s
```

```shell
kubectl describe quota compute-resources --namespace=myspace
```

```none
Name:                    compute-resources
Namespace:               myspace
Resource                 Used  Hard
--------                 ----  ----
limits.cpu               0     2
limits.memory            0     2Gi
requests.cpu             0     1
requests.memory          0     1Gi
requests.nvidia.com/gpu  0     4
```

```shell
kubectl describe quota object-counts --namespace=myspace
```

```none
Name:                   object-counts
Namespace:              myspace
Resource                Used    Hard
--------                ----    ----
configmaps              0       10
persistentvolumeclaims  0       4
pods                    0       4
replicationcontrollers  0       20
secrets                 1       10
services                0       10
services.loadbalancers  0       2
```

kubectl 还使用语法 `count/<resource>.<group>` 支持所有标准的、命名空间域的资源的对象计数配额：

```shell
kubectl create namespace myspace
```

```shell
kubectl create quota test --hard=count/deployments.apps=2,count/replicasets.apps=4,count/pods=3,count/secrets=4 --namespace=myspace
```

```shell
kubectl create deployment nginx --image=nginx --namespace=myspace --replicas=2
```

```shell
kubectl describe quota --namespace=myspace
```

```
Name:                         test
Namespace:                    myspace
Resource                      Used  Hard
--------                      ----  ----
count/deployments.apps        1     2
count/pods                    2     3
count/replicasets.apps        1     4
count/secrets                 1     4
```

## 配额和集群容量   {#quota-and-cluster-capacity}

ResourceQuota 与集群资源总量是完全独立的。它们通过绝对的单位来配置。
所以，为集群添加节点时，资源配额**不会**自动赋予每个命名空间消耗更多资源的能力。

有时可能需要资源配额支持更复杂的策略，比如：

- 在几个团队中按比例划分总的集群资源。
- 允许每个租户根据需要增加资源使用量，但要有足够的限制以防止资源意外耗尽。
- 探测某个命名空间的需求，添加物理节点并扩大资源配额值。

这些策略可以通过将资源配额作为一个组成模块、手动编写一个控制器来监控资源使用情况，
并结合其他信号调整命名空间上的硬性资源配额来实现。

注意：资源配额对集群资源总体进行划分，但它对节点没有限制：来自不同命名空间的 Pod 可能在同一节点上运行。

## 配额作用域   {#quota-scopes}

每个配额都有一组相关的 `scope`（作用域），配额只会对作用域内的资源生效。
配额机制仅统计所列举的作用域的交集中的资源用量。

当一个作用域被添加到配额中后，它会对作用域相关的资源数量作限制。
如配额中指定了允许（作用域）集合之外的资源，会导致验证错误。

Kubernetes  支持以下作用域：

| 作用域 | 描述 |
| ----- | ----------- |
| [`BestEffort`](#quota-scope-best-effort) | 匹配所有 QoS 是 BestEffort 的 Pod。 |
| [`CrossNamespacePodAffinity`](#cross-namespace-pod-affinity-scope) | 匹配那些设置了跨名字空间[（反）亲和性条件](/zh-cn/docs/concepts/scheduling-eviction/assign-pod-node)的 Pod。 |
| [`NotBestEffort`](#quota-scope-non-best-effort) | 匹配所有 QoS 不是 BestEffort 的 Pod。 |
| [`NotTerminating`](#quota-scope-non-terminating) | 匹配所有 `spec.activeDeadlineSeconds` 是 nil 的 Pod。 |
| [`PriorityClass`](#resource-quota-per-priorityclass) | 匹配所有引用了所指定的[优先级类](/zh-cn/docs/concepts/scheduling-eviction/pod-priority-preemption)的 Pod。 |
| [`Terminating`](#quota-scope-terminating) | 匹配所有 `spec.activeDeadlineSeconds` 不小于 0 的 Pod。 |
| [`VolumeAttributesClass`](#quota-scope-volume-attributes-class) | 匹配引用了指定[卷属性类](/zh-cn/docs/concepts/storage/volume-attributes-classes)的 PersistentVolumeClaim。 |

设置了作用域的 ResourceQuota 还可以有一个可选的 `scopeSelector` 字段。
你可以定义一个或多个**匹配表达式**，
为其指定 `operator` 以及（如果相关）一组要匹配的 `values`。例如：

```yaml
  scopeSelector:
    matchExpressions:
      - scopeName: BestEffort # 匹配服务质量类为 BestEffort 的 Pod
        operator: Exists # 可选；对于 BestEffort 作用域，默认使用 Exists
```

`scopeSelector` 支持在 `operator` 字段中使用以下值：

* `In`
* `NotIn`
* `Exists`
* `DoesNotExist`

如果 `operator` 是 `In` 或 `NotIn` 之一，则 `values` 字段必须至少包含一个值。
例如：

```yaml
  scopeSelector:
    matchExpressions:
      - scopeName: PriorityClass
        operator: In
        values:
          - middle
```

如果 `operator` 为 `Exists` 或 `DoesNotExist`，则**不**可以设置 `values` 字段。

### BestEffort Pod 作用域  {#quota-scope-best-effort}

此作用域仅跟踪 Pod 所消耗的配额。
它只匹配具有 [BestEffort](/zh-cn/docs/concepts/workloads/pods/pod-qos/#besteffort)
[QoS 类](/zh-cn/docs/concepts/workloads/pods/pod-qos/)的 Pod。

`scopeSelector` 的 `operator` 必须是 `Exists`。

### 非 BestEffort Pod 作用域  {#quota-scope-non-best-effort}

此作用域仅跟踪 Pod 所消耗的配额。
它只匹配具有 [Guaranteed](/zh-cn/docs/concepts/workloads/pods/pod-qos/#guaranteed)
或 [Burstable](/zh-cn/docs/concepts/workloads/pods/pod-qos/#burstable)
[QoS 类](/zh-cn/docs/concepts/workloads/pods/pod-qos/)的 Pod。

`scopeSelector` 的 `operator` 必须是 `Exists`。

### 非终止中 Pod 作用域  {#quota-scope-non-terminating}

此作用域仅跟踪非终止中 Pod 所消耗的配额。`scopeSelector` 的 `operator` 必须是 `Exists`。

如果 Pod 的 `.spec.activeDeadlineSeconds` 字段未设置，则该 Pod 处于非终止中状态。

你可以使用具有此作用域的 ResourceQuota 来管理以下资源：

* `count.pods`
* `pods`
* `cpu`
* `memory`
* `requests.cpu`
* `requests.memory`
* `limits.cpu`
* `limits.memory`

### 终止中 Pod 作用域  {#quota-scope-terminating}

此作用域仅跟踪终止中 Pod 所消耗的配额。`scopeSelector` 的 `operator` 必须是 `Exists`。

如果 Pod 的 `.spec.activeDeadlineSeconds` 字段被设置为任何数字，则该 Pod 被视为**终止中**。

你可以使用具有此作用域的 ResourceQuota 来管理以下资源：

* `count.pods`
* `pods`
* `cpu`
* `memory`
* `requests.cpu`
* `requests.memory`
* `limits.cpu`
* `limits.memory`

### 跨名字空间的 Pod 亲和性作用域  {#cross-namespace-pod-affinity-scope}

你可以使用 `CrossNamespacePodAffinity` [配额作用域](#quota-scopes)来限制哪些名字空间允许带有跨名字空间亲和性条件的
Pod 存在。
更为具体一点，此作用域控制哪些 Pod 可以在 Pod
[（反）亲和性条件](/zh-cn/docs/concepts/scheduling-eviction/assign-pod-node)中设置
`namespaces` 或 `namespaceSelector` 字段。

禁止用户使用跨名字空间的亲和性条件可能是一种被期望的能力，
因为带有反亲和性约束的 Pod 可能会阻止所有其他名字空间的 Pod 被调度到某失效域中。

使用此作用域，你（作为集群管理员）可以避免某些名字空间（例如下面例子中的 `foo-ns`）拥有使用跨名字空间 Pod 亲和性的 Pod。
你可以通过在该名字空间中创建一个作用域为 `CrossNamespacePodAffinity` 且硬性约束为 0 的 ResourceQuota 对象进行配置：

```yaml
apiVersion: v1
kind: ResourceQuota
metadata:
  name: disable-cross-namespace-affinity
  namespace: foo-ns
spec:
  hard:
    pods: "0"
  scopeSelector:
    matchExpressions:
    - scopeName: CrossNamespacePodAffinity
      operator: Exists
```

如果你希望默认禁止使用 `namespaces` 和 `namespaceSelector`，而仅仅允许在特定名字空间中这样做，
你可以将 `CrossNamespacePodAffinity` 配置为受限资源。方法是为 `kube-apiserver` 设置标志
`--admission-control-config-file`，使之指向如下的配置文件：

```yaml
apiVersion: apiserver.config.k8s.io/v1
kind: AdmissionConfiguration
plugins:
- name: "ResourceQuota"
  configuration:
    apiVersion: apiserver.config.k8s.io/v1
    kind: ResourceQuotaConfiguration
    limitedResources:
    - resource: pods
      matchScopes:
      - scopeName: CrossNamespacePodAffinity
        operator: Exists
```

基于上面的配置，只有名字空间中包含作用域为 `CrossNamespacePodAffinity`
且硬性约束大于或等于使用 `namespaces` 和 `namespaceSelector` 字段的 Pod
个数时，才可以在该名字空间中继续创建在其 Pod 亲和性规则中设置 `namespaces`
或 `namespaceSelector` 的新 Pod。

### PriorityClass 作用域  {#resource-quota-per-priorityclass}

带有 PriorityClass 作用域的 ResourceQuota
只会匹配具有特定[优先级类](/zh-cn/docs/concepts/scheduling-eviction/pod-priority-preemption)的
Pod，并且仅在配额规约中的 `scopeSelector` 选择到某个特定 Pod 时才生效。

Pod 可以创建为特定的[优先级](/zh-cn/docs/concepts/scheduling-eviction/pod-priority-preemption/#pod-priority)。
通过使用配额规约中的 `scopeSelector` 字段，你可以根据 Pod 的优先级控制其系统资源消耗。

当通过 `scopeSelector` 字段为 PriorityClass 限定配额范围时，
该 ResourceQuota 只能跟踪（和限制）以下资源：

* `pods`
* `cpu`
* `memory`
* `ephemeral-storage`
* `limits.cpu`
* `limits.memory`
* `limits.ephemeral-storage`
* `requests.cpu`
* `requests.memory`
* `requests.ephemeral-storage`

#### 示例 {#quota-scope-priorityclass-example}

本示例创建一个 ResourceQuota 并将其与具有特定优先级的 Pod 进行匹配，其工作方式如下：

- 集群中的 Pod 可取三个 [PriorityClass](/zh-cn/docs/concepts/scheduling-eviction/pod-priority-preemption/#priorityclass)
  之一，即 "low"、"medium"、"high"。
  - 如果你希望自己尝试，请使用测试集群并在继续操作之前先设置这三个 PriorityClass。
- 为每个优先级创建一个配额对象。

检查以下这组 ResourceQuota：

使用 `kubectl create` 命令应用此 YAML。

```shell
kubectl create -f https://k8s.io/examples/policy/quota.yaml
```

```
resourcequota/pods-high created
resourcequota/pods-medium created
resourcequota/pods-low created
```

使用 `kubectl describe quota` 操作验证配额的 `Used` 值为 `0`。

```shell
kubectl describe quota
```

```
Name:       pods-high
Namespace:  default
Resource    Used  Hard
--------    ----  ----
cpu         0     1k
memory      0     200Gi
pods        0     10

Name:       pods-low
Namespace:  default
Resource    Used  Hard
--------    ----  ----
cpu         0     5
memory      0     10Gi
pods        0     10

Name:       pods-medium
Namespace:  default
Resource    Used  Hard
--------    ----  ----
cpu         0     10
memory      0     20Gi
pods        0     10
```

创建优先级为 "high" 的 Pod。

创建该 Pod：

```shell
kubectl create -f https://k8s.io/examples/policy/high-priority-pod.yaml

```

确认 "high" 优先级配额 `pods-high` 的 "Used" 统计信息已更改，并且其他两个配额未更改。

```shell
kubectl describe quota
```

```
Name:       pods-high
Namespace:  default
Resource    Used  Hard
--------    ----  ----
cpu         500m  1k
memory      10Gi  200Gi
pods        1     10

Name:       pods-low
Namespace:  default
Resource    Used  Hard
--------    ----  ----
cpu         0     5
memory      0     10Gi
pods        0     10

Name:       pods-medium
Namespace:  default
Resource    Used  Hard
--------    ----  ----
cpu         0     10
memory      0     20Gi
pods        0     10
```

#### 默认情况下限制 PriorityClass 的消耗  {#limit-priority-class-consumption-by-default}

有时候可能希望当且仅当某名字空间中存在匹配的配额对象时，才可以创建特定优先级
（例如 "cluster-services"）的 Pod。

通过这种机制，操作人员能够限制某些高优先级类仅出现在有限数量的命名空间中，
而并非每个命名空间默认情况下都能够使用这些优先级类。

要实现此目的，应设置 `kube-apiserver` 的标志 `--admission-control-config-file`
指向如下配置文件：

```yaml
apiVersion: apiserver.config.k8s.io/v1
kind: AdmissionConfiguration
plugins:
- name: "ResourceQuota"
  configuration:
    apiVersion: apiserver.config.k8s.io/v1
    kind: ResourceQuotaConfiguration
    limitedResources:
    - resource: pods
      matchScopes:
      - scopeName: PriorityClass
        operator: In
        values: ["cluster-services"]
```

现在在 `kube-system` 名字空间中创建一个资源配额对象：

```shell
kubectl apply -f https://k8s.io/examples/policy/priority-class-resourcequota.yaml -n kube-system
```

```none
resourcequota/pods-cluster-services created
```

在这里，当以下条件满足时可以创建 Pod：

1. Pod 未设置 `priorityClassName`
1. Pod 的 `priorityClassName` 设置值不是 `cluster-services`
1. Pod 的 `priorityClassName` 设置值为 `cluster-services`，它将被创建于
   `kube-system` 名字空间中，并且它已经通过了资源配额检查。

如果 Pod 的 `priorityClassName` 设置为 `cluster-services`，但要被创建到
`kube-system` 之外的别的名字空间，则 Pod 创建请求也被拒绝。

### VolumeAttributesClass 作用域  {#quota-scope-volume-attributes-class}

此作用域仅跟踪 PersistentVolumeClaim 所消耗的配额。

PersistentVolumeClaim（PVC）可以在创建时指定一个特定的
[VolumeAttributesClass](/zh-cn/docs/concepts/storage/volume-attributes-classes/)，
并且在创建后也可以进行修改。
你可以通过在配额规约中使用 `scopeSelector` 字段，
基于关联的 VolumeAttributesClass 来控制 PVC 对存储资源的消耗。

PVC 通过以下字段引用关联的 VolumeAttributesClass：

* `spec.volumeAttributesClassName`
* `status.currentVolumeAttributesClassName`
* `status.modifyVolumeStatus.targetVolumeAttributesClassName`

仅当 ResourceQuota 的 `scopeSelector` 选择该 PVC 时，相关的 ResourceQuota 才会被匹配并计入消耗。

当使用 `scopeSelector` 字段为卷属性类限定配额范围时，配额对象只会跟踪以下资源：

* `persistentvolumeclaims`
* `requests.storage`

阅读[限制存储消耗](/zh-cn/docs/tasks/administer-cluster/limit-storage-consumption/)以了解更多信息。

##

- 参阅[如何使用资源配额的详细示例](/zh-cn/docs/tasks/administer-cluster/quota-api-object/)。
- 阅读 ResourceQuota [API 参考](/zh-cn/docs/reference/kubernetes-api/policy-resources/resource-quota-v1/)
- 了解 [LimitRanges](/zh-cn/docs/concepts/policy/limit-range/)
- 你可以阅读历史的
  [ResourceQuota 设计文档](https://git.k8s.io/design-proposals-archive/resource-management/admission_control_resource_quota.md)获取更多信息。
- 你也可以阅读[优先级类配额支持设计文档](https://git.k8s.io/design-proposals-archive/scheduling/pod-priority-resourcequota.md)。
