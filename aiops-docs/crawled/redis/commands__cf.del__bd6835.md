> 来源：Redis 官方文档（英文）
> 原文路径：commands/cf.del.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Deletes an item once from the filter.

If the item exists only once, it will be removed from the filter. If the item was added multiple times, it will still be present.

> [!NOTE]
> Never use this command to delete an item unless you are certain you've added the item to the filter. Deleting an item you didn't previously add may corrupt the filter and cause false negatives.

## Required arguments

key

is key name for a cuckoo filter.

item

is an item to delete.

## Complexity

O(n), where n is the number of `sub-filters`. Both alternative locations are
checked on all `sub-filters`.

## Examples

redis> CF.INSERT cf ITEMS item1 item2 item2
1) (integer) 1
2) (integer) 1
3) (integer) 1
redis> CF.DEL cf item1
(integer) 1
redis> CF.DEL cf item1
(integer) 0
redis> CF.DEL cf item2
(integer) 1
redis> CF.DEL cf item2
(integer) 1
redis> CF.DEL cf item2
(integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](/content/develop/reference/protocol-spec.md#integers) `1` for successfully deleting an item, or `0` if no such item was found in the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments or wrong key type.

-tab-sep-

One of the following:
* [Boolean reply](/content/develop/reference/protocol-spec.md#booleans) `true` for successfully deleting an item, or `false` if no such item was found in the filter.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments or wrong key type.
