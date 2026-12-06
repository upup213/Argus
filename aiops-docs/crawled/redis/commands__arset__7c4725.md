> 来源：Redis 官方文档（英文）
> 原文路径：commands/arset.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Sets one or more contiguous values starting at an index in an array.

## Required arguments

key

The name of the key that holds the array.

index

The zero-based integer index at which to start writing. When multiple values are provided, they are stored at consecutive indices starting from `index`.

value

One or more string values to store at consecutive indices beginning at `index`. The number of new (previously empty) slots filled is returned.

## Examples

redis> ARSET myarray 0 "hello"
(integer) 1
redis> ARGET myarray 0
"hello"
redis> ARSET myarray 2 "a" "b" "c"
(integer) 3
redis> ARGET myarray 2
"a"
redis> ARGET myarray 4
"c"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): Number of new slots that were set (previously empty).

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): Number of new slots that were set (previously empty).
