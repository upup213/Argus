> 来源：Redis 官方文档（英文）
> 原文路径：commands/sunionstore.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

This command is equal to [`SUNION`](/content/commands/sunion.md), but instead of returning the resulting set,
it is stored in `destination`.

If `destination` already exists, it is overwritten.

## Required arguments

destination

The key to store the resulting set in.

key [key ...]

One or more set keys to union.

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
redis> SUNIONSTORE key key1 key2
(integer) 5
redis> SMEMBERS key
1) "a"
2) "b"
3) "c"
4) "d"
5) "e"

## Details

Members keep their expirations in `destination`. When a member has an expiration in more than one source set, `destination` gets the one farthest in the future. Source sets in which the member has no expiration are ignored, so the member keeps an expiration if any source set gives it one. See [set member expiration](/content/develop/data-types/sets.md#member-expiration).

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting set.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): Number of the elements in the resulting set.

## See also

[`SUNION`](/content/commands/sunion.md) | [`SUNIONCARD`](/content/commands/sunioncard.md)
