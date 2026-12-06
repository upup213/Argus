> 来源：Redis 官方文档（英文）
> 原文路径：commands/punsubscribe.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Unsubscribes the client from the specified patterns, or from all patterns if none are specified.

If you don’t specify any patterns, the client unsubscribes from all previously subscribed patterns. The client receives one message for each pattern it unsubscribes from.

## Optional arguments

pattern [pattern ...]

One or more patterns to unsubscribe from. If omitted, the client is unsubscribed from all patterns.

## Redis Software and Redis Cloud compatibility

## Return information

When successful, this command doesn't return anything. Instead, for each pattern, one message with the first element being the string `punsubscribe` is pushed as a confirmation that the command succeeded.

-tab-sep-

When successful, this command doesn't return anything. Instead, for each pattern, one message with the first element being the string `punsubscribe` is pushed as a confirmation that the command succeeded.
