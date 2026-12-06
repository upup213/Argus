> 来源：Redis 官方文档（英文）
> 原文路径：commands/arinfo.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns metadata about an array.

## Required arguments

key

The name of the key that holds the array.

## Optional arguments

FULL

When present, includes per-slice statistics in the reply: the number of dense and sparse slices and their average sizes and fill rates. Raises the complexity from O(1) to O(N) where N is the number of slices.

## Examples

redis> ARMSET myarray 0 "a" 1 "b" 100 "c"
(integer) 3
redis> ARINSERT myarray "d"
(integer) 0
redis> ARINFO myarray
 1) "count"
 2) (integer) 3
 3) "len"
 4) (integer) 101
 5) "next-insert-index"
 6) (integer) 1
 7) "slices"
 8) (integer) 1
 9) "directory-size"
10) (integer) 1
11) "super-dir-entries"
12) (integer) 0
13) "slice-size"
14) (integer) 4096

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays)

-tab-sep-

[Map reply](../../develop/reference/protocol-spec#maps)
