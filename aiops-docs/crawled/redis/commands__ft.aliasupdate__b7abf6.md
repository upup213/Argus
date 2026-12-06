> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.aliasupdate.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Add an alias to an index. If the alias is already associated with another
index, FT.ALIASUPDATE removes the alias association with the previous index.

[Examples](#examples)

## Required arguments

alias index

is alias to be added to an index.

## Examples

Update an index alias

Update the alias of an index.

127.0.0.1:6379> FT.ALIASUPDATE alias idx
OK

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: index does not exist.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: index does not exist.

## See also

[`FT.ALIASADD`](/content/commands/ft.aliasadd.md) | [`FT.ALIASDEL`](/content/commands/ft.aliasdel.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
