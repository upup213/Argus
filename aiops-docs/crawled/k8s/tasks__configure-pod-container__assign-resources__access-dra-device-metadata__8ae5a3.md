> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/configure-pod-container/assign-resources/access-dra-device-metadata.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本页面展示如何从使用动态资源分配（DRA）的容器中访问
[设备元数据](/zh-cn/docs/concepts/resource-management/dynamic-resource-allocation/dra-observability/#device-metadata)。
设备元数据让工作负载能够发现有关已分配设备的信息（如设备属性或网络接口详细信息），
具体方式是在容器内的已知路径读取 JSON 文件。

在阅读本页面之前，你应该熟悉
[动态资源分配（DRA）](/zh-cn/docs/concepts/resource-management/dynamic-resource-allocation/)
以及如何[为工作负载分配设备](/zh-cn/docs/tasks/configure-pod-container/assign-resources/allocate-devices-dra/)。

##

* 确保集群管理员已安装配置了 DRA、挂接了设备并安装了驱动程序。
  更多信息请参阅[在集群中设置 DRA](/zh-cn/docs/tasks/configure-pod-container/assign-resources/set-up-dra-cluster)。
* 确保集群中部署的 DRA 驱动程序支持设备元数据。
  使用 [DRA kubelet 插件](https://pkg.go.dev/k8s.io/dynamic-resource-allocation/kubeletplugin)的驱动开发者，
  可通过 [`EnableDeviceMetadata`](https://pkg.go.dev/k8s.io/dynamic-resource-allocation/kubeletplugin#EnableDeviceMetadata)
  启用该支持，并且必须在所选版本中包含 `metadata.resource.k8s.io/v1beta1`。
  驱动还可以发出 `v1alpha1` 以兼容旧版使用方。

## 通过 ResourceClaim 访问设备元数据    {#access-metadata-resourceclaim}

当你使用直接引用的 ResourceClaim 来分配设备时，
设备元数据文件会出现在容器内的以下路径：

```
/var/run/kubernetes.io/dra-device-attributes/resourceclaims/<claimName>/<requestName>/<driverName>-metadata.json
```

1. 查看以下示例清单：

   此清单创建一个名为 `gpu-claim` 的 ResourceClaim，
   请求从 `gpu.example.com` DeviceClass 获取设备，以及一个读取设备元数据的 Pod。

2. 创建 ResourceClaim 和 Pod：

   ```shell
   kubectl apply -f https://k8s.io/examples/dra/dra-device-metadata-pod.yaml
   ```

3. Pod 运行后，查看容器日志以查看元数据：

   ```shell
   kubectl logs gpu-metadata-reader
   ```

   输出类似于：

   ```
   === DRA device metadata ===
   /var/run/kubernetes.io/dra-device-attributes/resourceclaims/gpu-claim/gpu/gpu.example.com-metadata.json
   {
     "kind": "DeviceMetadata",
     "apiVersion": "metadata.resource.k8s.io/v1beta1",
     ...
   }
   ```

4. 要检查完整的元数据文件，请在容器中执行命令：

   ```shell
   kubectl exec gpu-metadata-reader -- \
     cat /var/run/kubernetes.io/dra-device-attributes/resourceclaims/gpu-claim/gpu/gpu.example.com-metadata.json
   ```

   元数据文件是一个 JSON 流。它包含驱动所选择的每个 API 版本对应的一个对象，
   顺序与驱动配置的顺序一致。驱动应将最新版本放在最前面。
   这些对象包含等价的设备元数据，因此该命令可能输出多个 JSON 对象。

   输出包含设备属性，例如型号、驱动版本和设备 UUID。
   设备容量不属于元数据模式的一部分。
   参见[元数据模式](/zh-cn/docs/concepts/resource-management/dynamic-resource-allocation/dra-observability/#device-metadata-schema)。

## 通过 ResourceClaimTemplate 访问设备元数据    {#access-metadata-template}

当你使用 ResourceClaimTemplate 时，Kubernetes 会为每个 Pod 生成一个 ResourceClaim。
由于生成的 claim 名称不可预测，元数据文件出现在使用 Pod 的 claim 引用名称的路径中：

```
/var/run/kubernetes.io/dra-device-attributes/resourceclaimtemplates/<podClaimName>/<requestName>/<driverName>-metadata.json
```

`<podClaimName>` 对应 Pod 的 `spec.resourceClaims[]` 条目中的 `name` 字段。
JSON 元数据还包括一个 `podClaimName` 字段，用于记录此映射。

1. 查看以下示例清单：

   此清单创建一个 ResourceClaimTemplate 和一个 Pod。
   每个 Pod 获得自己生成的 ResourceClaim。元数据路径使用 Pod 的 claim 引用名称 `my-gpu`。

1. 创建 ResourceClaimTemplate 和 Pod：

   ```shell
   kubectl apply -f https://k8s.io/examples/dra/dra-device-metadata-template-pod.yaml
   ```

1. Pod 运行后，查看元数据：

   ```shell
   kubectl exec gpu-metadata-template-reader -- \
     cat /var/run/kubernetes.io/dra-device-attributes/resourceclaimtemplates/my-gpu/gpu/gpu.example.com-metadata.json
   ```

## 在应用程序中读取元数据    {#read-metadata-application}

### Go 应用程序

[`k8s.io/dynamic-resource-allocation/devicemetadata`](https://pkg.go.dev/k8s.io/dynamic-resource-allocation/evicemetadata)
包提供了用于读取元数据文件的现成函数。这些函数会自动完成版本协商，
对元数据流进行解码并转换为内部类型，因此你的代码无需手动检查版本，
即可在不同模式版本之间正常工作。它们会跳过 API 版本未知的对象，并返回第一个兼容的对象。

对于直接引用的 ResourceClaim：

```go
import "k8s.io/dynamic-resource-allocation/devicemetadata"

dm, err := devicemetadata.ReadResourceClaimMetadata("gpu-claim", "gpu")
```

对于模板生成的 claim（使用 Pod 的 claim 引用名称）：

```go
dm, err := devicemetadata.ReadResourceClaimTemplateMetadata("my-gpu", "gpu")
```

如果你知道特定的驱动程序名称，可以读取单个驱动程序的元数据文件：

```go
dm, err := devicemetadata.ReadResourceClaimMetadataWithDriverName("gpu.example.com", "gpu-claim", "gpu")
```

读取所有驱动信息的函数返回一个 `*metadata.DeviceMetadata`，
其中合并了请求与各设备的属性。接受驱动名称的函数则返回该驱动文件中的完整元数据对象。

这些读取辅助函数只解码元数据，不做校验。如需启用校验，请打开文件并使用
[`DecodeMetadataFromStream`](https://pkg.go.dev/k8s.io/dynamic-resource-allocation/devicemetadata#DecodeMetadataFromStream)：

```go
import (
       "encoding/json"
       "os"

       "k8s.io/dynamic-resource-allocation/api/metadata"
       "k8s.io/dynamic-resource-allocation/devicemetadata"
)

func readMetadata(path string) (*metadata.DeviceMetadata, error) {
       file, err := os.Open(path)
       if err != nil {
               return nil, err
       }
       defer file.Close()

       var deviceMetadata metadata.DeviceMetadata
       var validationErr error
       err = devicemetadata.DecodeMetadataFromStream(
               json.NewDecoder(file),
               &deviceMetadata,
               devicemetadata.DecodeMetadataWithValidationResult(&validationErr),
       )
       if err != nil {
               return nil, err
       }
       if validationErr != nil {
               return nil, validationErr
       }
       return &deviceMetadata, nil
}
```

解码与校验的结果相互独立。校验错误不会阻止解码器填充 `deviceMetadata`。
当元数据来自自定义驱动时，校验非常有用，因为 DRA kubelet 插件在写出对象之前不会对其进行校验。

使用其他语言编写的应用可以逐个解码 JSON 流中的对象，检查每个
`apiVersion`，跳过未知版本，并使用其支持的第一个版本。

## 清理    {#clean-up}

删除你创建的资源：

```shell
kubectl delete -f https://k8s.io/examples/dra/dra-device-metadata-pod.yaml
kubectl delete -f https://k8s.io/examples/dra/dra-device-metadata-template-pod.yaml
```

##

* [进一步了解 DRA 设备元数据](/zh-cn/docs/concepts/resource-management/dynamic-resource-allocation/dra-observability/#device-metadata)
* [使用 DRA 为工作负载分配设备](/zh-cn/docs/tasks/configure-pod-container/assign-resources/allocate-devices-dra/)
* 有关设计的更多信息，请参阅
  [KEP-5304](https://github.com/kubernetes/enhancements/tree/master/keps/sig-node/5304-dra-attributes-downward-api)。
