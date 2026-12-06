> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/administer-cluster/hardening-dra.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本页面展示集群管理员如何强化动态资源分配（DRA）的授权，
重点关注 `ResourceClaim` 状态更新的最小权限访问。

## 前提条件

-
- 集群中已配置动态资源分配。
- 你可以编辑 RBAC 资源并重启或上线 DRA 组件。

## 识别写入状态的 DRA 组件

记录哪些身份（通常为 ServiceAccount）在你的集群中更新 ResourceClaim 状态。
典型的写入者包括：

- kube-scheduler 或自定义分配控制器
- 节点本地 DRA 驱动程序
- 多节点 DRA 状态控制器

## 为合成子资源授予最小权限

从 Kubernetes v1.36 开始，DRA 状态更新除了需要 `resourceclaims/status` 外，
还需要合成子资源权限。

### 为调度器和分配控制器授予权限

应用允许绑定相关更新的角色：

```yaml
apiVersion: rbac.authorization.k8s.io/v1
kind: ClusterRole
metadata:
  name: dra-binding-updater
rules:
  - apiGroups: ["resource.k8s.io"]
    resources: ["resourceclaims/status"]
    verbs: ["get", "patch", "update"]
  - apiGroups: ["resource.k8s.io"]
    resources: ["resourceclaims/binding"]
    verbs: ["patch", "update"]
```

### 为节点本地驱动程序授予权限

为节点本地驱动程序使用节点感知的动词：

```yaml
apiVersion: rbac.authorization.k8s.io/v1
kind: ClusterRole
metadata:
  name: dra-node-driver-status-updater
rules:
  - apiGroups: ["resource.k8s.io"]
    resources: ["resourceclaims/status"]
    verbs: ["get", "patch", "update"]
  - apiGroups: ["resource.k8s.io"]
    resources: ["resourceclaims/driver"]
    verbs: ["associated-node:patch", "associated-node:update"]
    resourceNames: ["dra.example.com"]
```

### 仅在需要时为多节点控制器授予权限

仅对必须从任何节点更新的组件使用 `arbitrary-node:*`：

```yaml
apiVersion: rbac.authorization.k8s.io/v1
kind: ClusterRole
metadata:
  name: dra-multinode-status-updater
rules:
  - apiGroups: ["resource.k8s.io"]
    resources: ["resourceclaims/status"]
    verbs: ["get", "patch", "update"]
  - apiGroups: ["resource.k8s.io"]
    resources: ["resourceclaims/driver"]
    verbs: ["arbitrary-node:patch", "arbitrary-node:update"]
    resourceNames: ["dra.example.com"]
```

## 将角色绑定到明确身份

为每个组件身份创建 `ClusterRoleBinding` 对象，
并避免在不相关的 DRA 组件之间共享宽泛的角色。

尽可能使用 `resourceNames` 限制 `resourceclaims/driver` 规则，
以便身份只能写入其操作的特定 DRA 驱动程序的状态。

## 验证和监控

1. 验证每个身份只有所需的动词和子资源。
1. 确认上线后 DRA 状态更新正常工作。
1. 监视 API 服务器审计事件，查看被拒绝的 `resourceclaims/binding` 和
   `resourceclaims/driver` 请求。

## 接下来

- [强化指南 - 动态资源分配](/zh-cn/docs/concepts/security/hardening-guide/dynamic-resource-allocation/)
- [保护集群安全](/zh-cn/docs/tasks/administer-cluster/securing-a-cluster/)
- [授权](/zh-cn/docs/reference/access-authn-authz/authorization/)
