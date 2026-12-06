> 来源：Redis 官方文档（英文）
> 原文路径：commands/restore-asking.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `RESTORE-ASKING` command is an internal command.
It is used by a Redis cluster master during slot migration.

## Required arguments

key

The name of the key to create.

ttl

The time to live for the key, in milliseconds. `0` means no expiration. With `ABSTTL`, this is an absolute Unix timestamp in milliseconds.

serialized-value

The serialized value, as produced by `DUMP`.

## Optional arguments

REPLACE

Replace the key if it already exists.

ABSTTL

Interpret `ttl` as an absolute Unix timestamp in milliseconds rather than a relative time.

IDLETIME seconds

Set the key's idle time (for LRU eviction) to this many seconds.

FREQ frequency

Set the key's access-frequency counter (for LFU eviction) to this value.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
