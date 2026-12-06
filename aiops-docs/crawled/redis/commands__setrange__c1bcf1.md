> 来源：Redis 官方文档（英文）
> 原文路径：commands/setrange.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Overwrites part of the string stored at `key`, starting at the specified offset,
for the entire length of `value`.
If the offset is larger than the current length of the string at `key`, the
string is padded with zero-bytes to make `offset` fit.
Non-existing keys are considered as empty strings, so this command will make
sure it holds a string large enough to be able to set `value` at `offset`.

Note that the maximum offset that you can set is 2^29 -1 (536870911), as Redis
strings are limited to 512 megabytes.
If you need to grow beyond this size, you can use multiple keys.

**Warning**: When setting the last possible byte and the string value stored at
`key ` does not yet hold a string value, or holds a small string value, Redis
needs to allocate all intermediate memory which can block the server for some
time.

Note that once the first allocation is done, subsequent calls to `SETRANGE` for
the same `key` will not have the allocation overhead.

## Required arguments

key

The name of the key.

offset

The zero-based offset at which to start overwriting. The string is zero-padded if the offset is beyond the current length.

value

The string to write at the offset.

## Examples

Basic usage:

redis> SET key1 "Hello World"
OK
redis> SETRANGE key1 6 "Redis"
(integer) 11
redis> GET key1
"Hello Redis"

Example of zero padding:

redis> SETRANGE key2 6 "Redis"
(integer) 11
redis> GET key2
"\x00\x00\x00\x00\x00\x00Redis"

## Details

### Patterns

Thanks to `SETRANGE` and the analogous [`GETRANGE`](/content/commands/getrange.md) commands, you can use Redis
strings as a linear array with O(1) random access.
This is a very fast and efficient storage in many real world use cases.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the length of the string after it was modified by the command.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the length of the string after it was modified by the command.
