> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.syndump.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Dump the contents of a synonym group

[Examples](#examples)

## Required arguments

index

is index name.

Use FT.SYNDUMP to dump the synonyms data structure. This command returns a list of synonym terms and their synonym group ids.

## Examples

Return the contents of a synonym group

127.0.0.1:6379> FT.SYNDUMP idx
1) "shalom"
2) 1) "synonym1"
   2) "synonym2"
3) "hi"
4) 1) "synonym1"
5) "hello"
6) 1) "synonym1"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array](/content/develop/reference/protocol-spec.md#arrays) of synonym terms and their associated synonym groups.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index.

-tab-sep-

One of the following:
* [Map](/content/develop/reference/protocol-spec.md#maps) where keys are synonym terms and values are arrays of their associated synonym groups.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index.

## See also

[`FT.SYNUPDATE`](/content/commands/ft.synupdate.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
