> 来源：Redis 官方文档（英文）
> 原文路径：commands/zcard.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the sorted set cardinality (number of elements) of the sorted set stored
at `key`.

## Required arguments

key

The name of the key that holds the sorted set.

## Examples

redis> ZADD myzset 1 "one"
(integer) 1
redis> ZADD myzset 2 "two"
(integer) 1
redis> ZCARD myzset
(integer) 2

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the cardinality (number of members) of the sorted set, or 0 if the key doesn't exist.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the cardinality (number of members) of the sorted set, or 0 if the key doesn't exist.
