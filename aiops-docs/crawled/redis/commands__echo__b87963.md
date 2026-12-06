> 来源：Redis 官方文档（英文）
> 原文路径：commands/echo.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns `message`.

## Required arguments

message

The message to echo back.

## Examples

redis> ECHO "Hello World!"
"Hello World!"

## Redis Software and Redis Cloud compatibility

## Return information

[Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the given string.

-tab-sep-

[Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the given string.
