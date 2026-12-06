> 来源：Redis 官方文档（英文）
> 原文路径：commands/ardelrange.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Deletes elements in one or more ranges.

## Required arguments

key

The name of the key that holds the array.

range

One or more `start end` pairs, each defining an inclusive range of indices to delete. If `start` is greater than `end` for a given pair, the range is processed in ascending order regardless. Multiple pairs may overlap; each element is counted at most once.

## Examples

redis> ARMSET myarray 0 "a" 1 "b" 2 "c" 3 "d" 4 "e"
(integer) 5
redis> ARDELRANGE myarray 1 3
(integer) 3
redis> ARCOUNT myarray
(integer) 2
redis> ARGET myarray 0
"a"
redis> ARGET myarray 4
"e"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): Number of elements deleted.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): Number of elements deleted.
