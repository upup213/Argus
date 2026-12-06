> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/tryagain.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

A Redis cluster returns this error when a command with several keys runs while their hash slot is moving to another node. Some of the keys are still on the old node, and some aren't, so neither node can run the command. The error is temporary. It stops when the slot has finished moving.

```
TRYAGAIN Multiple keys request during rehashing of slot
```

A similar error, `TRYAGAIN Slot is being trimmed`, means that a write reached a node while it was deleting all the keys of the slot, for example, after `SFLUSH`. It's temporary too.

## In client libraries

## Example

During the move, the old node still has `user:{42}:profile`, but `user:{42}:cart` is already on the new node:

```
> MGET user:{42}:profile user:{42}:cart
(error) TRYAGAIN Multiple keys request during rehashing of slot
```

## How to fix it

Wait a moment and send the command again. Cluster clients usually retry for you. For example, redis-py's `RedisCluster` retries the command a few times. If the slot is still moving after that, it raises `ClusterError: TTL exhausted.`

If the error doesn't go away, the slot may be stuck in the middle of a move. To check, run `redis-cli --cluster check :`. It lists any slots that are still open, which means they're being moved. See [Scale with Redis Cluster](/content/operate/oss_and_stack/management/scaling.md).
