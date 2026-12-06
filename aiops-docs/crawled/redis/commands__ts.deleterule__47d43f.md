> 来源：Redis 官方文档（英文）
> 原文路径：commands/ts.deleterule.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Delete a compaction rule

## Required arguments

sourceKey

is key name for the source time series.

destKey

is key name for destination (compacted) time series.

Note: This command does not delete the compacted series.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` when the compaction rule is deleted successfully.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, or when such rule does not exist.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` when the compaction rule is deleted successfully.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, or when such rule does not exist.

## See also

[`TS.CREATERULE`](/content/commands/ts.createrule.md)

## Related topics

[RedisTimeSeries](/content/develop/data-types/timeseries/_index.md)
