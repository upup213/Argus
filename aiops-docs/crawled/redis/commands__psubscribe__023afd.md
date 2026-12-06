> 来源：Redis 官方文档（英文）
> 原文路径：commands/psubscribe.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Subscribes the client to the given patterns.

Once the client enters the subscribed state it is not supposed to issue any other commands, except for additional [`SUBSCRIBE`](/content/commands/subscribe.md), [`SSUBSCRIBE`](/content/commands/ssubscribe.md), `PSUBSCRIBE`, [`UNSUBSCRIBE`](/content/commands/unsubscribe.md), [`SUNSUBSCRIBE`](/content/commands/sunsubscribe.md), [`PUNSUBSCRIBE`](/content/commands/punsubscribe.md), [`PING`](/content/commands/ping.md), [`RESET`](/content/commands/reset.md) and [`QUIT`](/content/commands/quit.md) commands.
However, if RESP3 is used (see [`HELLO`](/content/commands/hello.md)), it is possible for a client to issue any commands while in a subscribed state.

For more information, see [Pub/sub](/content/develop/pubsub/_index.md).

## Required arguments

pattern [pattern ...]

One or more glob-style patterns to subscribe to. Messages published to any channel whose name matches a pattern are delivered to the client.

Supported glob-style patterns:

* `h?llo` subscribes to `hello`, `hallo` and `hxllo`
* `h*llo` subscribes to `hllo` and `heeeello`
* `h[ae]llo` subscribes to `hello` and `hallo,` but not `hillo`

Use `\` to escape special characters if you want to match them verbatim.

## Redis Software and Redis Cloud compatibility

## Return information

When successful, this command doesn't return anything. Instead, for each pattern, one message with the first element being the string `psubscribe` is pushed as a confirmation that the command succeeded.

-tab-sep-

When successful, this command doesn't return anything. Instead, for each pattern, one message with the first element being the string `psubscribe` is pushed as a confirmation that the command succeeded.
