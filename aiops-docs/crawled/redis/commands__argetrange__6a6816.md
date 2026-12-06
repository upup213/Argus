> 来源：Redis 官方文档（英文）
> 原文路径：commands/argetrange.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Gets values in a range of indices.

## Required arguments

key

The name of the key that holds the array.

start

The zero-based integer index of the first element to return. If `start` is greater than `end`, elements are returned in reverse index order.

end

The zero-based integer index of the last element to return (inclusive). If `end` is less than `start`, elements are returned in reverse index order.

## Examples

redis> ARMSET myarray 0 "a" 1 "b" 3 "d"
(integer) 3
redis> ARGETRANGE myarray 0 3
1) "a"
2) "b"
3) (nil)
4) "d"
redis> ARGETRANGE myarray 3 0
1) "d"
2) (nil)
3) "b"
4) "a"

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays)

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays)
