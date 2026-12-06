> 来源：Redis 官方文档（英文）
> 原文路径：commands/cluster-getkeysinslot.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The command returns key names stored on the contacted node that hash to the specified `slot`. Use the `count` argument to limit the number of keys returned, which lets you process keys in batches.

This command is mainly used when you reshard cluster slots from one node to another. For details, see the [Redis Cluster specification](/content/operate/oss_and_stack/reference/cluster-spec.md) or the appendix in the [`CLUSTER SETSLOT`](/content/commands/cluster-setslot.md) documentation.

> [!NOTE]
> During atomic slot migration operations (available since Redis 8.4.0), keys being imported or trimmed will be filtered out from the results.

## Required arguments

slot

The hash slot to return key names from.

count

The maximum number of key names to return.

## Examples

```
> CLUSTER GETKEYSINSLOT 7000 3
1) "key_39015"
2) "key_89793"
3) "key_92937"
```

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): an array with up to count elements.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): an array with up to count elements.
