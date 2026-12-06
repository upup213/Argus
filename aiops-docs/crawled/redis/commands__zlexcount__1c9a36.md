> 来源：Redis 官方文档（英文）
> 原文路径：commands/zlexcount.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

When all the elements in a sorted set are inserted with the same score, in order to force lexicographical ordering, this command returns the number of elements in the sorted set at `key` with a value between `min` and `max`.

The `min` and `max` arguments have the same meaning as described for
[`ZRANGEBYLEX`](/content/commands/zrangebylex.md).

Note: the command has a complexity of just O(log(N)) because it uses elements ranks (see [`ZRANK`](/content/commands/zrank.md)) to get an idea of the range. Because of this there is no need to do a work proportional to the size of the range.

## Required arguments

key

The name of the key that holds the sorted set.

min

The minimum member, compared lexicographically. Prefix with `[` for an inclusive bound or `(` for an exclusive bound; use `-` for the lowest possible value.

max

The maximum member, compared lexicographically. Prefix with `[` for an inclusive bound or `(` for an exclusive bound; use `+` for the highest possible value.

## Examples

redis> ZADD myzset 0 a 0 b 0 c 0 d 0 e
(integer) 5
redis> ZADD myzset 0 f 0 g
(integer) 2
redis> ZLEXCOUNT myzset - +
(integer) 7
redis> ZLEXCOUNT myzset [b [f
(integer) 5

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of members in the specified score range.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of members in the specified score range.
