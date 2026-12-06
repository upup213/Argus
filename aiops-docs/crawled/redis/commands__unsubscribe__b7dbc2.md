> 来源：Redis 官方文档（英文）
> 原文路径：commands/unsubscribe.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Unsubscribes the client from the specified channels, or from all channels if none are specified.

If you don’t specify any channels, the client unsubscribes from all previously subscribed channels. The client receives one message for each channel it unsubscribes from.

## Optional arguments

channel [channel ...]

One or more channels to unsubscribe from. If omitted, the client is unsubscribed from all channels.

## Redis Software and Redis Cloud compatibility

## Return information

When successful, this command doesn't return anything. Instead, for each channel, one message with the first element being the string `unsubscribe` is pushed as a confirmation that the command succeeded.

-tab-sep-

When successful, this command doesn't return anything. Instead, for each channel, one message with the first element being the string `unsubscribe` is pushed as a confirmation that the command succeeded.
