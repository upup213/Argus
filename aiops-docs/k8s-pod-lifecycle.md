> 来源：Kubernetes 官方文档（中文）
> 原文：https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/
> 抓取时间：2026-11-30
> 说明：节选自官方文档正文，已清理导航与目录链接

# Pod 的生命周期

本页面讲述 Pod 的生命周期。 Pod 遵循预定义的生命周期，起始于 `Pending` [阶段](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#pod-phase)， 如果至少其中有一个主要容器正常启动，则进入 `Running`，之后取决于 Pod 中是否有容器以失败状态结束而进入 `Succeeded` 或者 `Failed` 阶段。

在 Pod 运行期间，kubelet 负责管理容器，并将 Pod 规约转换为容器运行时所需的指令。 此外，kubelet 还负责执行用于监控应用程序健康状况的[探针](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#container-probes)。

和一个个独立的应用容器一样，Pod 也被认为是相对临时性（而不是长期存在）的实体。 Pod 会被创建、赋予一个唯一的 ID（[UID](https://kubernetes.io/zh-cn/docs/concepts/overview/working-with-objects/names/#uids)）， 并被调度到节点，并在终止（根据重启策略）或删除之前一直运行在该节点。 如果一个[节点](https://kubernetes.io/zh-cn/docs/concepts/architecture/nodes/)死掉了，调度到该节点的 Pod 也被计划在给定超时期限结束后[删除](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#pod-garbage-collection)。

## Pod 生命期 

在 Pod 运行期间，`kubelet` 能够重启容器以处理一些失效场景。 在 Pod 内部，Kubernetes 跟踪不同容器的[状态](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#container-states)并确定使 Pod 重新变得健康所需要采取的动作。 这一过程是在一个[轮询循环](https://kubernetes.io/zh-cn/docs/reference/node/kubelet-sync-loop/)中完成的， 该循环定期将期望状态（Pod 规约）与运行中容器的实际状态进行协调。

在 Kubernetes API 中，Pod 包含规约部分和实际状态部分。 Pod 对象的状态包含了一组 [Pod 状况（Conditions）](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#pod-conditions)。 如果应用需要的话，你也可以向其中注入[自定义的就绪态信息](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#pod-readiness-gate)。

Pod 在其生命周期中只会被[调度](https://kubernetes.io/zh-cn/docs/concepts/scheduling-eviction/)一次。 将 Pod 分配到特定节点的过程称为**绑定** ，而选择使用哪个节点的过程称为**调度** 。 一旦 Pod 被调度并绑定到某个节点，Kubernetes 会尝试在该节点上运行 Pod。 Pod 会在该节点上运行，直到 Pod 停止或者被[终止](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#pod-termination)； 如果 Kubernetes 无法在选定的节点上启动 Pod（例如，如果节点在 Pod 启动前崩溃）， 那么特定的 Pod 将永远不会启动。

你可以使用 [Pod 调度就绪态](https://kubernetes.io/zh-cn/docs/concepts/scheduling-eviction/pod-scheduling-readiness/)来延迟 Pod 的调度，直到所有的**调度门控** 都被移除。 例如，你可能想要定义一组 Pod，但只有在所有 Pod 都被创建完成后才会触发调度。

### Pod 和故障恢复 

如果 Pod 中的某个容器失败，Kubernetes 可能会尝试重启特定的容器。 有关细节参阅 [Pod 如何处理容器问题](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#container-restarts)。

然而，Pod 也可能以集群无法恢复的方式失败，在这种情况下，Kubernetes 不会进一步尝试修复 Pod； 相反，Kubernetes 会删除 Pod 并依赖其他组件提供自动修复。

如果 Pod 被调度到某个[节点](https://kubernetes.io/zh-cn/docs/concepts/architecture/nodes/)而该节点之后失效， Pod 会被视为不健康，最终 Kubernetes 会删除 Pod。 Pod 无法在因节点资源耗尽或者节点维护而被[驱逐](https://kubernetes.io/zh-cn/docs/concepts/scheduling-eviction/)期间继续存活。

Kubernetes 使用一种高级抽象来管理这些相对而言可随时丢弃的 Pod 实例， 称作[控制器](https://kubernetes.io/zh-cn/docs/concepts/architecture/controller/)。

任何给定的 Pod （由 UID 定义）从不会被“重新调度（rescheduled）”到不同的节点； 相反，这一 Pod 可以被一个新的、几乎完全相同的 Pod 替换掉。 如果你创建一个替换 Pod，它甚至可以拥有与旧 Pod 相同的名称（如 `.metadata.name`）， 但替换 Pod 将具有与旧 Pod 不同的 `.metadata.uid`。

Kubernetes 不保证现有 Pod 的替换 Pod 会被调度到与被替换的旧 Pod 相同的节点。

### 关联的生命期 

如果某物声称其生命期与某 Pod 相同，例如存储[卷](https://kubernetes.io/zh-cn/docs/concepts/storage/volumes/)， 这就意味着该对象在此 Pod （UID 亦相同）存在期间也一直存在。 如果 Pod 因为任何原因被删除，甚至某完全相同的替代 Pod 被创建时， 这个相关的对象（例如这里的卷）也会被删除并重建。

![](https://aka.doubaocdn.com/s/6zO0CH4uLf)

#### 图 1

一个包含文件拉取程序 [Sidecar（边车）](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/sidecar-containers/) 和 Web 服务器的多容器 Pod。此 Pod 使用[临时 `emptyDir` 卷](https://kubernetes.io/zh-cn/docs/concepts/storage/volumes/#emptydir)作为容器之间的共享存储。

## Pod 阶段 

Pod 的 `status` 字段是一个 [PodStatus](https://kubernetes.io/docs/reference/generated/kubernetes-api/v1.37/#podstatus-v1-core) 对象，其中包含一个 `phase` 字段。

Pod 的阶段（Phase）是 Pod 在其生命周期中所处位置的简单宏观概述。 该阶段并不是对容器或 Pod 状态的综合汇总，也不是为了成为完整的状态机。

Pod 阶段的数量和含义是严格定义的。 除了本文档中列举的内容外，不应该再假定 Pod 有其他的 `phase` 值。

下面是 `phase` 可能的值：

| 取值 | 描述 |
|---|---|
| `Pending`（悬决） | Pod 已被 Kubernetes 系统接受，但有一个或者多个容器尚未创建亦未运行。此阶段包括等待 Pod 被调度的时间和通过网络下载镜像的时间。 |
| `Running`（运行中） | Pod 已经绑定到了某个节点，Pod 中所有的容器都已被创建。至少有一个容器仍在运行，或者正处于启动或重启状态。 |
| `Succeeded`（成功） | Pod 中的所有容器都已成功结束，并且不会再重启。 |
| `Failed`（失败） | Pod 中的所有容器都已终止，并且至少有一个容器是因为失败终止。也就是说，容器以非 0 状态退出或者被系统终止，且未被设置为自动重启。 |
| `Unknown`（未知） | 因为某些原因无法取得 Pod 的状态。这种情况通常是因为与 Pod 所在主机通信失败。 |

#### 说明：

当 Pod 反复启动失败时，某些 kubectl 命令的 `Status` 字段中可能会出现 `CrashLoopBackOff`。 同样，当 Pod 被删除时，某些 kubectl 命令的 `Status` 字段中可能会出现 `Terminating`。

确保不要将 **Status** （kubectl 用于用户直觉的显示字段）与 Pod 的 `phase` 混淆。 Pod 阶段（phase）是 Kubernetes 数据模型和 [Pod API](https://kubernetes.io/zh-cn/docs/reference/kubernetes-api/workload-resources/pod-v1/) 的一个明确的部分。

```
NAMESPACE NAME READY STATUS RESTARTS AGE
alessandras-namespace alessandras-pod 0/1 CrashLoopBackOff 200 2d9h
```
Pod 被赋予一个可以体面终止的期限，默认为 30 秒。 你可以使用 `--force` 参数来[强制终止 Pod](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#pod-termination-forced)。

从 Kubernetes 1.27 起，kubelet 会在被删除的 Pod 从 API 服务器移除之前， 将它们切换到一个终止阶段（`Failed` 或 `Succeeded`，具体取决于 Pod 容器的退出状态）， 但有两种例外情况：

- [静态 Pod](https://kubernetes.io/zh-cn/docs/tasks/configure-pod-container/static-pod/) （由 kubelet 直接管理，并通过{{< glossary_tooltip text="镜像 Pod" term_id="mirror-pod" >}} 来表示）

- 没有设置 finalizer 的[被强制删除的 Pod](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#pod-termination-forced)

如果某节点死掉或者与集群中其他节点失联，Kubernetes 会实施一种策略，将失去的节点上运行的所有 Pod 的 `phase` 设置为 `Failed`。

## 容器状态 

Kubernetes 会跟踪 Pod 中每个容器的状态，就像它跟踪 Pod 总体上的[阶段](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#pod-phase)一样。 你可以使用[容器生命周期回调](https://kubernetes.io/zh-cn/docs/concepts/containers/container-lifecycle-hooks/) 来在容器生命周期中的特定时间点触发事件。

一旦[调度器](https://kubernetes.io/zh-cn/docs/reference/command-line-tools-reference/kube-scheduler/)将 Pod 分派给某个节点，`kubelet` 就通过[容器运行时](https://kubernetes.io/zh-cn/docs/setup/production-environment/container-runtimes)开始为 Pod 创建容器。容器的状态有三种：`Waiting`（等待）、`Running`（运行中）和 `Terminated`（已终止）。

要检查 Pod 中容器的状态，你可以使用 `kubectl describe pod <pod 名称>`。 其输出中包含 Pod 中每个容器的状态。

每种状态都有特定的含义：

### `Waiting`（等待） 

如果容器并不处在 `Running` 或 `Terminated` 状态之一，它就处在 `Waiting` 状态。 处于 `Waiting` 状态的容器仍在运行它完成启动所需要的操作：例如， 从某个容器镜像仓库拉取容器镜像，或者向容器应用 [Secret](https://kubernetes.io/zh-cn/docs/concepts/configuration/secret/) 数据等等。 当你使用 `kubectl` 来查询包含 `Waiting` 状态的容器的 Pod 时，你也会看到一个 Reason 字段，其中给出了容器处于等待状态的原因。

### `Running`（运行中） 

`Running` 状态表明容器正在执行状态并且没有问题发生。 如果配置了 `postStart` 回调，那么该回调已经执行且已完成。 如果你使用 `kubectl` 来查询包含 `Running` 状态的容器的 Pod 时， 你也会看到关于容器进入 `Running` 状态的信息。

### `Terminated`（已终止） 

处于 `Terminated` 状态的容器开始执行后，或者运行至正常结束或者因为某些原因失败。 如果你使用 `kubectl` 来查询包含 `Terminated` 状态的容器的 Pod 时， 你会看到容器进入此状态的原因、退出代码以及容器执行期间的起止时间。

如果容器配置了 `preStop` 回调，则该回调会在容器进入 `Terminated` 状态之前执行。

## Pod 如何处理容器问题

Kubernetes 通过在 Pod `spec` 中定义的 [`restartPolicy`](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#restart-policy) 管理 Pod 内容器出现的失效。 该策略决定了 Kubernetes 如何对由于错误或其他原因而退出的容器做出反应，其顺序如下：

1. **最初的崩溃** ：Kubernetes 尝试根据 Pod 的 `restartPolicy` 立即重新启动。

2. **反复的崩溃** ：在最初的崩溃之后，Kubernetes 对于后续重新启动的容器采用指数级回退延迟机制， 如 [`restartPolicy`](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#restart-policy) 中所述。 这一机制可以防止快速、重复的重新启动尝试导致系统过载。

3. **CrashLoopBackOff 状态** ：这一状态表明，对于一个给定的、处于崩溃循环、反复失效并重启的容器， 回退延迟机制目前正在生效。

4. **回退重置** ：如果容器成功运行了一定时间（如 10 分钟）， Kubernetes 会重置回退延迟机制，将新的崩溃视为第一次崩溃。

在实际部署中，`CrashLoopBackOff` 是在描述或列出 Pod 时从 `kubectl` 命令输出的一种状况或事件。 当 Pod 中的容器无法正常启动，并反复进入尝试与失败的循环时就会出现。

换句话说，当容器进入崩溃循环时，Kubernetes 会应用[容器重启策略](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#restart-policy) 中提到的指数级回退延迟机制。这种机制可以防止有问题的容器因不断进行启动失败尝试而导致系统不堪重负。

下列问题可以导致 `CrashLoopBackOff`：

- 应用程序错误导致的容器退出。

- 配置错误，如环境变量不正确或配置文件丢失。

- 资源限制，容器可能没有足够的内存或 CPU 正常启动。

- 如果应用程序没有在预期时间内启动服务，健康检查就会失败。

- 容器的存活探针或者启动探针返回 `失败` 结果，如[探针部分](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/#container-probes)所述。

要调查 `CrashLoopBackOff` 问题的根本原因，用户可以：

1. **检查日志** ：使用 `kubectl logs <pod名称>` 检查容器的日志。 这通常是诊断导致崩溃的问题的最直接方法。

2. **检查事件** ：使用 `kubectl describe pod <pod名称>` 查看 Pod 的事件， 这可以提供有关配置或资源问题的提示。

3. **审查配置** ：确保 Pod 配置正确无误，包括环境变量和挂载卷，并且所有必需的外部资源都可用。

4. **检查资源限制** ： 确保容器被分配了足够的 CPU 和内存。有时，增加 Pod 定义中的资源可以解决问题。

5. **调试应用程序** ：应用程序代码中可能存在错误或配置不当。 在本地或开发环境中运行此容器镜像有助于诊断应用程序的特定问题。

### 容器重启 

当 Pod 中的某个容器停止或发生故障时，Kubernetes 可以重新启动此容器。但重启并不总是合适的；例如， [Init 容器](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/init-containers/)只在 Pod 启动期间运行一次（如果成功）。 你可以将重启配置为适用于所有 Pod 的策略，或者使用容器级别的配置（例如： 在你定义[边车容器](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/sidecar-containers/)或定义容器级别重载时）。

#### 容器重启与弹性 

Kubernetes 项目建议遵循云原生原则，包括能够应对未预告或随意重启的弹性设计。 你可以通过让 Pod 失败并依赖自动[替换](https://kubernetes.io/zh-cn/docs/concepts/workloads/controllers/)， 或者通过容器级别的弹性设计来实现。 无论哪种方式，都有助于确保即使在部分故障的情况下，你的整体工作负载依然保持可用。

### Pod 级别容器重启策略

Pod 的 `spec` 中包含一个 `restartPolicy` 字段，其可能取值包括 Always、OnFailure 和 Never。默认值是 Always。

`restartPolicy` 应用于 Pod 中的[应用容器](https://kubernetes.io/zh-cn/docs/reference/glossary/?all=true#term-app-container)和常规的 [Init 容器](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/init-containers/)。 [Sidecar 容器](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/sidecar-containers/)忽略 Pod 级别的 `restartPolicy` 字段：在 Kubernetes 中，Sidecar 被定义为 `initContainers` 内的一个条目，其容器级别的 `restartPolicy` 被设置为 `Always`。 对于因错误而退出的 Init 容器，如果 Pod 级别 `restartPolicy` 为 `OnFailure` 或 `Always`， 则 kubelet 会重新启动 Init 容器。

- `Always`：只要容器终止就自动重启容器。

- `OnFailure`：只有在容器错误退出（退出状态非零）时才重新启动容器。

- `Never`：不会自动重启已终止的容器。

##### 重启行为比较

下表显示了在不同的重启策略和退出代码下容器的行为：

| 退出代码 | `restartPolicy: Always` | `restartPolicy: OnFailure` | `restartPolicy: Never` | 边车容器 |
|---|---|---|---|---|
| 0 （成功） | 重启 | 不重启 | 不重启 | 总是重启 |
| 非零 （失败） | 重启 | 重启 | 不重启 | 总是重启 |

#### 说明：

在选择 Deployment 还是 Job 时，重启行为尤为重要：

- **Deployment**  通常使用 `restartPolicy: Always`（唯一允许的值）来保持应用程序持续运行。

- **Job**  通常使用 `restartPolicy: OnFailure` 或 `restartPolicy: Never` 来妥善处理批处理作业。

- **边车容器** 是初始化容器，无论 Pod 的 `restartPolicy` 设置如何， 它们都会始终重启，因为它们拥有自己的容器级 `restartPolicy: Always` 设置。

##### 示例场景

以下是一些具体示例，演示了不同的重启行为：

**示例 1：Web 服务器，使用 `restartPolicy: Always`（通常用于 Deployment）**

```
apiVersion: v1
kind: Pod
metadata:
  name: web-server
spec:
  restartPolicy: Always  # 无论退出代码如何，容器都会重启
  containers:
  - name: nginx
    image: nginx:1.14.2
    # 如果此容器因任何原因崩溃或退出，它将被重新启动
```
**示例 2：使用 `restartPolicy: OnFailure` 的批处理作业**

```
apiVersion: batch/v1
kind: Job
metadata:
  name: data-processor
spec:
  template:
    spec:
      restartPolicy: OnFailure  # 仅当退出代码非零时才重新启动
      containers:
      - name: processor
        image: busybox:1.28
        command: ['sh', '-c', 'echo "Processing data..."; exit 0']
        # 退出代码 0：作业成功完成，无需重启
        # 退出代码 1+：容器重启以重试作业
```
**示例 3：使用 `restartPolicy: Never` 执行一次性作业**

```
apiVersion: v1
kind: Pod
metadata:
  name: migration-task
spec:
  restartPolicy: Never  # 无论退出代码如何，都不要重新启动
  containers:
  - name: migrate
    image: busybox:1.28
    command: ['sh', '-c', 'echo "Running migration..."; exit 1']
    # 即使退出代码为 1（失败），容器也不会重启
    # Pod 将保持失败状态
```
##### 边车容器和重启策略

[边车容器](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/sidecar-containers/)具有与常规应用容器不同的特殊重启行为：

- **边车容器忽略 Pod 级别的 `restartPolicy`** ： 它们使用自己的容器级 `restartPolicy` 字段，该字段始终设置为 `Always`

- **独立生命周期** ：边车容器可以独立于主应用容器重启

- **持久运行** ：边车容器在 Pod 的整个生命周期内持续运行，以提供支持服务

**示例：带有边车容器的 Pod**

```
apiVersion: v1
kind: Pod
metadata:
  name: app-with-sidecar
spec:
  restartPolicy: OnFailure  # 仅适用于主容器
  initContainers:
  - name: logging-sidecar  # 这是一个边车容器
    image: fluent/fluent-bit:1.8
    restartPolicy: Always  # 无论退出代码如何，边车容器始终会重新启动。
    # 在 Pod 的整个生命周期内提供日志记录服务
  containers:
  - name: main-app  # 这遵循 Pod 级别的重启策略
    image: nginx:1.14.2
    # 根据 Pod 的 OnFailure 策略，仅在失败（非零退出）时才会重启。
```
#### 说明：

虽然主应用程序容器遵循 Pod 的 `restartPolicy: OnFailure`， 但边车容器无论其退出代码如何都会重新启动，因为边车容器在容器级别会始终设置 `restartPolicy: Always`。

当 kubelet 根据配置的重启策略处理容器重启时，仅适用于同一 Pod 内替换容器并在同一节点上运行的重启。当 Pod 中的容器退出时，`kubelet` 会以指数级回退延迟机制（10 秒、20 秒、40 秒......）重启容器， 上限为 300 秒（5 分钟）。一旦容器顺利执行了 10 分钟， kubelet 就会重置该容器的重启延迟计时器。 [Sidecar 容器和 Pod 生命周期](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/sidecar-containers/#sidecar-containers-and-pod-lifecycle)中解释了 `init containers` 在指定 `restartPolicy` 字段时的行为。

#### 单个容器的重启策略与规则 

特性状态： Beta since Kubernetes v1.35; （默认启用）

如果你的集群启用了 `ContainerRestartRules` 特性门控，你可以针对**单个容器** 指定 `restartPolicy` 和 `restartPolicyRules` 来覆盖 Pod 重启策略。容器重启策略和规则适用于 Pod 中的[应用容器](https://kubernetes.io/zh-cn/docs/reference/glossary/?all=true#term-app-container)以及常规的 [Init 容器](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/init-containers/)。

Kubernetes 原生的[边车容器](https://kubernetes.io/zh-cn/docs/concepts/workloads/pods/sidecar-containers/)将其容器级别的 `restartPolicy` 设置为 `Always`。

容器重启会遵循与前文所述的 Pod 重启策略相同的指数回退机制。支持的容器重启策略有：

- `Always`：在任何原因的容器终止后都会自动重启容器。

- `OnFailure`：仅当容器因错误退出（非零退出状态）时才重启。

- `Never`：不自动重启已终止的容器。

此外，**单个容器** 可以指定 `restartPolicyRules`。如果指定了 `restartPolicyRules` 字段， 则**必须** 同时指定容器的 `restartPolicy`。`restartPolicyRules` 定义了一系列在容器退出时应用的规则。 每条规则由条件和动作组成。支持的条件是 `exitCodes`，用于将容器的退出码与给定值列表进行比较。 支持的动作是 `Restart`，表示容器将被重启。这些规则会按顺序进行评估。一旦匹配成功，立即执行相应动作。 如果没有任何规则的状况被匹配，Kubernetes 回退到容器配置的 `restartPolicy`。

例如，重启策略为 OnFailure 的某个 Pod 包含一个 `try-once` 容器。 这样可以让 Pod 仅重启某些容器：

```
apiVersion: v1kind: Pod
metadata:
  name: on-failure-pod
spec:
  restartPolicy: OnFailure
  containers:
  - name: try-once-container  # 此容器只运行一次，因为 restartPolicy 设置为 Never。    image: registry.k8s.io/busybox:1.27.2    command: ['sh', '-c', 'echo "Only running once" && sleep 10 && exit 1']
    restartPolicy: Never 
  - name: on-failure-container  # 此容器将在失败时重启。
    image: registry.k8s.io/busybox:1.27.2
    command: ['sh', '-c', 'echo "Keep restarting" && sleep 1800 && exit 1']
```
下面是一个重启策略为 `Always` 的 Pod，其中包含一个只执行一次的 Init 容器。 如果 Init 容器失败，则 Pod 也会失败。 这样可以在初始化失败时让 Pod 失败，但在初始化成功后保持 Pod 运行：

```
apiVersion: v1
kind: Pod
metadata:
  name: fail-pod-if-init-fails
spec:
  restartPolicy: Always
  initContainers:
  - name: init-once  # 这个 Init 容器只尝试一次。如果失败，Pod 将失败。
    image: registry.k8s.io/busybox:
