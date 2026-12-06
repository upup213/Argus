> 来源：Redis 官方文档（英文）
> 原文路径：commands/zpopmax.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Removes and returns up to `count` members with the highest scores in the sorted
set stored at `key`.

When left unspecified, the default value for `count` is 1. Specifying a `count`
value that is higher than the sorted set's cardinality will not produce an
error. When returning multiple elements, the one with the highest score will
be the first, followed by the elements with lower scores.

## Required arguments

key

The name of the key that holds the sorted set.

## Optional arguments

count

The number of members to pop. Without it, a single member is popped.

## Examples

redis> ZADD myzset 1 "one"
(integer) 1
redis> ZADD myzset 2 "two"
(integer) 1
redis> ZADD myzset 3 "three"
(integer) 1
redis> ZPOPMAX myzset
1) "three"
2) "3"

## Redis Software and Redis Cloud compatibility

## Return information

* [Array reply](../../develop/reference/protocol-spec#arrays): a list of popped elements and scores.

-tab-sep-

* [Array reply](../../develop/reference/protocol-spec#arrays): a list of popped elements and scores.
