> 来源：Redis 官方文档（英文）
> 原文路径：commands/ping.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This command returns the simple string `PONG` if no argument is provided, otherwise it returns a copy of the
provided `message` as a bulk string.

This command is useful for:
1. Testing whether a connection is still alive.
1. Verifying the server's ability to serve data - an error is returned when this isn't the case (for example, during load from persistence data or accessing a stale replica).
1. Measuring latency.

If a RESP2 client is subscribed to a channel, pattern, or shard channel, PING returns a
two-element array instead. The first element is the bulk string `pong` (lowercase). The
second is a copy of `message` if you provide one, or an empty bulk string if you don't.
RESP3 clients get the standard reply whether or not they're subscribed.

## Optional arguments

message

A message to return instead of `PONG`.

## Examples

redis> PING
PONG
redis> PING "hello world"
"hello world"

## Redis Software and Redis Cloud compatibility

## Return information

Any of the following:
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings): `PONG` when no argument is provided.
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the provided argument.
* [Array reply](../../develop/reference/protocol-spec#arrays): "`pong`" and either the provided argument or an empty bulk string, when the client is in subscribed mode.

-tab-sep-

Any of the following:
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings): `PONG` when no argument is provided.
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the provided argument.
