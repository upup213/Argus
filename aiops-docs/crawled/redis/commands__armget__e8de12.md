> 来源：Redis 官方文档（英文）
> 原文路径：commands/armget.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Gets values at multiple indices in an array.

## Required arguments

key

The name of the key that holds the array.

index

One or more zero-based integer indices of the elements to retrieve. The reply preserves the order of the requested indices and returns nil for any index that is not set.

## Examples

redis> ARMSET myarray 0 "a" 1 "b" 5 "c"
(integer) 3
redis> ARMGET myarray 0 1 5 3
1) "a"
2) "b"
3) "c"
4) (nil)

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays)

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays)
