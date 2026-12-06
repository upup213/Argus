> 来源：Redis 官方文档（英文）
> 原文路径：commands/sunsubscribe.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Unsubscribes the client from the specified patterns, or from all patterns if none are specified.

If you don’t specify any shard channels, the client unsubscribes from all previously subscribed shard channels. The client receives one message for each shard channel it unsubscribes from.

Note: global channels and shard channels need to be unsubscribed from separately.

For more information about sharded Pub/Sub, see [Sharded Pub/Sub](/content/develop/pubsub/_index.md#sharded-pubsub).

## Optional arguments

shardchannel [shardchannel ...]

One or more shard channels to unsubscribe from. If omitted, the client is unsubscribed from all shard channels.

## Redis Software and Redis Cloud compatibility

## Return information

When successful, this command doesn't return anything. Instead, for each shard channel, one message with the first element being the string `sunsubscribe` is pushed as a confirmation that the command succeeded.

-tab-sep-

When successful, this command doesn't return anything. Instead, for each shard channel, one message with the first element being the string `sunsubscribe` is pushed as a confirmation that the command succeeded.
