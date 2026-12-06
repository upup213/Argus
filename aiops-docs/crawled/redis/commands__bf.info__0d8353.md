> 来源：Redis 官方文档（英文）
> 原文路径：commands/bf.info.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns information about a Bloom filter.

## Required arguments

key

is key name for a Bloom filter.

## Optional arguments

CAPACITY

Return the number of unique items that can be stored in this Bloom filter before scaling would be required (including already added items).

SIZE

Return the memory size: number of bytes allocated for this Bloom filter.

FILTERS

Return the number of sub-filters.

ITEMS

Return the number of items that were added to this Bloom filter and detected as unique (items that caused at least one bit to be set in at least one sub-filter).

EXPANSION

Return the expansion rate.

## Examples

redis> BF.ADD bf1 observation1
(integer) 1
redis> BF.INFO bf1
 1) Capacity
 2) (integer) 100
 3) Size
 4) (integer) 240
 5) Number of filters
 6) (integer) 1
 7) Number of items inserted
 8) (integer) 1
 9) Expansion rate
10) (integer) 2
redis> BF.INFO bf1 CAPACITY
1) (integer) 100

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* A singleton [array reply](/content/develop/reference/protocol-spec.md#arrays) with an [integer](/content/develop/reference/protocol-spec.md#integers) representing the value of the requested property.
* An [array reply](/content/develop/reference/protocol-spec.md#arrays) with [simple string](/content/develop/reference/protocol-spec.md#simple-strings) and [integer](/content/develop/reference/protocol-spec.md#integers) pairs.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when the key does not exist.

-tab-sep-

One of the following:
* [Map reply](/content/develop/reference/protocol-spec.md#maps) with [simple string](/content/develop/reference/protocol-spec.md#simple-strings) and [integer](/content/develop/reference/protocol-spec.md#integers) pairs.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when the key does not exist.
