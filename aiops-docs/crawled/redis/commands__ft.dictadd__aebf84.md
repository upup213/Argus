> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.dictadd.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Add terms to a dictionary

[Examples](#examples)

## Required arguments

dict

is dictionary name.

term

term to add to the dictionary.

## Examples

Add terms to a dictionary

127.0.0.1:6379> FT.DICTADD dict foo bar "hello world"
(integer) 3

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the number of new terms added to the dictionary.

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the number of new terms added to the dictionary.

## See also

[`FT.DICTDEL`](/content/commands/ft.dictdel.md) | [`FT.DICTDUMP`](/content/commands/ft.dictdump.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
