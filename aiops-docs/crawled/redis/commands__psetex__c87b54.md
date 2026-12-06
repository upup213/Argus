> 来源：Redis 官方文档（英文）
> 原文路径：commands/psetex.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`PSETEX` works exactly like [`SETEX`](/content/commands/setex.md) with the sole difference that the expire
time is specified in milliseconds instead of seconds.

## Required arguments

key

The name of the key.

milliseconds

The time to live, in milliseconds.

value

The value to set.

## Examples

redis> PSETEX mykey 1000 "Hello"
OK
redis> PTTL mykey
(integer) 1000
redis> GET mykey
"Hello"

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
