> 来源：Redis 官方文档（英文）
> 原文路径：commands/sunioncard.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Returns the cardinality of the union of the given sets. This is the count-only counterpart of [`SUNION`](/content/commands/sunion.md): it returns just the number of distinct elements in the union, not the members themselves.

## Required arguments

numkeys

The number of keys that follow.

key [key ...]

One or more set keys to union.

## Optional arguments

APPROX

Return an approximate cardinality instead of an exact count.

LIMIT limit

Stop counting once the cardinality reaches `limit`. `0` (the default) means no limit.

## Examples

redis> SADD key1 "a"
(integer) 1
redis> SADD key1 "b"
(integer) 1
redis> SADD key1 "c"
(integer) 1
redis> SADD key2 "c"
(integer) 1
redis> SADD key2 "d"
(integer) 1
redis> SADD key2 "e"
(integer) 1
redis> SUNION key1 key2
1) "a"
2) "c"
3) "d"
4) "b"
5) "e"
redis> SUNIONCARD 2 key1 key2
(integer) 5
redis> SUNIONCARD 2 key1 key2 LIMIT 3
(integer) 3

## Details

Keys that do not exist are considered to be empty sets.

When provided with the optional `LIMIT` argument (which defaults to `0`, meaning unlimited), if the union cardinality reaches `limit` partway through the computation, the command stops and returns `limit` as the cardinality. This ensures a significant speedup for queries where the limit is lower than the actual union cardinality. `LIMIT` works in both exact and approximate modes.

### Approximate cardinality

By default, `SUNIONCARD` returns the exact union cardinality. With the `APPROX` option, it instead uses [HyperLogLog](/content/develop/data-types/probabilistic/hyperloglogs.md) internally to estimate the cardinality with a standard error of about 0.81%, without materializing the full union. This is useful for very large unions, where computing an exact count is expensive in both time and memory.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting union.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting union.

## See also

[`SUNION`](/content/commands/sunion.md) | [`SUNIONSTORE`](/content/commands/sunionstore.md)

## Related topics

- [Redis sets](/content/develop/data-types/sets.md)
- [Multi-key operations](/content/develop/using-commands/multi-key-operations.md)
