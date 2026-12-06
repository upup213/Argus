> 来源：Redis 官方文档（英文）
> 原文路径：commands/bitfield_ro.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Read-only variant of the [`BITFIELD`](/content/commands/bitfield.md) command.
It is like the original [`BITFIELD`](/content/commands/bitfield.md) but only accepts `GET` subcommand and can safely be used in read-only replicas.

Since the original [`BITFIELD`](/content/commands/bitfield.md) has `SET` and `INCRBY` options it is technically flagged as a writing command in the Redis command table.
For this reason read-only replicas in a Redis Cluster will redirect it to the master instance even if the connection is in read-only mode (see the [`READONLY`](/content/commands/readonly.md) command of Redis Cluster).

Since Redis 6.2, the `BITFIELD_RO` variant was introduced in order to allow [`BITFIELD`](/content/commands/bitfield.md) behavior in read-only replicas without breaking compatibility on command flags.

See original [`BITFIELD`](/content/commands/bitfield.md) for more details.

## Required arguments

key

The name of the key that holds the string.

## Optional arguments

GET encoding offset

Return the value at `offset`, interpreted with `encoding` (for example `u8` or `i16`). May be given multiple times.

## Examples

```
BITFIELD_RO hello GET i8 16
```

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): each entry being the corresponding result of the sub-command given at the same position.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): each entry being the corresponding result of the sub-command given at the same position.
