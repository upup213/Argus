> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.dictdel.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Delete terms from a dictionary

[Examples](#examples)

## Required arguments

dict

is dictionary name.

term

term to delete from the dictionary.

## Examples

Delete terms from a dictionary

127.0.0.1:6379> FT.DICTDEL dict foo bar "hello world"
(integer) 3

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the number of terms deleted from the dictionary.

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the number of terms deleted from the dictionary.

## See also

[`FT.DICTADD`](/content/commands/ft.dictadd.md) | [`FT.DICTDUMP`](/content/commands/ft.dictdump.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
