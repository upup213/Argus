> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.config-help.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Describe configuration options

[Examples](#examples)

## Required arguments

option

is name of the configuration option, or '*' for all.

## Examples

Get configuration details

127.0.0.1:6379> FT.CONFIG HELP TIMEOUT
1) 1) TIMEOUT
   2) Description
   3) Query (search) timeout
   4) Value
   5) "42"

## Redis Software and Redis Cloud compatibility

## Return information

[Array](/content/develop/reference/protocol-spec.md#arrays) of help information.

-tab-sep-

[Array](/content/develop/reference/protocol-spec.md#arrays) of help information.

## See also

[`FT.CONFIG SET`](/content/commands/ft.config-set.md) | [`FT.CONFIG GET`](/content/commands/ft.config-get.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
