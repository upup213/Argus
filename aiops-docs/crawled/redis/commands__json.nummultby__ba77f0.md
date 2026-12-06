> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.nummultby.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Multiply the number value stored at `path` by `value`

[Examples](#examples)

## Required arguments

key

is key to modify.

path

is JSONPath to specify.

value

is number value to multiply.

## Examples

redis> JSON.SET doc . '{"a":"b","b":[{"a":2}, {"a":5}, {"a":"c"}]}'
OK
redis> JSON.NUMMULTBY doc $.a 2
"[null]"
redis> JSON.NUMMULTBY doc $..a 2
"[null,4,10,null]"

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) containing a JSON array with one element per matching path: the new value, or `null` if the matching value is not a number. The array is empty if no path matches.

With `.`-based path argument: [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) representing the stringified new value. If the path matches more than one number, the command updates all of them and returns the last new value. [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if no matching value is a number.

With either path argument: [simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if the key doesn't exist or the result is out of range.

-tab-sep-

The path syntax doesn't change the reply. [Array reply](/content/develop/reference/protocol-spec.md#arrays) with one element per matching path: an [integer reply](/content/develop/reference/protocol-spec.md#integers) or [double reply](/content/develop/reference/protocol-spec.md#doubles) containing the new value, or a [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not a number. The array is empty if no path matches.

[Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if the key doesn't exist or the result is out of range.

## See also

[`JSON.NUMINCRBY`](/content/commands/json.numincrby.md) | [`JSON.ARRINSERT`](/content/commands/json.arrinsert.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
