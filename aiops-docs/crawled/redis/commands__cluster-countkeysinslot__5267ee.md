> 来源：Redis 官方文档（英文）
> 原文路径：commands/cluster-countkeysinslot.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the number of keys in the specified Redis Cluster hash slot. The
command only queries the local data set, so contacting a node
that is not serving the specified hash slot will always result in a count of
zero being returned.

> [!NOTE]
> During atomic slot migration operations (available since Redis 8.4.0), keys being imported or trimmed will be filtered out from the results.

## Required arguments

slot

The hash slot to count the keys in.

## Examples

```
> CLUSTER COUNTKEYSINSLOT 7000
(integer) 50341
```

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): The number of keys in the specified hash slot, or an error if the hash slot is invalid.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): The number of keys in the specified hash slot, or an error if the hash slot is invalid.
