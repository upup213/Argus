> 来源：Redis 官方文档（英文）
> 原文路径：commands/subscribe.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Subscribes the client to the specified channels.

Once the client enters the subscribed state it is not supposed to issue any
other commands, except for additional `SUBSCRIBE`, [`SSUBSCRIBE`](/content/commands/ssubscribe.md), [`PSUBSCRIBE`](/content/commands/psubscribe.md), [`UNSUBSCRIBE`](/content/commands/unsubscribe.md), [`SUNSUBSCRIBE`](/content/commands/sunsubscribe.md),
[`PUNSUBSCRIBE`](/content/commands/punsubscribe.md), [`PING`](/content/commands/ping.md), [`RESET`](/content/commands/reset.md) and [`QUIT`](/content/commands/quit.md) commands.
However, if RESP3 is used (see [`HELLO`](/content/commands/hello.md)) it is possible for a client to issue any commands while in subscribed state.

For more information, see [Pub/sub](/content/develop/pubsub/_index.md).

## Required arguments

channel [channel ...]

One or more channels to subscribe to.

## Redis Software and Redis Cloud compatibility

## Return information

When successful, this command doesn't return anything. Instead, for each channel, one message with the first element being the string `subscribe` is pushed as a confirmation that the command succeeded.

-tab-sep-

When successful, this command doesn't return anything. Instead, for each channel, one message with the first element being the string `subscribe` is pushed as a confirmation that the command succeeded.
