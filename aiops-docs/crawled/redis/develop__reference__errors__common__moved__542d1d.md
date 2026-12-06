> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/moved.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

A Redis cluster returns this error when you send a command to a node that doesn't serve the key. The error tells you which node does. A client that supports clusters reads the error, sends the command again to the right node, and updates its map of the cluster.

A cluster splits keys into 16384 hash slots, and each primary node serves some of the slots. The error gives the key's slot number and the address of the node that serves it:

```
MOVED 12182 127.0.0.1:6463
```

## In client libraries

## Example

```
> GET foo
(error) MOVED 12182 127.0.0.1:6463
```

## How to fix it

- **Your client doesn't support clusters.** Use a cluster client, which follows `MOVED` errors for you. For example, in redis-py, use `RedisCluster` instead of `Redis`. See [Connect to a Redis cluster](/content/develop/clients/redis-py/connect.md#connect-to-a-redis-cluster).
- **You're using `redis-cli`.** Add the `-c` option, so `redis-cli` follows the error to the right node: `redis-cli -c -h  -p `.

See [MOVED redirection](/content/operate/oss_and_stack/reference/cluster-spec.md#moved-redirection) in the cluster specification.
