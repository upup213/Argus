> 来源：Redis 官方文档（英文）
> 原文路径：commands/armset.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Sets multiple index-value pairs in an array.

## Required arguments

key

The name of the key that holds the array.

data

One or more `index value` pairs. Each `index` is a zero-based integer specifying where to write, and each `value` is the string to store at that position. Pairs may be non-contiguous and in any order.

## Examples

redis> ARMSET myarray 0 "alpha" 5 "beta" 100 "gamma"
(integer) 3
redis> ARGET myarray 0
"alpha"
redis> ARGET myarray 5
"beta"
redis> ARGET myarray 100
"gamma"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): Number of new slots that were set (previously empty).

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): Number of new slots that were set (previously empty).
