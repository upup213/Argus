> 来源：Redis 官方文档（英文）
> 原文路径：commands/vismember.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Check if an element exists in a vector set.

## Required arguments

key

is the name of the key that holds the vector set.

element

is the name of the element you want to check for membership.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): `0` if the element does not exist in the vector set, or the key does not exist. `1` if the element exists in the vector set.

-tab-sep-

[Boolean reply](../../develop/reference/protocol-spec#booleans): `false` if the element does not exist in the vector set, or the key does not exist. `true` if the element exists in the vector set.

## Related topics

- [Vector sets](/content/develop/data-types/vector-sets/_index.md)
