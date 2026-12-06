> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/2.0.0/when-to-use.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

RDI is designed to support apps that must use a disk-based database as the system of record
but must also be fast and scalable. This is a common requirement for mobile and web
apps with a rapidly-growing number of users; the performance of the main database is fine at first
but it will soon struggle to handle the increasing demand without a cache.

## Guidelines for using RDI

Use the information in the sections below to determine whether RDI is a good fit for your architecture.

```decision-tree
```

> [!NOTE]
> The throughput and data-size limits above apply to the
> [Flink processor](/content/integrate/redis-data-integration/2.0.0/architecture/classic-vs-flink.md),
> which RDI 1.18.0 introduced and which is the default processor from RDI 2.0.0.
> The classic processor supports about half of each limit.

### Decision tree for using RDI

Use the decision tree below to determine whether RDI is a good fit for your architecture:
