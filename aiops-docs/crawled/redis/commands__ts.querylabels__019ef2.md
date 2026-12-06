> 来源：Redis 官方文档（英文）
> 原文路径：commands/ts.querylabels.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Get all label names, or all values of a given label, for the time series matching a filter list (or all series when no filter is given).

[Examples](#examples)

## Required arguments

LABELS | VALUES label

selects what the command returns:

  - `LABELS` - returns the set of distinct label names used by the matching time series.
  - `VALUES label` - returns the set of distinct values of `label` used by the matching time series. The result is empty (not an error) when `label` does not exist or when no matching series carries it.

Each name or value appears at most once, regardless of how many series it belongs to. The order of the results is not defined.

## Optional arguments

FILTER filterExpr [filterExpr ...]

restricts the command to the time series whose labels and label values match all of the filter expressions. When `FILTER` is omitted, the command considers all indexed time series.

## Examples

List labels and label values for a set of sensors

Create a set of sensors to measure temperature and humidity in your study and kitchen.

```
redis> TS.CREATE telemetry:study:temperature LABELS room study type temperature
OK
redis> TS.CREATE telemetry:study:humidity LABELS room study type humidity
OK
redis> TS.CREATE telemetry:kitchen:temperature LABELS room kitchen type temperature
OK
redis> TS.CREATE telemetry:kitchen:humidity LABELS room kitchen type humidity
OK
```

Retrieve the label names used by the time series located in the kitchen.

```
redis> TS.QUERYLABELS LABELS FILTER room=kitchen
1) "room"
2) "type"
```

Retrieve the distinct values of the `type` label across all time series.

```
redis> TS.QUERYLABELS VALUES type
1) "humidity"
2) "temperature"
```

## Details

### Access control

Unlike [`TS.QUERYINDEX`](/content/commands/ts.queryindex.md), which lists every matching key whether or not the user has read access to it, `TS.QUERYLABELS` silently omits the time series that the user is not allowed to read. Label names and values that belong only to unreadable series do not appear in the result.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array reply](/content/develop/reference/protocol-spec.md#arrays) where each element is a [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings): a label name (with `LABELS`) or a label value (with `VALUES`). The array is empty if no time series matches the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid subtype, missing label after `VALUES`, or invalid filter expression.

-tab-sep-

One of the following:
* [Set reply](/content/develop/reference/protocol-spec.md#sets) where each element is a [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings): a label name (with `LABELS`) or a label value (with `VALUES`). The set is empty if no time series matches the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid subtype, missing label after `VALUES`, or invalid filter expression.

## See also

[`TS.QUERYINDEX`](/content/commands/ts.queryindex.md) | [`TS.CREATE`](/content/commands/ts.create.md) | [`TS.MGET`](/content/commands/ts.mget.md) | [`TS.MRANGE`](/content/commands/ts.mrange.md)

## Related topics

[RedisTimeSeries](/content/develop/data-types/timeseries/_index.md)
