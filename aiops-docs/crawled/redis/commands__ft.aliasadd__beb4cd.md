> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.aliasadd.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Add an alias to an index

[Examples](#examples)

## Required arguments

alias index

is alias to be added to an index.

Indexes can have more than one alias, but an alias cannot refer to another
alias.

FT.ALIASADD allows administrators to transparently redirect application queries to alternative indexes.

## Examples

Add an alias to an index

Add an alias to an index.

127.0.0.1:6379> FT.ALIASADD alias idx
OK

Attempting to add the same alias returns a message that the alias already exists.

127.0.0.1:6379> FT.ALIASADD alias idx
(error) Alias already exists

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: alias already exists, index does not exist.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: alias already exists, index does not exist.

## See also

[`FT.ALIASDEL`](/content/commands/ft.aliasdel.md) | [`FT.ALIASUPDATE`](/content/commands/ft.aliasupdate.md)
