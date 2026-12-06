> 来源：Redis 官方文档（英文）
> 原文路径：commands/getex.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Get the value of `key` and optionally set its expiration.
`GETEX` is similar to [`GET`](/content/commands/get.md), but is a write command with additional options.

## Required arguments

key

The name of the key to retrieve.

## Optional arguments

The following options modify the command's behavior. They are mutually exclusive.

EX seconds

Set the specified expire time, in seconds.

PX milliseconds

Set the specified expire time, in milliseconds.

EXAT unix-time-seconds

Set the specified Unix time at which the key will expire, in seconds.

PXAT unix-time-milliseconds

Set the specified Unix time at which the key will expire, in milliseconds.

PERSIST

Remove the time to live associated with the key. See [`PERSIST`](/content/commands/persist.md).

## Examples

redis> SET mykey "Hello"
OK
redis> GETEX mykey
"Hello"
redis> TTL mykey
(integer) -1
redis> GETEX mykey EX 60
"Hello"
redis> TTL mykey
(integer) 60

## Redis Software and Redis Cloud compatibility

## Return information

[Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the value of `key`
[Nil reply](../../develop/reference/protocol-spec#bulk-strings): if `key` does not exist.

-tab-sep-

[Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the value of `key`
[Null reply](../../develop/reference/protocol-spec#nulls): if `key` does not exist.
