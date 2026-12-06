> 来源：Redis 官方文档（英文）
> 原文路径：commands/hincrbyfloat.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Increment the specified `field` of a hash stored at `key`, and representing a
floating point number, by the specified `increment`. If the increment value
is negative, the result is to have the hash field value **decremented** instead of incremented.
If the field does not exist, it is set to `0` before performing the operation.
An error is returned if one of the following conditions occur:

* The key contains a value of the wrong type (not a hash).
* The current field content or the specified increment are not parsable as a
  double precision floating point number.

The exact behavior of this command is identical to the one of the [`INCRBYFLOAT`](/content/commands/incrbyfloat.md)
command, please refer to the documentation of [`INCRBYFLOAT`](/content/commands/incrbyfloat.md) for further
information.

## Required arguments

key

The name of the key that holds the hash.

field

The field whose value to increment.

increment

The floating-point amount to add to the field's value. A negative value decrements the field instead.

## Examples

redis> HSET mykey field 10.50
(integer) 1
redis> HINCRBYFLOAT mykey field 0.1
"10.6"
redis> HINCRBYFLOAT mykey field -5
"5.6"
redis> HSET mykey field 5.0e3
(integer) 0
redis> HINCRBYFLOAT mykey field 2.0e2
"5200"

## Implementation details

The command is always propagated in the replication link and the Append Only
File as a [`HSET`](/content/commands/hset.md) operation, so that differences in the underlying floating point
math implementation will not be sources of inconsistency.

## Redis Software and Redis Cloud compatibility

## Return information

[Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the value of the field after the increment operation.

-tab-sep-

[Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): The value of the field after the increment operation.
