> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.dictdump.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Dump all terms in the given dictionary

[Examples](#examples)

## Required arguments

dict

is dictionary name.

## Examples

Dump all terms in the dictionary

127.0.0.1:6379> FT.DICTDUMP dict
1) "foo"
2) "bar"
3) "hello world"

## Redis Software and Redis Cloud compatibility

## Return information

[Array](/content/develop/reference/protocol-spec.md#arrays) of dictionary terms.

-tab-sep-

[Set](/content/develop/reference/protocol-spec.md#sets) of dictionary terms.

## See also

[`FT.DICTADD`](/content/commands/ft.dictadd.md) | [`FT.DICTDEL`](/content/commands/ft.dictdel.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
