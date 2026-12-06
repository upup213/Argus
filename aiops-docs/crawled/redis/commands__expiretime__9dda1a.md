> 来源：Redis 官方文档（英文）
> 原文路径：commands/expiretime.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the absolute Unix timestamp (since January 1, 1970) in seconds at which the given key will expire.

See also the [`PEXPIRETIME`](/content/commands/pexpiretime.md) command which returns the same information with milliseconds resolution.

## Required arguments

key

The name of the key.

## Examples

redis> SET mykey "Hello"
OK
redis> EXPIREAT mykey 33177117420
(integer) 1
redis> EXPIRETIME mykey
(integer) 33177117420

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](../../develop/reference/protocol-spec#integers): the expiration Unix timestamp in seconds.
* [Integer reply](../../develop/reference/protocol-spec#integers): `-1` if the key exists but has no associated expiration time.
* [Integer reply](../../develop/reference/protocol-spec#integers): `-2` if the key does not exist.

-tab-sep-

One of the following:
* [Integer reply](../../develop/reference/protocol-spec#integers): the expiration Unix timestamp in seconds.
* [Integer reply](../../develop/reference/protocol-spec#integers): `-1` if the key exists but has no associated expiration time.
* [Integer reply](../../develop/reference/protocol-spec#integers): `-2` if the key does not exist.
