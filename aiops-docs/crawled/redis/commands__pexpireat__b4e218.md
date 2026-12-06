> 来源：Redis 官方文档（英文）
> 原文路径：commands/pexpireat.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`PEXPIREAT` has the same effect and semantic as [`EXPIREAT`](/content/commands/expireat.md), but the Unix time at
which the key will expire is specified in milliseconds instead of seconds.

## Required arguments

key

The name of the key to set a timeout on.

unix-time-milliseconds

The absolute Unix expiration timestamp, in milliseconds since Unix epoch. A timestamp in the past deletes the key immediately.

## Optional arguments

The following options modify the command's behavior. They are mutually exclusive.

NX

Set expiry only when the key has no expiry.

XX

Set expiry only when the key has an existing expiry.

GT

Set expiry only when the new expiry is greater than the current one. A non-volatile key is treated as an infinite TTL for the purpose of `GT`.

LT

Set expiry only when the new expiry is less than the current one. A non-volatile key is treated as an infinite TTL for the purpose of `LT`.

## Examples

redis> SET mykey "Hello"
OK
redis> PEXPIREAT mykey 1555555555005
(integer) 1
redis> TTL mykey
(integer) -2
redis> PTTL mykey
(integer) -2

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](../../develop/reference/protocol-spec#integers): `1` if the timeout was set.
* [Integer reply](../../develop/reference/protocol-spec#integers): `0` if the timeout was not set. For example, if the key doesn't exist, or the operation was skipped due to the provided arguments.

-tab-sep-

One of the following:
* [Integer reply](../../develop/reference/protocol-spec#integers): `1` if the timeout was set.
* [Integer reply](../../develop/reference/protocol-spec#integers): `0` if the timeout was not set. For example, if the key doesn't exist, or the operation was skipped due to the provided arguments.
