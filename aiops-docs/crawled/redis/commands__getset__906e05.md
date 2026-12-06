> 来源：Redis 官方文档（英文）
> 原文路径：commands/getset.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Atomically sets `key` to `value` and returns the old value stored at `key`.
Returns an error when `key` exists but does not hold a string value.  Any
previous time to live associated with the key is discarded on successful
[`SET`](/content/commands/set.md) operation.

## Required arguments

key

The name of the key.

value

The new value to set.

## Examples

redis> SET mykey "Hello"
OK
redis> GETSET mykey "World"
"Hello"
redis> GET mykey
"World"

## Details

### Design pattern

You can use GETSET with [INCR](/content/commands/incr.md) to count events and reset the counter atomically.
For example, you can call [INCR](/content/commands/incr.md) on the key `mycounter` each time an event occurs. When you need to read the counter value and reset it to zero atomically, call GETSET.
This can be done using `GETSET mycounter "0"`:

redis> INCR mycounter
(integer) 1
redis> GETSET mycounter "0"
"1"
redis> GET mycounter
"0"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the old value stored at the key.
* [Nil reply](../../develop/reference/protocol-spec#bulk-strings): if the key does not exist.

-tab-sep-

One of the following:
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the old value stored at the key.
* [Null reply](../../develop/reference/protocol-spec#nulls): if the key does not exist.
