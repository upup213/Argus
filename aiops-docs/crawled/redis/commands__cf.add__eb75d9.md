> 来源：Redis 官方文档（英文）
> 原文路径：commands/cf.add.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Adds an item to the cuckoo filter.

Cuckoo filters can contain the same item multiple times, and consider each addition as separate.
Use [`CF.ADDNX`](/content/commands/cf.addnx.md) to add an item only if it does not exist.

## Required arguments

key

is key name for a cuckoo filter to add the item to.

If `key` does not exist - a new cuckoo filter is created.

item

is an item to add.

## Complexity

O(n + i), where n is the number of `sub-filters` and i is `maxIterations`.
Adding items requires up to 2 memory accesses per `sub-filter`.
But as the filter fills up, both locations for an item might be full.
The filter attempts to `Cuckoo` swap items up to `maxIterations` times.

## Examples

redis> CF.ADD cf item1
(integer) 1
redis> CF.ADD cf item1
(integer) 1

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](/content/develop/reference/protocol-spec.md#integers): `1` for successfully adding an item to the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when the filter is full.

-tab-sep-

One of the following:
* [Boolean reply](/content/develop/reference/protocol-spec.md#booleans): `true` for successfully adding an item to the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when the filter is full.
