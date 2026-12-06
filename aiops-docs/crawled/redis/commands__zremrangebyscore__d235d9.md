> 来源：Redis 官方文档（英文）
> 原文路径：commands/zremrangebyscore.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Removes all elements in the sorted set stored at `key` with a score between
`min` and `max` (inclusive).

## Required arguments

key

The name of the key that holds the sorted set.

min

The minimum score. The bound is inclusive unless prefixed with `(`. Use `-inf` for no lower bound.

max

The maximum score. The bound is inclusive unless prefixed with `(`. Use `+inf` for no upper bound.

## Examples

redis> ZADD myzset 1 "one"
(integer) 1
redis> ZADD myzset 2 "two"
(integer) 1
redis> ZADD myzset 3 "three"
(integer) 1
redis> ZREMRANGEBYSCORE myzset -inf (2
(integer) 1
redis> ZRANGE myzset 0 -1 WITHSCORES
1) "two"
2) "2"
3) "three"
4) "3"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of members removed.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): Number of members removed.
