> 来源：Redis 官方文档（英文）
> 原文路径：commands/zremrangebyrank.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Removes all elements in the sorted set stored at `key` with rank between `start`
and `stop`.
Both `start` and `stop` are `0` -based indexes with `0` being the element with
the lowest score.
These indexes can be negative numbers, where they indicate offsets starting at
the element with the highest score.
For example: `-1` is the element with the highest score, `-2` the element with
the second highest score and so forth.

## Required arguments

key

The name of the key that holds the sorted set.

start

The start index, zero-based. Negative values count from the end of the sorted set (`-1` is the member with the highest score).

stop

The stop index, zero-based and inclusive. Negative values count from the end of the sorted set.

## Examples

redis> ZADD myzset 1 "one"
(integer) 1
redis> ZADD myzset 2 "two"
(integer) 1
redis> ZADD myzset 3 "three"
(integer) 1
redis> ZREMRANGEBYRANK myzset 0 1
(integer) 2
redis> ZRANGE myzset 0 -1 WITHSCORES
1) "three"
2) "3"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of members removed.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): Number of members removed.
