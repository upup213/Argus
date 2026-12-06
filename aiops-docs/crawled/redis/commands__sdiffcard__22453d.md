> 来源：Redis 官方文档（英文）
> 原文路径：commands/sdiffcard.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Returns the cardinality of the difference between the first set and all the successive sets. This is the count-only counterpart of [`SDIFF`](/content/commands/sdiff.md): it returns just the number of elements in the difference, not the members themselves.

## Required arguments

numkeys

The number of keys that follow.

key [key ...]

One or more set keys. The result counts the members of the first set that are not present in any of the subsequent sets.

## Optional arguments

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
redis> SDIFF key1 key2
1) "b"
2) "a"
redis> SDIFFCARD 2 key1 key2
(integer) 2
redis> SDIFFCARD 2 key1 key2 LIMIT 1
(integer) 1

## Details

Keys that do not exist are considered to be empty sets.

When provided with the optional `LIMIT` argument (which defaults to `0`, meaning unlimited), if the difference cardinality reaches `limit` partway through the computation, the command stops and returns `limit` as the cardinality. This ensures a significant speedup for queries where the limit is lower than the actual difference cardinality.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting difference.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting difference.

## See also

[`SDIFF`](/content/commands/sdiff.md) | [`SDIFFSTORE`](/content/commands/sdiffstore.md)

## Related topics

- [Redis sets](/content/develop/data-types/sets.md)
- [Multi-key operations](/content/develop/using-commands/multi-key-operations.md)
