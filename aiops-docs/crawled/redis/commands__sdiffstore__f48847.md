> 来源：Redis 官方文档（英文）
> 原文路径：commands/sdiffstore.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

This command is equal to [`SDIFF`](/content/commands/sdiff.md), but instead of returning the resulting set, it
is stored in `destination`.

If `destination` already exists, it is overwritten.

## Required arguments

destination

The key to store the resulting set in.

key [key ...]

One or more set keys. The difference is the members of the first set that are not present in any of the subsequent sets.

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
redis> SDIFFSTORE key key1 key2
(integer) 2
redis> SMEMBERS key
1) "a"
2) "b"

## Details

Members keep the expiration they have in the first set. See [set member expiration](/content/develop/data-types/sets.md#member-expiration).

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting set.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting set.

## See also

[`SDIFF`](/content/commands/sdiff.md) | [`SDIFFCARD`](/content/commands/sdiffcard.md)
