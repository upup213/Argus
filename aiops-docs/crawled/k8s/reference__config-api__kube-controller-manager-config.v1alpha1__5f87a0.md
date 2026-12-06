> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/config-api/kube-controller-manager-config.v1alpha1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

## 资源类型  {#resource-types}

- [CloudControllerManagerConfiguration](#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudControllerManagerConfiguration)
- [LeaderMigrationConfiguration](#controllermanager-config-k8s-io-v1alpha1-LeaderMigrationConfiguration)
- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

## `ClientConnectionConfiguration`     {#ClientConnectionConfiguration}

**出现在：**

- [KubeSchedulerConfiguration](#kubescheduler-config-k8s-io-v1-KubeSchedulerConfiguration)

- [GenericControllerManagerConfiguration](#controllermanager-config-k8s-io-v1alpha1-GenericControllerManagerConfiguration)

<p>

ClientConnectionConfiguration 包含构建客户端的详细信息。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>kubeconfig</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

kubeconfig 是指向 KubeConfig 文件的路径。
</p>
</td>
</tr>
<tr><td><code>acceptContentTypes</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

acceptContentTypes 定义了客户端在连接服务器时发送的 Accept 请求头，
覆盖默认值 application/json。此字段将控制特定客户端与服务器之间的所有连接。
</p>
</td>
</tr>
<tr><td><code>contentType</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

contentType 是此客户端向服务器发送数据时使用的内容类型。
</p>
</td>
</tr>
<tr><td><code>qps</code> <B>[必需]</B><br/>
<code>float32</code>
</td>
<td>
<p>

qps 控制此连接每秒允许的查询数量。
</p>
</td>
</tr>
<tr><td><code>burst</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
<p>

burst 允许在客户端超出其速率限制时累积额外的查询。
</p>
</td>
</tr>
</tbody>
</table>

## `DebuggingConfiguration`     {#DebuggingConfiguration}

**出现在：**

- [KubeSchedulerConfiguration](#kubescheduler-config-k8s-io-v1-KubeSchedulerConfiguration)

- [GenericControllerManagerConfiguration](#controllermanager-config-k8s-io-v1alpha1-GenericControllerManagerConfiguration)

<p>

DebuggingConfiguration 包含与调试相关功能的配置。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>enableProfiling</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
<p>

enableProfiling 启用通过 Web 接口 host:port/debug/pprof/ 进行性能分析（profiling）。
</p>
</td>
</tr>
<tr><td><code>enableContentionProfiling</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
<p>

如果 enableProfiling 为 true，enableContentionProfiling 启用阻塞分析（block profiling）。
</p>
</td>
</tr>
</tbody>
</table>

## `LeaderElectionConfiguration`     {#LeaderElectionConfiguration}

**出现在：**

- [KubeSchedulerConfiguration](#kubescheduler-config-k8s-io-v1-KubeSchedulerConfiguration)

- [GenericControllerManagerConfiguration](#controllermanager-config-k8s-io-v1alpha1-GenericControllerManagerConfiguration)

<p>

LeaderElectionConfiguration 定义了启用 leader 选举的组件的 leader 选举客户端配置。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>leaderElect</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
<p>

leaderElect 启用 leader 选举客户端在执行主循环之前获取领导权。
在为了高可用性而运行组件副本时启用此特性。
</p>
</td>
</tr>
<tr><td><code>leaseDuration</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
<p>

<code>leaseDuration</code> 是非领导者候选人在观察到领导权更新后，等待尝试获取领导权的时间。
这实际上是领导者在被另一个候选人取代之前可以停止的最大时长。
此设置仅在启用了 leader 选举时适用。
</p>
</td>
</tr>
<tr><td><code>renewDeadline</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
<p>

<code>renewDeadline</code> 是当前领导者尝试刷新领导权的时间间隔，如果在此时间内未能成功刷新，
它将停止担任领导者。此值必须小于或等于 leaseDuration。
此设置仅在启用了 leader 选举时适用。
</p>
</td>
</tr>
<tr><td><code>retryPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
<p>

<code>retryPeriod</code> 是客户端在尝试获取和刷新领导权之间应等待的时间间隔。
此设置仅在启用了 leader 选举时适用。
</p>
</td>
</tr>
<tr><td><code>resourceLock</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

<code>resourceLock</code> 指示在 leader 选举周期中用于锁定的资源对象类型。
</p>
</td>
</tr>
<tr><td><code>resourceName</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

<code>resourceName</code> 指示在 leader 选举周期中用于锁定的资源对象的名称。
</p>
</td>
</tr>
<tr><td><code>resourceNamespace</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

<code>resourceNamespace</code> 指示在 leader 选举周期中用于锁定的资源对象所在的命名空间。
</p>
</td>
</tr>
</tbody>
</table>

## `NodeControllerConfiguration`     {#NodeControllerConfiguration}

**出现在：**

- [CloudControllerManagerConfiguration](#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudControllerManagerConfiguration)

<p>

NodeControllerConfiguration 包含描述 NodeController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentNodeSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   ConcurrentNodeSyncs 是并发执行以进行节点同步的工作程序的数量。
   </p>
</td>
</tr>
<tr><td><code>ConcurrentNodeStatusUpdates</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
<p>

ConcurrentNodeStatusUpdates 表示同时更新节点状态的工作节点数。
如果未指定或值为 0，则使用 ConcurrentNodeSyncs 代替。
</p>
</td>
</tr>
</tbody>
</table>

## `ServiceControllerConfiguration`     {#ServiceControllerConfiguration}

**出现在：**

- [CloudControllerManagerConfiguration](#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudControllerManagerConfiguration)

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

ServiceControllerConfiguration 包含描述 ServiceController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentServiceSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentServiceSyncs 是允许同时同步的服务数。
   数量越大表示服务管理响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `CloudControllerManagerConfiguration`     {#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudControllerManagerConfiguration}

<p>

CloudControllerManagerConfiguration 包含描述云控制器管理器的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>cloudcontrollermanager.config.k8s.io/v1alpha1</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>CloudControllerManagerConfiguration</code></td></tr>

<tr><td><code>Generic</code> <B>[必需]</B><br/>
<a href="#controllermanager-config-k8s-io-v1alpha1-GenericControllerManagerConfiguration"><code>GenericControllerManagerConfiguration</code></a>
</td>
<td>
   <p>

   Generic 包含通用控制器管理器的配置。
   </p>
</td>
</tr>
<tr><td><code>KubeCloudShared</code> <B>[必需]</B><br/>
<a href="#cloudcontrollermanager-config-k8s-io-v1alpha1-KubeCloudSharedConfiguration"><code>KubeCloudSharedConfiguration</code></a>
</td>
<td>
   <p>

   KubeCloudSharedConfiguration 保存被云控制器管理器和 kube-controller 管理器共享的相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>NodeController</code> <B>[必需]</B><br/>
<a href="#NodeControllerConfiguration"><code>NodeControllerConfiguration</code></a>
</td>
<td>
   <p>

   NodeController 保存与节点控制器相关的特性的配置。
   </p>
</td>
</tr>
<tr><td><code>ServiceController</code> <B>[必需]</B><br/>
<a href="#ServiceControllerConfiguration"><code>ServiceControllerConfiguration</code></a>
</td>
<td>
   <p>

   ServiceControllerConfiguration 保存 ServiceController 相关的特性的配置。
   </p>
</td>
</tr>
<tr><td><code>NodeStatusUpdateFrequency</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   NodeStatusUpdateFrequency 是控制器更新节点状态的频率。
   </p>
</td>
</tr>
<tr><td><code>Webhook</code> <B>[必需]</B><br/>
<a href="#cloudcontrollermanager-config-k8s-io-v1alpha1-WebhookConfiguration"><code>WebhookConfiguration</code></a>
</td>
<td>
   <p>

   Webhook 是云控制器管理器托管的 webhook 的配置。
   </p>
</td>
</tr>
</tbody>
</table>

## `CloudProviderConfiguration`     {#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudProviderConfiguration}

**出现在：**

- [KubeCloudSharedConfiguration](#cloudcontrollermanager-config-k8s-io-v1alpha1-KubeCloudSharedConfiguration)

<p>

CloudProviderConfiguration 包含有关云提供商的一些基本元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>Name</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   Name 是云服务的提供商。
   </p>
</td>
</tr>
<tr><td><code>CloudConfigFile</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   cloudConfigFile 是云提供程序配置文件的路径。
   </p>
</td>
</tr>
</tbody>
</table>

## `KubeCloudSharedConfiguration`     {#cloudcontrollermanager-config-k8s-io-v1alpha1-KubeCloudSharedConfiguration}

**出现在：**

- [CloudControllerManagerConfiguration](#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudControllerManagerConfiguration)

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

KubeCloudSharedConfiguration 包含 kube-controller 管理器和云控制器管理器共享的元素，但不包含通用配置。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>CloudProvider</code> <B>[必需]</B><br/>
<a href="#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudProviderConfiguration"><code>CloudProviderConfiguration</code></a>
</td>
<td>
   <p>

   CloudProviderConfiguration 保存 CloudProvider 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>ExternalCloudVolumePlugin</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   当 cloudProvider 为 &quot;external&quot; 时，externalCloudVolumePlugin 用于指定插件。
   它目前被仓库内的云驱动用于处理 KCM 中的节点和卷控制。
   </p>
</td>
</tr>
<tr><td><code>UseServiceAccountCredentials</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   useServiceAccountCredentials 指出控制器是否应使用独立的服务帐户凭据运行。
   </p>
</td>
</tr>
<tr><td><code>AllowUntaggedCloud</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   使用未标记的云实例运行。
   </p>
</td>
</tr>
<tr><td><code>RouteReconciliationPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   routeReconciliationPeriod 是云驱动商为节点创建的路由的调和周期。
   </p>
</td>
</tr>
<tr><td><code>NodeMonitorPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   nodeMonitorPeriod 是 NodeController 同步 NodeStatus 的周期。
   </p>
</td>
</tr>
<tr><td><code>ClusterName</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   clusterName 是集群的实例前缀。
   </p>
</td>
</tr>
<tr><td><code>ClusterCIDR</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   clusterCIDR 是集群中 Pod CIDR 的范围。
   </p>
</td>
</tr>
<tr><td><code>AllocateNodeCIDRs</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   AllocateNodeCIDRs 允许为 Pod 分配 CIDR，
   如果 ConfigureCloudRoutes 为 true，则允许在对云驱动商设置 CIDR。
   </p>
</td>
</tr>
<tr><td><code>CIDRAllocatorType</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   CIDRAllocatorType 决定使用哪种类型的 Pod CIDR 分配器。
   </p>
</td>
</tr>
<tr><td><code>ConfigureCloudRoutes</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   configureCloudRoutes 使通过 allocateNodeCIDRs 分配的 CIDR 能够在云提供商上配置。
   </p>
</td>
</tr>
<tr><td><code>NodeSyncPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   nodeSyncPeriod 从云平台同步节点的周期。
   周期较长时，调用云平台的次数减少，
   但向集群添加新节点可能会延迟。
   </p>
</td>
</tr>
</tbody>
</table>

## `WebhookConfiguration`     {#cloudcontrollermanager-config-k8s-io-v1alpha1-WebhookConfiguration}

**出现在：**

- [CloudControllerManagerConfiguration](#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudControllerManagerConfiguration)

<p>

WebhookConfiguration 包含与云控制器管理器托管的 webhook 相关的配置。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>Webhooks</code> <B>[必需]</B><br/>
<code>[]string</code>
</td>
<td>
   <p>

   Webhooks 是要启用或者禁用的 Webhook 的列表。
   '*' 表示&quot;所有默认启用的 webhook &quot;，
   'foo' 表示&quot;启用 'foo'&quot;，
   '-foo' 表示&quot;禁用 'foo'&quot;，
   特定名称的首个项有效。
   </p>
</td>
</tr>
</tbody>
</table>

## `LeaderMigrationConfiguration`     {#controllermanager-config-k8s-io-v1alpha1-LeaderMigrationConfiguration}

**出现在：**

- [GenericControllerManagerConfiguration](#controllermanager-config-k8s-io-v1alpha1-GenericControllerManagerConfiguration)

<p>

LeaderMigrationConfiguration 为所有迁移中的领导者锁提供了版本化配置。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>controllermanager.config.k8s.io/v1alpha1</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>LeaderMigrationConfiguration</code></td></tr>

<tr><td><code>leaderName</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   LeaderName 是保护迁移的领导者选举资源的名称，例如：1-20-KCM-to-1-21-CCM。
   </p>
</td>
</tr>
<tr><td><code>resourceLock</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   ResourceLock 表示将被用于加锁的资源对象类型，
   应该是 &quot;leases&quot; 或者是 &quot;endpoints&quot;。
   </p>
</td>
</tr>
<tr><td><code>controllerLeaders</code> <B>[必需]</B><br/>
<a href="#controllermanager-config-k8s-io-v1alpha1-ControllerLeaderConfiguration"><code>[]ControllerLeaderConfiguration</code></a>
</td>
<td>
   <p>

   ControllerLeaders 包含迁移领导者锁配置列表。
   </p>
</td>
</tr>
</tbody>
</table>

## `ControllerLeaderConfiguration`     {#controllermanager-config-k8s-io-v1alpha1-ControllerLeaderConfiguration}

**出现在：**

- [LeaderMigrationConfiguration](#controllermanager-config-k8s-io-v1alpha1-LeaderMigrationConfiguration)

<p>

ControllerLeaderConfiguration 提供迁移中领导者锁的配置。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>name</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   Name 是正被迁移的控制器的名称，例如：service-controller、route-controller、cloud-node-controller 等等
   </p>
</td>
</tr>
<tr><td><code>component</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   Component 是控制器运行所处的组件的名称。
   例如，kube-controller-manager、cloud-controller-manager 等。
   或者 “*” 表示控制器可以在任何正在参与迁移的组件中运行。
   </p>
</td>
</tr>
</tbody>
</table>

## `GenericControllerManagerConfiguration`     {#controllermanager-config-k8s-io-v1alpha1-GenericControllerManagerConfiguration}

**出现在：**

- [CloudControllerManagerConfiguration](#cloudcontrollermanager-config-k8s-io-v1alpha1-CloudControllerManagerConfiguration)

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

GenericControllerManagerConfiguration 保存通用控制器管理器的配置。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>Port</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   port 是控制器管理器运行 HTTP 服务运行的端口。
   </p>
</td>
</tr>
<tr><td><code>Address</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   address 是提供服务所用的 IP 地址（所有接口设置为 0.0.0.0）。
   </p>
</td>
</tr>
<tr><td><code>MinResyncPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   minResyncPeriod 是反射器的重新同步周期；大小是在 minResyncPeriod 和 2*minResyncPeriod 范围内的随机数。
   </p>
</td>
</tr>
<tr><td><code>ClientConnection</code> <B>[必需]</B><br/>
<a href="#ClientConnectionConfiguration"><code>ClientConnectionConfiguration</code></a>
</td>
<td>
   <p>

   ClientConnection 指定代理服务器在与 API 服务器通信时使用的 kubeconfig 文件和客户端连接设置。
   </p>
</td>
</tr>
<tr><td><code>ControllerStartInterval</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   两次启动控制器管理器之间的间隔时间。
   </p>
</td>
</tr>
<tr><td><code>LeaderElection</code> <B>[必需]</B><br/>
<a href="#LeaderElectionConfiguration"><code>LeaderElectionConfiguration</code></a>
</td>
<td>
   <p>

   leaderElection 定义领导者选举客户端的配置。
   </p>
</td>
</tr>
<tr><td><code>Controllers</code> <B>[必需]</B><br/>
<code>[]string</code>
</td>
<td>
   <p>

   Controllers 是要启用或者禁用的控制器列表。
   '*' 表示&quot;所有默认启用的控制器&quot;，
   'foo' 表示&quot;启用 'foo'&quot;，
   '-foo' 表示&quot;禁用 'foo'&quot;，
   特定名称的首个项有效。
   </p>
</td>
</tr>
<tr><td><code>Debugging</code> <B>[必需]</B><br/>
<a href="#DebuggingConfiguration"><code>DebuggingConfiguration</code></a>
</td>
<td>
   <p>

   DebuggingConfiguration 保存调试相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>LeaderMigrationEnabled</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   LeaderMigrationEnabled 指示是否应为控制器管理器启用领导者迁移（Leader Migration）。
   </p>
</td>
</tr>
<tr><td><code>LeaderMigration</code> <B>[必需]</B><br/>
<a href="#controllermanager-config-k8s-io-v1alpha1-LeaderMigrationConfiguration"><code>LeaderMigrationConfiguration</code></a>
</td>
<td>
   <p>

   LeaderMigration 保存领导者迁移的配置。
   </p>
</td>
</tr>
</tbody>
</table>

## `KubeControllerManagerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration}

<p>

KubeControllerManagerConfiguration 包含描述 kube-controller 管理器的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>kubecontrollermanager.config.k8s.io/v1alpha1</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>KubeControllerManagerConfiguration</code></td></tr>

<tr><td><code>Generic</code> <B>[必需]</B><br/>
<a href="#controllermanager-config-k8s-io-v1alpha1-GenericControllerManagerConfiguration"><code>GenericControllerManagerConfiguration</code></a>
</td>
<td>
   <p>

   Generic 保存通用控制器管理器的配置。
   </p>
</td>
</tr>
<tr><td><code>KubeCloudShared</code> <B>[必需]</B><br/>
<a href="#cloudcontrollermanager-config-k8s-io-v1alpha1-KubeCloudSharedConfiguration"><code>KubeCloudSharedConfiguration</code></a>
</td>
<td>
   <p>

   KubeCloudSharedConfiguration 保存云控制器管理器和 kube-controller 管理器间共享的相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>AttachDetachController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-AttachDetachControllerConfiguration"><code>AttachDetachControllerConfiguration</code></a>
</td>
<td>
   <p>

   AttachDetachControllerConfiguration 包含 AttachDetachController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>CSRSigningController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-CSRSigningControllerConfiguration"><code>CSRSigningControllerConfiguration</code></a>
</td>
<td>
   <p>

   CSRSigningControllerConfiguration 包含 CSRSigningController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>DaemonSetController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-DaemonSetControllerConfiguration"><code>DaemonSetControllerConfiguration</code></a>
</td>
<td>
   <p>

   DaemonSetControllerConfiguration 包含 DaemonSetController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>DeploymentController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-DeploymentControllerConfiguration"><code>DeploymentControllerConfiguration</code></a>
</td>
<td>
   <p>

   DeploymentControllerConfiguration 包含 DeploymentController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>StatefulSetController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-StatefulSetControllerConfiguration"><code>StatefulSetControllerConfiguration</code></a>
</td>
<td>
   <p>

   StatefulSetControllerConfiguration 包含 StatefulSetController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>DeprecatedController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-DeprecatedControllerConfiguration"><code>DeprecatedControllerConfiguration</code></a>
</td>
<td>
   <p>

   DeprecatedControllerConfiguration 包含一些已弃用的特性的配置。
   </p>
</td>
</tr>
<tr><td><code>EndpointController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-EndpointControllerConfiguration"><code>EndpointControllerConfiguration</code></a>
</td>
<td>
   <p>

   EndpointControllerConfiguration 包含 EndpointController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>EndpointSliceController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-EndpointSliceControllerConfiguration"><code>EndpointSliceControllerConfiguration</code></a>
</td>
<td>
   <p>

   EndpointSliceControllerConfiguration 包含 EndpointSliceController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>EndpointSliceMirroringController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-EndpointSliceMirroringControllerConfiguration"><code>EndpointSliceMirroringControllerConfiguration</code></a>
</td>
<td>
   <p>

   EndpointSliceMirroringControllerConfiguration 包含 EndpointSliceMirroringController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>EphemeralVolumeController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-EphemeralVolumeControllerConfiguration"><code>EphemeralVolumeControllerConfiguration</code></a>
</td>
<td>
   <p>

   EphemeralVolumeControllerConfiguration 包含 EphemeralVolumeController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>GarbageCollectorController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-GarbageCollectorControllerConfiguration"><code>GarbageCollectorControllerConfiguration</code></a>
</td>
<td>
   <p>

   GarbageCollectorControllerConfiguration 包含 GarbageCollectorController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>HPAController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-HPAControllerConfiguration"><code>HPAControllerConfiguration</code></a>
</td>
<td>
   <p>

   HPAControllerConfiguration 包含 HPAController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>JobController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-JobControllerConfiguration"><code>JobControllerConfiguration</code></a>
</td>
<td>
   <p>

   HPAControllerConfiguration 包含 JobController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>CronJobController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-CronJobControllerConfiguration"><code>CronJobControllerConfiguration</code></a>
</td>
<td>
   <p>

   CronJobControllerConfiguration 包含 CronJobController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>LegacySATokenCleaner</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-LegacySATokenCleanerConfiguration"><code>LegacySATokenCleanerConfiguration</code></a>
</td>
<td>
   <p>

   LegacySATokenCleanerConfiguration 包含 LegacySATokenCleaner 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>NamespaceController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-NamespaceControllerConfiguration"><code>NamespaceControllerConfiguration</code></a>
</td>
<td>
   <p>

   NamespaceControllerConfiguration 包含 NamespaceController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>NodeIPAMController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-NodeIPAMControllerConfiguration"><code>NodeIPAMControllerConfiguration</code></a>
</td>
<td>
   <p>

   NodeIPAMControllerConfiguration 包含 NodeIPAMController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>NodeLifecycleController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-NodeLifecycleControllerConfiguration"><code>NodeLifecycleControllerConfiguration</code></a>
</td>
<td>
   <p>

   NodeLifecycleControllerConfiguration 包含 NodeLifecycleController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>PersistentVolumeBinderController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-PersistentVolumeBinderControllerConfiguration"><code>PersistentVolumeBinderControllerConfiguration</code></a>
</td>
<td>
   <p>

   PersistentVolumeBinderControllerConfiguration 包含 PersistentVolumeBinderController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>PodGCController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-PodGCControllerConfiguration"><code>PodGCControllerConfiguration</code></a>
</td>
<td>
   <p>

   PodGCControllerConfiguration 包含 PodGCController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>ReplicaSetController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-ReplicaSetControllerConfiguration"><code>ReplicaSetControllerConfiguration</code></a>
</td>
<td>
   <p>

   ReplicaSetControllerConfiguration 包含 ReplicaSetController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>ReplicationController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-ReplicationControllerConfiguration"><code>ReplicationControllerConfiguration</code></a>
</td>
<td>
   <p>

   ReplicationControllerConfiguration 包含 ReplicationController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>ResourceQuotaController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-ResourceQuotaControllerConfiguration"><code>ResourceQuotaControllerConfiguration</code></a>
</td>
<td>
   <p>

   ResourceQuotaControllerConfiguration 包含 ResourceQuotaController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>SAController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-SAControllerConfiguration"><code>SAControllerConfiguration</code></a>
</td>
<td>
   <p>

   SAControllerConfiguration 包含 ServiceAccountController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>ServiceController</code> <B>[必需]</B><br/>
<a href="#ServiceControllerConfiguration"><code>ServiceControllerConfiguration</code></a>
</td>
<td>
   <p>

   ServiceControllerConfiguration 包含 ServiceController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>TTLAfterFinishedController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-TTLAfterFinishedControllerConfiguration"><code>TTLAfterFinishedControllerConfiguration</code></a>
</td>
<td>
   <p>

   TTLAfterFinishedControllerConfiguration 包含 TTLAfterFinishedController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>ValidatingAdmissionPolicyStatusController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-ValidatingAdmissionPolicyStatusControllerConfiguration"><code>ValidatingAdmissionPolicyStatusControllerConfiguration</code></a>
</td>
<td>
   <p>

   ValidatingAdmissionPolicyStatusControllerConfiguration 包含 ValidatingAdmissionPolicyStatusController 相关特性的配置。
   </p>
</td>
</tr>
<tr><td><code>DeviceTaintEvictionController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-DeviceTaintEvictionControllerConfiguration"><code>DeviceTaintEvictionControllerConfiguration</code></a>
</td>
<td>
<p>

<code>DeviceTaintEvictionControllerConfiguration</code> 包含用于配置设备污点驱逐控制器的元素。
</p>
</td>
</tr>
<tr><td><code>ResourceClaimController</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-ResourceClaimControllerConfiguration"><code>ResourceClaimControllerConfiguration</code></a>
</td>
<td>
<p>

ResourceClaimControllerConfiguration 包含用于配置资源声明控制器的元素。
</p>
</td>
</tr>
</tbody>
</table>

## `AttachDetachControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-AttachDetachControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

AttachDetachControllerConfiguration 包含描述 AttachDetachController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>DisableAttachDetachReconcilerSync</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   Reconciler 运行一个周期性循环，通过触发 attach/detach 操作来协调期望状态与实际状态。
   此标志启用或禁用调和操作。默认为 false，即被启用的。
   </p>
</td>
</tr>
<tr><td><code>ReconcilerSyncLoopPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   ReconcilerSyncLoopPeriod 是调和器在连续执行同步状态的循环间，所等待的时间量。
   默认为 60 秒。
   </p>
</td>
</tr>
<tr><td><code>disableForceDetachOnTimeout</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   当超过最大卸载时间时，DisableForceDetachOnTimeout 将禁用强制分离。
   默认情况下为 false，因此启用卸载时强制分离。
   </p>
</td>
</tr>
</tbody>
</table>

## `CSRSigningConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-CSRSigningConfiguration}

**出现在：**

- [CSRSigningControllerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-CSRSigningControllerConfiguration)

<p>

CSRSigningConfiguration 保存有关特定 CSR 签名者的信息。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>CertFile</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   certFile 是包含 PEM 编码的 X509 CA 证书的文件名，用于颁发证书。
   </p>
</td>
</tr>
<tr><td><code>KeyFile</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   keyFile 是包含 PEM 编码的 RSA 或 ECDSA 私钥的文件名，用于颁发证书。
   </p>
</td>
</tr>
</tbody>
</table>

## `CSRSigningControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-CSRSigningControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

CSRSigningControllerConfiguration 包含描述 CSRSigningController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ClusterSigningCertFile</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   clusterSigningCertFile 是包含 PEM 编码的 X509 CA 证书的文件名，该证书用于颁发集群范围的证书。
   </p>
</td>
</tr>
<tr><td><code>ClusterSigningKeyFile</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   clusterSigningCertFile 是包含 PEM 编码的 RSA 或 ECDSA 私钥的文件名，用于颁发集群范围的证书。
   </p>
</td>
</tr>
<tr><td><code>KubeletServingSignerConfiguration</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-CSRSigningConfiguration"><code>CSRSigningConfiguration</code></a>
</td>
<td>
   <p>

   kubeletServingSignerConfiguration 保存用于为 kubernetes.io/kubelet-serving 签名者颁发证书的证书和密钥。
   </p>
</td>
</tr>
<tr><td><code>KubeletClientSignerConfiguration</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-CSRSigningConfiguration"><code>CSRSigningConfiguration</code></a>
</td>
<td>
   <p>

   kubeletClientSignerConfiguration 保存用于为 kubernetes.io/kube-apiserver-client-kubelet 颁发证书的证书和密钥。

   </p>
</td>
</tr>
<tr><td><code>KubeAPIServerClientSignerConfiguration</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-CSRSigningConfiguration"><code>CSRSigningConfiguration</code></a>
</td>
<td>
   <p>

   kubeAPIServerClientSignerConfiguration 保存用于为 kubernetes.io/kube-apiserver-client 颁发证书的证书和密钥。
   </p>
</td>
</tr>
<tr><td><code>LegacyUnknownSignerConfiguration</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-CSRSigningConfiguration"><code>CSRSigningConfiguration</code></a>
</td>
<td>
   <p>

   legacyUnknownSignerConfiguration 保存用于颁发 kubernetes.io/legacy-unknown 证书的证书和密钥。
   </p>
</td>
</tr>
<tr><td><code>ClusterSigningDuration</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   clusterSigningDuration 是签名证书的最长持续时间。
   单个 CSRs 可以通过设置 spec.expirationSeconds 来请求有效期更短的证书。
   </p>
</td>
</tr>
</tbody>
</table>

## `CronJobControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-CronJobControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

CronJobControllerConfiguration 包含描述 CrongJob2Controller 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentCronJobSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentCronJobSyncs 是允许并发同步的 Job 对象的数量。
   数量越大意味着 Job 响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `DaemonSetControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-DaemonSetControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

DaemonSetControllerConfiguration 包含描述 DaemonSetController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentDaemonSetSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentDaemonSetSyncs 是允许并发同步的 DaemonSet 对象的数量。
   数目越大意味着 DaemonSet 响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `DeploymentControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-DeploymentControllerConfiguration}

**Appears in:**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

DeploymentControllerConfiguration 包含描述 DeploymentController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentDeploymentSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentDeploymentSyncs 是允许并发同步的 Deployment 对象的数量。
   数量越大意味着 Deployment 响应更越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `DeprecatedControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-DeprecatedControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

DeprecatedControllerConfiguration 包含被弃用的元素。
</p>

## `DeviceTaintEvictionControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-DeviceTaintEvictionControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

<code>DeviceTaintEvictionControllerConfiguration</code> 包含用于配置设备污点驱逐控制器的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
<p>

<code>concurrentSyncs</code> 指的是同时执行的操作数量（例如删除
Pod、更新 ResourceClaim 状态等）。数值越大，处理量越大，但
CPU（和网络）负载也越高。
</p>
<p>

默认值为 10。
</p>
</td>
</tr>
</tbody>
</table>

## `EndpointControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-EndpointControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

EndpointControllerConfiguration 包含描述 EndpointController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentEndpointSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentEndpointSyncs 是将并发执行的 Endpoints 同步操作的数量。
   数字越大意味着 Endpoints 更新越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
<tr><td><code>EndpointUpdatesBatchPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   EndpointUpdatesBatchPeriod 描述批量更新 Endpoints 的周期长度。
   Pod 更改的处理将被延迟相同的时长，以便将它们与即将到来的更新连接起来，并减少 Endpoints 更新的总数。
   </p>
</td>
</tr>
</tbody>
</table>

## `EndpointSliceControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-EndpointSliceControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

EndpointSliceControllerConfiguration 包含描述 EndpointSliceController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentServiceEndpointSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentServiceEndpointSyncs 是将并发完成的服务端点同步操作的数量。
   数字越大意味着 EndpointSlice 更新越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
<tr><td><code>MaxEndpointsPerSlice</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   maxEndpointsPerSlice 是将添加到 EndpointSlice 的最大端点数。
   每个切片的端点越多，端点切片就会更少、更大，但资源消耗就会更多。
   </p>
</td>
</tr>
<tr><td><code>EndpointUpdatesBatchPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   EndpointUpdatesBatchPeriod 描述批量更新 Endpoints 的周期长度。
   Pod 更改的处理将被延迟相同的时长，以便将它们与即将到来的更新连接起来，并减少 Endpoints 更新的总数。
   </p>
</td>
</tr>
</tbody>
</table>

## `EndpointSliceMirroringControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-EndpointSliceMirroringControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

EndpointSliceMirroringControllerConfiguration 包含描述 EndpointSliceMirroringController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>MirroringConcurrentServiceEndpointSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   mirroringConcurrentServiceEndpointSyncs 是将并发完成的服务端点同步操作的数量。
   数字越大意味着 EndpointSlice 更新越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
<tr><td><code>MirroringMaxEndpointsPerSubset</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   mirroringMaxEndpointsPerSubset 是把 EndpointSubset 映射到 EndpointSlice 的端点数上限。
   </p>
</td>
</tr>
<tr><td><code>MirroringEndpointUpdatesBatchPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   mirroringEndpointUpdatesBatchPeriod 可用于批量更新 EndpointSlice。
   所有由 EndpointSlice 更改触发的更新可能被延迟，延迟的时间长度上限为 “mirroringEndpointUpdatesBatchPeriod”。
   如果同一 Endpoints 资源中的其他地址在此期间发生变化，它们将被合并到同一个 EndpointSlice 更新中以实现批处理。
   默认值 0 表示 Endpoints 的每次更新都会触发一次 EndpointSlice 更新。
   </p>
</td>
</tr>
</tbody>
</table>

## `EphemeralVolumeControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-EphemeralVolumeControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

EphemeralVolumeControllerConfiguration 包含描述 EphemeralVolumeController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentEphemeralVolumeSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   ConcurrentEphemeralVolumeSyncseSyncs 是并发执行的临时卷同步操作数量。
   数字越大意味着临时卷更新越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `GarbageCollectorControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-GarbageCollectorControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

GarbageCollectorControllerConfiguration 包含描述 GarbageCollectorController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>EnableGarbageCollector</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   启用通用垃圾收集器。必须与 kube-apiserver 的相应标志同步。
   警告：通用垃圾收集器是一个 Alpha 特性。
   </p>
</td>
</tr>
<tr><td><code>ConcurrentGCSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentGCSyncs 是允许垃圾收集器并发同步的工作线程的数量。
   </p>
</td>
</tr>
<tr><td><code>GCIgnoredResources</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-GroupResource"><code>[]GroupResource</code></a>
</td>
<td>
   <p>

   gcIgnoredResources 是垃圾收集应该忽略的 GroupResource 列表。
   </p>
</td>
</tr>
</tbody>
</table>

## `GroupResource`     {#kubecontrollermanager-config-k8s-io-v1alpha1-GroupResource}

**出现在：**

- [GarbageCollectorControllerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-GarbageCollectorControllerConfiguration)

<p>

GroupResource 描述组资源。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>Group</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   group 是 GroupResource 的 group 部分。
   </p>
</td>
</tr>
<tr><td><code>Resource</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   resource 是 GroupResource 的 resource 部分。
   </p>
</td>
</tr>
</tbody>
</table>

## `HPAControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-HPAControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

HPAControllerConfiguration 包含描述 HPAController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentHorizontalPodAutoscalerSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   ConcurrentHorizontalPodAutoscalerSyncs 是允许并发同步的 HPA 对象的数量。
   数字越大意味着 HPA 处理响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
<tr><td><code>HorizontalPodAutoscalerSyncPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   HorizontalPodAutoscalerSyncPeriod 是对 HPA 中 Pod 数量进行同步的周期。
   </p>
</td>
</tr>
<tr><td><code>HorizontalPodAutoscalerDownscaleStabilizationWindow</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   horizontalpodautoscalerdowncalstabilizationwindow 是一个自动缩放器要回顾的时段长度，
   在所给时段内，自动缩放器不会按照建议执行任何缩容操作。
   </p>
</td>
</tr>
<tr><td><code>HorizontalPodAutoscalerTolerance</code> <B>[必需]</B><br/>
<code>float64</code>
</td>
<td>
   <p>

   HorizontalPodAutoscalerTolerance 是当资源用量表明需要扩容/缩容时的容忍度。
   </p>
</td>
</tr>
<tr><td><code>HorizontalPodAutoscalerCPUInitializationPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   HorizontalPodAutoscalerCPUInitializationPeriod 是 Pod 启动后可以跳过时间段，这段时间内部执行 CPU 采样。
   </p>
</td>
</tr>
<tr><td><code>HorizontalPodAutoscalerInitialReadinessDelay</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   HorizontalPodAutoscalerInitialReadinessDelay 是 Pod 启动后的一段时间，
   在此期间，readiness 状态的变更被视为初次设置 readiness 状态。
   这样做的唯一影响是，对于在此期间发生 readiness 状态变化但未准备好的 Pod，HPA 将忽略其 CPU 采样值。
   </p>
</td>
</tr>
</tbody>
</table>

## `JobControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-JobControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

JobControllerConfiguration 包含描述 JobController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentJobSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentJobSyncs 是允许并发同步的 Job 对象的数量。
   数字越大意味着 Job 响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `LegacySATokenCleanerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-LegacySATokenCleanerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

LegacySATokenCleanerConfiguration 包含描述 LegacySATokenCleaner 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>CleanUpPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   CleanUpPeriod 是自动生成的服务帐户令牌上次被使用以来的时长，超出此时长的令牌可被清理。
   </p>
</td>
</tr>
</tbody>
</table>

## `NamespaceControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-NamespaceControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

NamespaceControllerConfiguration 包含描述 NamespaceController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>NamespaceSyncPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   namespaceSyncPeriod 是对名字空间生命周期更新进行同步的周期。
   </p>
</td>
</tr>
<tr><td><code>ConcurrentNamespaceSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentNamespaceSyncs 是允许并发同步的 Namespace 对象的数量。
   </p>
</td>
</tr>
</tbody>
</table>

## `NodeIPAMControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-NodeIPAMControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

NodeIPAMControllerConfiguration 包含描述 NodeIpamController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ServiceCIDR</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   serviceCIDR 为集群中 Service 的 CIDR 范围。
   </p>
</td>
</tr>
<tr><td><code>SecondaryServiceCIDR</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   SecondaryServiceCIDR 为集群中 Service 的 CIDR 范围。此字段用于双栈集群。
   SecondaryServiceCIDR 和 ServiceCIDR 的 IP 族不能相同。
   </p>
</td>
</tr>
<tr><td><code>NodeCIDRMaskSize</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   NodeCIDRMaskSize 为集群中节点 CIDR 的掩码大小。
   </p>
</td>
</tr>
<tr><td><code>NodeCIDRMaskSizeIPv4</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   NodeCIDRMaskSizeIPv4 为双栈集群中节点 CIDR 的掩码大小。
   </p>
</td>
</tr>
<tr><td><code>NodeCIDRMaskSizeIPv6</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   NodeCIDRMaskSizeIPv6 为双栈集群中节点 CIDR 的掩码大小。
   </p>
</td>
</tr>
</tbody>
</table>

## `NodeLifecycleControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-NodeLifecycleControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

Nodelifecyclecontrolerconfiguration 包含描述 NodeLifecycleController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>NodeEvictionRate</code> <B>[必需]</B><br/>
<code>float32</code>
</td>
<td>
   <p>

   nodeEvictionRate 是在区域健康时，如果节点发生故障，每秒删除 Pod 的节点数。
   </p>
</td>
</tr>
<tr><td><code>SecondaryNodeEvictionRate</code> <B>[必需]</B><br/>
<code>float32</code>
</td>
<td>
   <p>

   secondaryNodeEvictionRate 是在区域不健康时，如果节点故障，每秒删除 Pod 的节点数。
   </p>
</td>
</tr>
<tr><td><code>NodeStartupGracePeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   nodeStartupGracePeriod 是在将节点标记为不健康之前允许启动节点无响应的时长。
   </p>
</td>
</tr>
<tr><td><code>NodeMonitorGracePeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   nodeMontiorGracePeriod 是在将运行中的节点标记为不健康之前允许其无响应的时长。
   必须是 kubelet 的 nodeStatusUpdateFrequency 的 N 倍，其中 N 表示允许 kubelet 发布节点状态的重试次数。
   此值还应大于 `HTTP2_PING_TIMEOUT_SECONDS` 和 `HTTP2_READ_IDLE_TIMEOUT_SECONDS` 之和。
   </p>
</td>
</tr>
<tr><td><code>PodEvictionTimeout</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   podEvictionTimeout 为删除故障节点上的 Pod 的宽限时间。
   </p>
</td>
</tr>
<tr><td><code>LargeClusterSizeThreshold</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   对于规模小于或等于 largeClusterSizeThreshold 的集群，secondaryNodeEvictionRate 会被隐式覆盖，取值为 0。
   </p>
</td>
</tr>
<tr><td><code>UnhealthyZoneThreshold</code> <B>[必需]</B><br/>
<code>float32</code>
</td>
<td>
   <p>

   当区域中至少有 unhealthyZoneThreshold（不少于 3 个）的节点处于 NotReady 状态时，
   nodeEvctionRate 和 secondaryNodeEvictionRate 两个属性的判定逻辑会将区域视为不健康。
   </p>
</td>
</tr>
</tbody>
</table>

## `PersistentVolumeBinderControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-PersistentVolumeBinderControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

PersistentVolumeBinderControllerConfiguration 包含描述 PersistentVolumeBinderController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>PVClaimBinderSyncPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   pvClaimBinderSyncPeriod 用于同步 PV 和 PVC 的周期。
   </p>
</td>
</tr>
<tr><td><code>VolumeConfiguration</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-VolumeConfiguration"><code>VolumeConfiguration</code></a>
</td>
<td>
   <p>

   volumeConfiguration 包含卷相关特性的配置。
   </p>
</td>
</tr>
</tbody>
</table>

## `PersistentVolumeRecyclerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-PersistentVolumeRecyclerConfiguration}

**出现在：**

- [VolumeConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-VolumeConfiguration)

<p>

PersistentVolumeRecyclerConfiguration 包含描述持久卷插件的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>MaximumRetry</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   maximumRetry 是当 PV 回收失败时，PV 回收器重试的次数。
   </p>
</td>
</tr>
<tr><td><code>MinimumTimeoutNFS</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   minimumTimeoutNFS 是用于 NFS 回收器的，用于设置 Pod 的最小 ActiveDeadlineSeconds。
   </p>
</td>
</tr>
<tr><td><code>PodTemplateFilePathNFS</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   podTemplateFilePathNFS 是一个 Pod 定义文件的路径，该文件将被用作 NFS PV 卷回收模板。
   </p>
</td>
</tr>
<tr><td><code>IncrementTimeoutNFS</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   incrementTimeoutNFS 提供给 NFS 清理器 Pod 的设置值，数据卷每增加 1 GiB，
   则需要向 Pod 中的 activeDeadlineSeconds 参数增加这里所给的秒数。
   </p>
</td>
</tr>
<tr><td><code>PodTemplateFilePathHostPath</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   podTemplateFilePathHostPath 是一个 Pod 定义文件的路径，该文件将被作为 HostPath PV 卷回收模板。
   此字段仅用于开发和测试场景，在多节点集群中无法正常工作。
   </p>
</td>
</tr>
<tr><td><code>MinimumTimeoutHostPath</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   minimumTimeoutHostPath 是用于 HostPath 回收器 Pod 的 activeDeadlineSeconds 属性值下限。
   此字段仅用于开发和测试场景，在多节点集群中无法正常工作。
   </p>
</td>
</tr>
<tr><td><code>IncrementTimeoutHostPath</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   incrementTimeoutHostPath 是提供给 HostPath 清理器 Pod 的配置值，
   HostPath 卷的尺寸每增加 1 GiB，则需要为 Pod 的 activeDeadlineSeconds 属性增加这里所给的秒数。
   回收器 Pod 的 activeDeadlineSeconds 属性值下限。
   </p>
</td>
</tr>
</tbody>
</table>

## `PodGCControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-PodGCControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

PodGCControllerConfiguration 包含描述 PodGCController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>TerminatedPodGCThreshold</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   terminatedPodGCThreshold 是提供给回收已终止 Pod 的垃圾收集器的，
   所设置的数字是在垃圾收集器开始删除某 Pod 之前可以存在的、已终止 Pod 的个数。
   如果 &lt;= 0，则禁用已终止的 Pod 垃圾收集器。
   </p>
</td>
</tr>
</tbody>
</table>

## `ReplicaSetControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-ReplicaSetControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

ReplicaSetControllerConfiguration 包含描述 ReplicaSetController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentRSSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentRSSyncs 是允许并发同步的 ReplicaSet 的数量。
   数量越大意味着副本管理响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `ReplicationControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-ReplicationControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

ReplicationControllerConfiguration 包含描述 ReplicationController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentRCSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentRCSyncs 是允许并发同步的 ReplicationController 数量。
   数量越大意味着副本管理响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `ResourceClaimControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-ResourceClaimControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

ResourceClaimControllerConfiguration 包含用于配置资源声明控制器的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
<p>

ConcurrentSyncs 指的是同时执行的操作数量
（例如删除 Pod、更新 ResourceClaim 状态等）。
数值越大，处理量越大，但 CPU（和网络）负载也越高。
</p>
<p>

默认值为 50。
</p>
</td>
</tr>
</tbody>
</table>

## `ResourceQuotaControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-ResourceQuotaControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

ResourceQuotaControllerConfiguration 包含描述 ResourceQuotaController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ResourceQuotaSyncPeriod</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/apis/meta/v1#Duration"><code>meta/v1.Duration</code></a>
</td>
<td>
   <p>

   resourceQuotaSyncPeriod 是系统中 Quota 使用状态的同步周期。
   </p>
</td>
</tr>
<tr><td><code>ConcurrentResourceQuotaSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentResourceQuotaSyncs 是允许并发同步的 ResourcQuota 数目。
   数量越大意味着配额管理响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `SAControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-SAControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

SAControllerConfiguration 包含描述 ServiceAccountController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ServiceAccountKeyFile</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   serviceAccountKeyFile 是包含 PEM 编码的用于签署服务帐户令牌的 RSA 私钥的文件名。
   </p>
</td>
</tr>
<tr><td><code>ConcurrentSATokenSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentSATokenSyncs 是将并发完成的服务帐户令牌同步操作的数量。
   </p>
</td>
</tr>
<tr><td><code>RootCAFile</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   rootCAFile 是根证书颁发机构将被包含在 ServiceAccount 的令牌 Secret 中。
   所提供的数据必须是一个有效的 PEM 编码的 CA 包。
   </p>
</td>
</tr>
</tbody>
</table>

## `StatefulSetControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-StatefulSetControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

StatefulSetControllerConfiguration 包含描述 StatefulSetController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentStatefulSetSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentStatefulSetSyncs 是允许并发同步的 StatefulSet 对象的数量。
   数字越大意味着 StatefulSet 响应越快，但 CPU（和网络）负载也越高。
   </p>
</td>
</tr>
</tbody>
</table>

## `TTLAfterFinishedControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-TTLAfterFinishedControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

TTLAfterFinishedControllerConfiguration 包含描述 TTLAfterFinishedController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentTTLSyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   concurrentTTLSyncs 是允许并发同步的 TTL-after-finished 收集器工作线程的数量。
   </p>
</td>
</tr>
</tbody>
</table>

## `ValidatingAdmissionPolicyStatusControllerConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-ValidatingAdmissionPolicyStatusControllerConfiguration}

**出现在：**

- [KubeControllerManagerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-KubeControllerManagerConfiguration)

<p>

ValidatingAdmissionPolicyStatusControllerConfiguration 包含描述 ValidatingAdmissionPolicyStatusController 的元素。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>ConcurrentPolicySyncs</code> <B>[必需]</B><br/>
<code>int32</code>
</td>
<td>
   <p>

   ConcurrentPolicySyncs 是允许并发同步的策略对象的数量。
   数字越大意味着类型检查越快，但 CPU（和网络）负载越高。
   默认值为 5。
   </p>
</td>
</tr>
</tbody>
</table>

## `VolumeConfiguration`     {#kubecontrollermanager-config-k8s-io-v1alpha1-VolumeConfiguration}

**出现在：**

- [PersistentVolumeBinderControllerConfiguration](#kubecontrollermanager-config-k8s-io-v1alpha1-PersistentVolumeBinderControllerConfiguration)

<p>

VolumeConfiguration 包含<em>所有</em>用于配置各个卷插件的所有参数。
从这个配置中，控制器管理器可执行文件将创建许多 volume.VolumeConfig 的实例。
每个只包含该插件所需的配置，然后将其传递给相应的插件。
控制器管理器可执行文件是代码中唯一知道支持哪些插件以及每个插件对应哪些标志的部分。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>EnableHostPathProvisioning</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   enableHostPathProvisioning 在没有云驱动的情况下允许制备 HostPath PV。
   此特性用来测试和开发 PV 卷制备特性。HostPath 配置完全不受支持，在多节点集群中无法工作，
   除了测试或开发之外不应该用于任何其他用途。
   </p>
</td>
</tr>
<tr><td><code>EnableDynamicProvisioning</code> <B>[必需]</B><br/>
<code>bool</code>
</td>
<td>
   <p>

   enableDynamicProvisioning 在支持动态配置的环境中运行时允许制备新卷。默认为 true。
   </p>
</td>
</tr>
<tr><td><code>PersistentVolumeRecyclerConfiguration</code> <B>[必需]</B><br/>
<a href="#kubecontrollermanager-config-k8s-io-v1alpha1-PersistentVolumeRecyclerConfiguration"><code>PersistentVolumeRecyclerConfiguration</code></a>
</td>
<td>
   <p>

   persistentVolumeRecyclerConfiguration 保存持久卷插件的配置。
   </p>
</td>
</tr>
<tr><td><code>FlexVolumePluginDir</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
   <p>

   volumePluginDir 是一个完整路径，FlexVolume 插件在这一目录中搜索额外的第三方卷插件。
   </p>
</td>
</tr>
</tbody>
</table>
