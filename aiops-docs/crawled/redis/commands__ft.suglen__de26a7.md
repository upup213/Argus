> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.suglen.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Get the size of an auto-complete suggestion dictionary

[Examples](#examples)

## Required arguments

key

is suggestion dictionary key.

## Examples

Get the size of an auto-complete suggestion dictionary

127.0.0.1:6379> FT.SUGLEN sug
(integer) 2

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): number of suggestions in the dictionary.

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): number of suggestions in the dictionary.

## See also

[`FT.SUGADD`](/content/commands/ft.sugadd.md) | [`FT.SUGDEL`](/content/commands/ft.sugdel.md) | [`FT.SUGGET`](/content/commands/ft.sugget.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
