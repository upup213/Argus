> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.aliasdel.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Remove an alias from an index

[Examples](#examples)

## Required arguments

alias

is index alias to be removed.

## Examples

Remove an alias from an index

Remove an alias from an index.

127.0.0.1:6379> FT.ALIASDEL alias
OK

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: alias does not exist.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: alias does not exist.

## See also

[`FT.ALIASADD`](/content/commands/ft.aliasadd.md) | [`FT.ALIASUPDATE`](/content/commands/ft.aliasupdate.md)
