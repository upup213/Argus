> 来源：Redis 官方文档（英文）
> 原文路径：commands/zcount.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the number of elements in the sorted set at `key` with a score between
`min` and `max`.

The `min` and `max` arguments have the same semantic as described for
[`ZRANGEBYSCORE`](/content/commands/zrangebyscore.md).

Note: the command has a complexity of just O(log(N)) because it uses elements ranks (see [`ZRANK`](/content/commands/zrank.md)) to get an idea of the range. Because of this there is no need to do a work proportional to the size of the range.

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
redis> ZCOUNT myzset -inf +inf
(integer) 3
redis> ZCOUNT myzset (1 3
(integer) 2

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of members in the specified score range.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of members in the specified score range.
