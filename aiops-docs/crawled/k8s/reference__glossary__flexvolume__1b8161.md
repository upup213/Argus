> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/glossary/flexvolume.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

FlexVolume 是一个已弃用的接口，用于创建树外卷插件。

是一个更新的接口，它解决了 FlexVolume 的一些问题。

FlexVolume 允许用户编写自己的驱动程序，并在 Kubernetes 中加入对用户自己的数据卷的支持。
FlexVolume 驱动程序的二进制文件和依赖项必须安装在主机上。
这需要 root 权限。如果可能的话，SIG Storage 建议实现
 驱动程序，
因为它解决了 FlexVolume 的限制。

* [Kubernetes 文档中的 FlexVolume](/zh-cn/docs/concepts/storage/volumes/#flexvolume)
* [更多关于 FlexVolume 的信息](https://github.com/kubernetes/community/blob/main/contributors/devel/sig-storage/flexvolume.md)
* [存储供应商的卷插件 FAQ](https://github.com/kubernetes/community/blob/main/sig-storage/volume-plugin-faq.md)
