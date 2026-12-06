> 来源：Redis 官方文档（英文）
> 原文路径：commands/cf.count.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns an estimation of the number of times a given item was added to a cuckoo filter.

If you just want to check that a given item was added to a cuckoo filter, use [`CF.EXISTS`](/content/commands/cf.exists.md).

## Required arguments

key

is key name for a cuckoo filter.

item

is an item to check.

## Examples

redis> CF.INSERT cf ITEMS item1 item2 item2
1) (integer) 1
2) (integer) 1
3) (integer) 1
redis> CF.COUNT cf item1
(integer) 1
redis> CF.COUNT cf item2
(integer) 2

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](/content/develop/reference/protocol-spec.md#integers), where a positive value is an estimation of the number of times `item` was added to the filter. An overestimation is possible, but not an underestimation. `0` means that `key` does not exist or that `item` had not been added to the filter. See the note in [`CF.DEL`](/content/commands/cf.del.md).
* [Simple error](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments or wrong key type.

-tab-sep-

One of the following:
* [Integer reply](/content/develop/reference/protocol-spec.md#integers), where a positive value is an estimation of the number of times `item` was added to the filter. An overestimation is possible, but not an underestimation. `0` means that `key` does not exist or that `item` had not been added to the filter. See the note in [`CF.DEL`](/content/commands/cf.del.md).
* [Simple error](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments or wrong key type.
