> 来源：Redis 官方文档（英文）
> 原文路径：commands/lset.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Sets the list element at `index` to `element`.
For more information on the `index` argument, see [`LINDEX`](/content/commands/lindex.md).

An error is returned for out of range indexes.

## Required arguments

key

The name of the key that holds the list.

index

The zero-based index of the element to set. Negative indexes count from the tail.

element

The new value.

## Examples

redis> RPUSH mylist "one"
(integer) 1
redis> RPUSH mylist "two"
(integer) 2
redis> RPUSH mylist "three"
(integer) 3
redis> LSET mylist 0 "four"
OK
redis> LSET mylist -2 "five"
OK
redis> LRANGE mylist 0 -1
1) "four"
2) "five"
3) "three"

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
