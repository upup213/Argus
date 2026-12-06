> 来源：Redis 官方文档（英文）
> 原文路径：commands/ts.queryindex.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Get all time series keys matching a filter list. Note: all matching keys will be listed, whether or not the user has read access.

[Examples](#examples)

## Required arguments

filterExpr...

filters time series based on their labels and label values.

Note: The `QUERYINDEX` command cannot be part of a transaction when running on a Redis cluster.

## Examples

Find keys by location and sensor type

Create a set of sensors to measure temperature and humidity in your study and kitchen.

redis> TS.CREATE telemetry:study:temperature LABELS room study type temperature
OK
redis> TS.CREATE telemetry:study:humidity LABELS room study type humidity
OK
redis> TS.CREATE telemetry:kitchen:temperature LABELS room kitchen type temperature
OK
redis> TS.CREATE telemetry:kitchen:humidity LABELS room kitchen type humidity
OK

Retrieve keys of all time series representing sensors located in the kitchen.

redis> TS.QUERYINDEX room=kitchen
1) "telemetry:kitchen:humidity"
2) "telemetry:kitchen:temperature"

To retrieve the keys of all time series representing sensors that measure temperature, use this query:

redis> TS.QUERYINDEX type=temperature
1) "telemetry:kitchen:temperature"
2) "telemetry:study:temperature"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array reply](/content/develop/reference/protocol-spec.md#arrays) where each element is a [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings): a time series key. The array is empty if no time series matches the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid filter expression.

-tab-sep-

One of the following:
* [Set reply](/content/develop/reference/protocol-spec.md#sets) where each element is a [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings): a time series key. The set is empty if no time series matches the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid filter expression.

## See also

[`TS.CREATE`](/content/commands/ts.create.md) | [`TS.MRANGE`](/content/commands/ts.mrange.md) | [`TS.MREVRANGE`](/content/commands/ts.mrevrange.md) | [`TS.MGET`](/content/commands/ts.mget.md)

## Related topics

[RedisTimeSeries](/content/develop/data-types/timeseries/_index.md)
