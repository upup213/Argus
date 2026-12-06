> 来源：Redis 官方文档（英文）
> 原文路径：commands/pubsub-numpat.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the number of unique patterns that are subscribed to by clients (that are performed using the [`PSUBSCRIBE`](/content/commands/psubscribe.md) command).

Note that this isn't the count of clients subscribed to patterns, but the total number of unique patterns all the clients are subscribed to.

Cluster note: in a Redis Cluster clients can subscribe to every node, and can also publish to every other node. The cluster will make sure that published messages are forwarded as needed. That said, [`PUBSUB`](/content/commands/pubsub.md)'s replies in a cluster only report information from the node's Pub/Sub context, rather than the entire cluster.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of patterns all the clients are subscribed to.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of patterns all the clients are subscribed to.
