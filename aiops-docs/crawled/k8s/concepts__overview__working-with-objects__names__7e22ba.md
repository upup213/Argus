> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/concepts/overview/working-with-objects/names.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

集群中的每一个都有一个[**名称**](#names)来标识在同类资源中的唯一性。

每个 Kubernetes 对象也有一个 [**UID**](#uids) 来标识在整个集群中的唯一性。

比如，在同一个[名字空间](/zh-cn/docs/concepts/overview/working-with-objects/namespaces/)
中只能有一个名为 `myapp-1234` 的 Pod，但是可以命名一个 Pod 和一个
Deployment 同为 `myapp-1234`。

对于用户提供的非唯一性的属性，Kubernetes
提供了[标签（Label）](/zh-cn/docs/concepts/overview/working-with-objects/labels/)和
[注解（Annotation）](/zh-cn/docs/concepts/overview/working-with-objects/annotations/)机制。

## 名称  {#names}

**名称在同一资源的所有
[API 版本](/zh-cn/docs/concepts/overview/kubernetes-api/#api-groups-and-versioning)中必须是唯一的。

Kubernetes 使用以下四个属性的组合唯一标识对象：
* **API 组**（例如 `apps`）
* **资源类型**（例如 `deployments`）
* **命名空间**（针对命名空间范围的资源）
* **名称**

虽然你可以通过不同的 API 版本（如 `v1` 或 `v1beta1`）访问资源，
但版本只是同一底层对象的不同表示。因为版本不是唯一标识的一部分，
所以不能通过使用不同的 API 版本在同一个命名空间中创建名称和资源类型相同的两个对象。

当对象所代表的是一个物理实体（例如代表一台物理主机的 Node）时，
如果在 Node 对象未被删除并重建的条件下，重新创建了同名的物理主机，
则 Kubernetes 会将新的主机看作是老的主机，这可能会带来某种不一致性。

当在资源创建请求中提供 `generateName` 而不是 `name` 时，服务器可能会生成一个名称。
使用 `generateName` 时，所提供的值将作为名称前缀，服务器会在其后附加一个生成的后缀。
即使名称是自动生成的，它仍可能与现有名称冲突，从而导致 HTTP 409 响应。
从 Kubernetes v1.31 及更高版本开始，这种情况发生的概率大大降低，
因为服务器会尝试最多 8 次生成唯一名称，然后才返回 HTTP 409 响应。

以下是比较常见的四种资源命名约束。

### DNS 子域名  {#dns-subdomain-names}

很多资源类型需要可以用作 DNS 子域名的名称。
DNS 子域名的定义可参见 [RFC 1123](https://tools.ietf.org/html/rfc1123)。
这一要求意味着名称必须满足如下规则：

- 不能超过 253 个字符
- 只能包含小写字母、数字，以及 '-' 和 '.'
- 必须以字母数字开头
- 必须以字母数字结尾

### RFC 1123 标签名    {#dns-label-names}

某些资源类型需要其名称遵循 [RFC 1123](https://tools.ietf.org/html/rfc1123)
所定义的 DNS 标签标准。也就是命名必须满足如下规则：

- 最多 63 个字符
- 只能包含小写字母、数字，以及 '-'
- 必须以字母开头
- 必须以字母数字结尾

当启用 `RelaxedServiceNameValidation` 特性门控时，
Service 对象名称可以以数字开头。

### RFC 1035 标签名   {#rfc-1035-label-names}

某些资源类型需要其名称遵循 [RFC 1035](https://tools.ietf.org/html/rfc1035)
所定义的 DNS 标签标准。也就是命名必须满足如下规则：

- 最多 63 个字符
- 只能包含小写字母、数字，以及 '-'
- 必须以字母开头
- 必须以字母数字结尾

尽管 RFC 1123 在技术上允许标签以数字开头，当前的 Kubernetes 实现要求
RFC 1035 和 RFC 1123 标签都以字母字符开头。例外情况是当为 Service 对象启用了
`RelaxedServiceNameValidation` 特性门控时，这允许 Service 名称以数字开头。

### 路径分段名称    {#path-segment-names}

某些资源类型要求名称能被安全地用作路径中的片段。
换句话说，其名称不能是 `.`、`..`，也不可以包含 `/` 或 `%` 这些字符。

下面是一个名为 `nginx-demo` 的 Pod 的配置清单：

```yaml
apiVersion: v1
kind: Pod
metadata:
  name: nginx-demo
spec:
  containers:
  - name: nginx
    image: nginx:1.14.2
    ports:
    - containerPort: 80
```

某些资源类型可能具有额外的命名约束。

## UID

Kubernetes UID 是全局唯一标识符（也叫 UUID）。
UUID 是标准化的，见 ISO/IEC 9834-8 和 ITU-T X.667。

##

* 进一步了解 Kubernetes
  [标签](/zh-cn/docs/concepts/overview/working-with-objects/labels/)和[注解](/zh-cn/docs/concepts/overview/working-with-objects/annotations/)。
* 参阅 [Kubernetes 标识符和名称](https://git.k8s.io/design-proposals-archive/architecture/identifiers.md)的设计文档。
