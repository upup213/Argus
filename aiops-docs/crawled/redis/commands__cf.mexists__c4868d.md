> 来源：Redis 官方文档（英文）
> 原文路径：commands/cf.mexists.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Determines whether one or more items were added to a cuckoo filter.

This command is similar to [`CF.EXISTS`](/content/commands/cf.exists.md), except that more than one item can be checked.

## Required arguments

key

is key name for a cuckoo filter.

item...

One or more items to check.

## Examples

redis> CF.INSERT cf ITEMS item1 item2
1) (integer) 1
2) (integer) 1
redis> CF.MEXISTS cf item1 item2 item3
1) (integer) 1
2) (integer) 1
3) (integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* An [array](/content/develop/reference/protocol-spec.md#arrays) of [integers](/content/develop/reference/protocol-spec.md#integers), where each element corresponds to an item in the request. A value of `1` means the item was probably already added to the filter. A value of `0` means the item was definitely not added, `key` does not exist, or `key` contains a value of the wrong type.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if invalid arguments are passed.

-tab-sep-

One of the following:
* An [array](/content/develop/reference/protocol-spec.md#arrays) of [booleans](/content/develop/reference/protocol-spec.md#booleans), where each element corresponds to an item in the request. A value of `true` means the item was probably already added to the filter. A value of `false` means the item was definitely not added, `key` does not exist, or `key` contains a value of the wrong type.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if invalid arguments are passed.
