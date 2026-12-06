> 来源：Redis 官方文档（英文）
> 原文路径：commands/bf.madd.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Adds one or more items to a Bloom filter.

This command is similar to [`BF.ADD`](/content/commands/bf.add.md), except that you can add more than one item.

This command is similar to [`BF.INSERT`](/content/commands/bf.insert.md), except that the error rate, capacity, and expansion cannot be specified.

## Required arguments

key

is key name for a Bloom filter to add the items to.

If `key` does not exist - a new Bloom filter is created with default error rate, capacity, and expansion (see [`BF.RESERVE`](/content/commands/bf.reserve.md)).

item...

One or more items to add.

## Examples

redis> BF.MADD bf item1 item2 item2
1) (integer) 1
2) (integer) 1
3) (integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array reply](/content/develop/reference/protocol-spec.md#arrays) where each element is either
  * an [integer reply](/content/develop/reference/protocol-spec.md#integers), where `1` means that the item has been added successfully, and `0` means there's a probability that the item was already added to the filter.
  * a [simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) when the item cannot be added because the filter is full.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, key not found, wrong key type, or when the filter is full.

-tab-sep-

One of the following:
* [Array reply](/content/develop/reference/protocol-spec.md#arrays) where each element is either
  * a [boolean reply](/content/develop/reference/protocol-spec.md#booleans), where `true` means that the item has been added successfully, and `false` means there's a probability that the item was already added to the filter.
  * a [simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) when the item cannot be added because the filter is full.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, key not found, wrong key type, or when the filter is full.
