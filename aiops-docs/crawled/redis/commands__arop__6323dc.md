> 来源：Redis 官方文档（英文）
> 原文路径：commands/arop.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Performs aggregate operations on array elements in a range.

## Required arguments

key

The name of the key that holds the array.

start

The zero-based integer index of the first element in the range to aggregate.

end

The zero-based integer index of the last element in the range to aggregate (inclusive). The command always scans from the lower to the higher index regardless of argument order.

operation

The aggregate function to apply to all non-empty elements in `[start, end]`. One of:

- **`SUM`** — Returns the sum of all numeric values as a bulk string.
- **`MIN`** — Returns the minimum numeric value as a bulk string.
- **`MAX`** — Returns the maximum numeric value as a bulk string.
- **`AND`** — Returns the bitwise AND of all values, treating each as an integer (floats are truncated toward zero).
- **`OR`** — Returns the bitwise OR of all values, treating each as an integer (floats are truncated toward zero).
- **`XOR`** — Returns the bitwise XOR of all values, treating each as an integer (floats are truncated toward zero).
- **`MATCH value`** — Returns the count of elements whose value equals `value` as an integer reply.
- **`USED`** — Returns the count of non-empty elements in the range as an integer reply.

`SUM`, `MIN`, and `MAX` return nil when no numeric elements are present in the range. `AND`, `OR`, and `XOR` return nil when the range is empty.

## Examples

redis> ARMSET myarray 0 "10" 1 "20" 2 "30"
(integer) 3
redis> AROP myarray 0 2 SUM
"60"
redis> AROP myarray 0 2 MIN
"10"
redis> AROP myarray 0 2 MAX
"30"
redis> AROP myarray 0 2 MATCH "10"
(integer) 1
redis> AROP myarray 0 2 USED
(integer) 3
redis> ARMSET flags 0 "255" 1 "15" 2 "240"
(integer) 3
redis> AROP flags 0 2 AND
(integer) 0
redis> AROP flags 0 2 OR
(integer) 255

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): Result of the operation.
* [Integer reply](../../develop/reference/protocol-spec#integers): Integer result for MATCH, USED, AND, OR, XOR.
* [Nil reply](../../develop/reference/protocol-spec#null-bulk-strings): Null if no elements match the operation.

-tab-sep-

One of the following:
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): Result of the operation.
* [Integer reply](../../develop/reference/protocol-spec#integers): Integer result for MATCH, USED, AND, OR, XOR.
* [Null reply](../../develop/reference/protocol-spec#nulls): Null if no elements match the operation.
