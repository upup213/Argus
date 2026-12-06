> 来源：Redis 官方文档（英文）
> 原文路径：commands/zrevrangebyscore.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns all the elements in the sorted set at `key` with a score between `max`
and `min` (including elements with score equal to `max` or `min`).
In contrary to the default ordering of sorted sets, for this command the
elements are considered to be ordered from high to low scores.

The elements having the same score are returned in reverse lexicographical
order.

Apart from the reversed ordering, `ZREVRANGEBYSCORE` is similar to
[`ZRANGEBYSCORE`](/content/commands/zrangebyscore.md).

## Required arguments

key

The name of the key that holds the sorted set.

max

The maximum score. The bound is inclusive unless prefixed with `(`. Use `+inf` for no upper bound.

min

The minimum score. The bound is inclusive unless prefixed with `(`. Use `-inf` for no lower bound.

## Optional arguments

WITHSCORES

Also return the score of each member.

LIMIT offset count

Skip `offset` matching members and return up to `count` of them. A negative `count` returns all remaining members.

## Examples

redis> ZADD myzset 1 "one"
(integer) 1
redis> ZADD myzset 2 "two"
(integer) 1
redis> ZADD myzset 3 "three"
(integer) 1
redis> ZREVRANGEBYSCORE myzset +inf -inf
1) "three"
2) "two"
3) "one"
redis> ZREVRANGEBYSCORE myzset 2 1
1) "two"
2) "one"
redis> ZREVRANGEBYSCORE myzset 2 (1
1) "two"
redis> ZREVRANGEBYSCORE myzset (2 (1
(empty array)

## Redis Software and Redis Cloud compatibility

## Return information

* [Array reply](../../develop/reference/protocol-spec#arrays): a list of the members and, optionally, their scores in the specified score range.

-tab-sep-

* [Array reply](../../develop/reference/protocol-spec#arrays): a list of the members and, optionally, their scores in the specified score range.
