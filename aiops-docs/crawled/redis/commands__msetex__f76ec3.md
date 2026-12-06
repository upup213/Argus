> 来源：Redis 官方文档（英文）
> 原文路径：commands/msetex.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Atomically sets multiple string keys with an optional shared expiration in a single operation.

## Required arguments

numkeys

The number of keys being set.

key value [key value ...]

A series of key/value pairs.

## Optional arguments

The following options modify the command's behavior. The condition options (`NX`, `XX`) are mutually exclusive, as are the expiration options (`EX`, `PX`, `EXAT`, `PXAT`, `KEEPTTL`).

NX

Set the keys and their expiration time only if none of the specified keys exist.

XX

Set the keys and their expiration time only if all of the specified keys already exist.

EX seconds

Set the specified expiration time in seconds (a positive integer).

PX milliseconds

Set the specified expiration time in milliseconds (a positive integer).

EXAT unix-time-seconds

Set the specified Unix time in seconds (a positive integer) at which the keys will expire.

PXAT unix-time-milliseconds

Set the specified Unix time in milliseconds (a positive integer) at which the keys will expire.

KEEPTTL

Retain the time to live associated with the keys.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): 0 if none of the keys were set; 1 if all of the keys were set.

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): 0 if none of the keys were set; 1 if all of the keys were set.
