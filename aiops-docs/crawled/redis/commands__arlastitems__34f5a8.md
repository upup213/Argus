> 来源：Redis 官方文档（英文）
> 原文路径：commands/arlastitems.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the most recently inserted elements.

## Required arguments

key

The name of the key that holds the array.

count

The maximum number of most recently inserted elements to return. If the array contains fewer elements than `count`, all elements are returned.

## Optional arguments

REV

When present, returns elements in reverse chronological order (most recent first) instead of the default oldest-first order.

## Examples

redis> ARINSERT log "first"
(integer) 0
redis> ARINSERT log "second"
(integer) 1
redis> ARINSERT log "third"
(integer) 2
redis> ARLASTITEMS log 2
1) "second"
2) "third"
redis> ARLASTITEMS log 2 REV
1) "third"
2) "second"

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays)

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays)
