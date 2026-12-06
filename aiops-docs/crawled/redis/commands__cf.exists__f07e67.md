> 来源：Redis 官方文档（英文）
> 原文路径：commands/cf.exists.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Determines whether a given item was added to a cuckoo filter.

This command is similar to [`CF.MEXISTS`](/content/commands/cf.mexists.md), except that only one item can be checked.

## Required arguments

key

is key name for a cuckoo filter.

item

is an item to check.

## Examples

redis> CF.ADD cf item1
(integer) 1
redis> CF.EXISTS cf item1
(integer) 1
redis> CF.EXISTS cf item2
(integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](/content/develop/reference/protocol-spec.md#integers), where a value of `1` means the item was probably already added to the filter. A value of `0` means the item was definitely not added, `key` does not exist, or `key` contains a value of the wrong type.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if invalid arguments are passed.

-tab-sep-

One of the following:
* [Boolean reply](/content/develop/reference/protocol-spec.md#booleans), where a value of `true` means the item was probably already added to the filter. A value of `false` means the item was definitely not added, `key` does not exist, or `key` contains a value of the wrong type.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if invalid arguments are passed.
