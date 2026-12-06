> 来源：Redis 官方文档（英文）
> 原文路径：commands/ardel.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Deletes elements at the specified indices in an array.

## Required arguments

key

The name of the key that holds the array.

index

One or more zero-based integer indices of the elements to delete. Deleting an index that does not exist counts as zero elements deleted and does not modify the array.

## Examples

redis> ARSET myarray 0 "a"
(integer) 1
redis> ARSET myarray 1 "b"
(integer) 1
redis> ARSET myarray 2 "c"
(integer) 1
redis> ARDEL myarray 1
(integer) 1
redis> ARGET myarray 1
(nil)
redis> ARDEL myarray 0 2
(integer) 2
redis> ARCOUNT myarray
(integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): Number of elements deleted.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): Number of elements deleted.
