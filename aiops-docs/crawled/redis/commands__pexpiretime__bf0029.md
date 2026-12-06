> 来源：Redis 官方文档（英文）
> 原文路径：commands/pexpiretime.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`PEXPIRETIME` has the same semantic as [`EXPIRETIME`](/content/commands/expiretime.md), but returns the absolute Unix expiration timestamp in milliseconds instead of seconds.

## Required arguments

key

The name of the key.

## Examples

redis> SET mykey "Hello"
OK
redis> PEXPIREAT mykey 33177117420000
(integer) 1
redis> PEXPIRETIME mykey
(integer) 33177117420000

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](../../develop/reference/protocol-spec#integers): Expiration Unix timestamp in milliseconds.
* [Integer reply](../../develop/reference/protocol-spec#integers): `-1` if the key exists but has no associated expiration time.
* [Integer reply](../../develop/reference/protocol-spec#integers): `-2` if the key does not exist.

-tab-sep-

One of the following:
* [Integer reply](../../develop/reference/protocol-spec#integers): Expiration Unix timestamp in milliseconds.
* [Integer reply](../../develop/reference/protocol-spec#integers): `-1` if the key exists but has no associated expiration time.
* [Integer reply](../../develop/reference/protocol-spec#integers): `-2` if the key does not exist.
