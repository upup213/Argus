> 来源：Redis 官方文档（英文）
> 原文路径：commands/bf.add.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Adds an item to a Bloom filter.

This command is similar to [`BF.MADD`](/content/commands/bf.madd.md), except that only one item can be added.

## Required arguments

key

is key name for a Bloom filter to add the item to.

If `key` does not exist - a new Bloom filter is created with default error rate, capacity, and expansion (see [`BF.RESERVE`](/content/commands/bf.reserve.md)).

item

is an item to add.

## Examples

redis> BF.ADD bf item1
(integer) 1
redis> BF.ADD bf item1
(integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](/content/develop/reference/protocol-spec.md#integers): `1` for successfully adding an item, or `0` if there's a probability that the item was already added to the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when the filter is full.

-tab-sep-

One of the following:
* [Boolean reply](/content/develop/reference/protocol-spec.md#booleans): `true` for successfully adding an item, or `false` if there's a probability that the item was already added to the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when the filter is full.
