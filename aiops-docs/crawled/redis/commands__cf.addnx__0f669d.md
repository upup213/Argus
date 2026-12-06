> 来源：Redis 官方文档（英文）
> 原文路径：commands/cf.addnx.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Adds an item to a cuckoo filter if the item does not exist.

This command is similar to the combination of [`CF.EXISTS`](/content/commands/cf.exists.md) and [`CF.ADD`](/content/commands/cf.add.md). It does not add an item into the filter if its fingerprint already exists.

Notes:

- This command is slower than [`CF.ADD`](/content/commands/cf.add.md) because it first checks whether the item exists.
- Since [`CF.EXISTS`](/content/commands/cf.exists.md) can result in false positive, `CF.ADDNX` may not add an item because it is supposedly already exist, which may be wrong.

## Required arguments

key

is key name for a cuckoo filter to add items to.

If `key` does not exist - a new cuckoo filter is created.

item

is an item to add.

## Examples

redis> CF.ADDNX cf item
(integer) 1
redis> CF.ADDNX cf item
(integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](/content/develop/reference/protocol-spec.md#integers): `1` for successfully adding an item to the filter or `0` if the item's fingerprint already exists in the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when the filter is full.

-tab-sep-

One of the following:
* [Boolean reply](/content/develop/reference/protocol-spec.md#booleans): `true` for successfully adding an item to the filter or `false` if the item's fingerprint already exists in the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when the filter is full.
