> 来源：Redis 官方文档（英文）
> 原文路径：commands/arlen.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the length of an array (max index + 1).

## Required arguments

key

The name of the key that holds the array.

## Examples

redis> ARSET myarray 0 "a"
(integer) 1
redis> ARSET myarray 5 "b"
(integer) 1
redis> ARLEN myarray
(integer) 6
redis> ARCOUNT myarray
(integer) 2

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): The length of the array (max index + 1), or 0 if key does not exist.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): The length of the array (max index + 1), or 0 if key does not exist.
