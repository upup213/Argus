> 来源：Redis 官方文档（英文）
> 原文路径：commands/zrangestore.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

This command is like [`ZRANGE`](/content/commands/zrange.md), but stores the result in the `` destination key.

## Required arguments

dst

The key to store the resulting sorted set in.

src

The source sorted-set key.

min

The start of the range. By default a zero-based index (negatives count from the end); a score bound with `BYSCORE`; or a lexicographical bound with `BYLEX`.

max

The end of the range, inclusive. Interpreted the same way as `min`.

## Optional arguments

BYSCORE | BYLEX

Interpret the range as a score range (`BYSCORE`) or a lexicographical range (`BYLEX`) instead of an index range.

REV

Reverse the ordering so results are returned from high to low.

LIMIT offset count

Skip `offset` matching members and return up to `count` of them. Requires `BYSCORE` or `BYLEX`. A negative `count` returns all remaining members.

## Examples

redis> ZADD srczset 1 "one" 2 "two" 3 "three" 4 "four"
(integer) 4
redis> ZRANGESTORE dstzset srczset 2 -1
(integer) 2
redis> ZRANGE dstzset 0 -1
1) "three"
2) "four"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting sorted set.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of elements in the resulting sorted set.
