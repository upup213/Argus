> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.sugdel.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Delete a string from a suggestion index

[Examples](#examples)

## Required arguments

key

is suggestion dictionary key.

string

is suggestion string to index.

## Examples

Delete a string from a suggestion index

127.0.0.1:6379> FT.SUGDEL sug "hello"
(integer) 1
127.0.0.1:6379> FT.SUGDEL sug "hello"
(integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): 1 if the suggestion was deleted, 0 if it was not found.

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): 1 if the suggestion was deleted, 0 if it was not found.

## See also

[`FT.SUGGET`](/content/commands/ft.sugget.md) | [`FT.SUGADD`](/content/commands/ft.sugadd.md) | [`FT.SUGLEN`](/content/commands/ft.suglen.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
