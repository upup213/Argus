> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.type.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Report the type of JSON value at `path`

The returned type is one of the following strings:

| Type | Description |
|:-----|:------------|
| `null` | A JSON null value. |
| `boolean` | A JSON `true` or `false` value. |
| `integer` | A number with no fractional part. |
| `number` | A number with a fractional part (a floating-point value). [1](#table-note-1)|
| `string` | A JSON string value. |
| `object` | A JSON object (a collection of key-value pairs). |
| `array` | A JSON array (an ordered list of values). |

1.
A floating-point homogeneous array (FPHA) stored with the [`JSON.SET`](/content/commands/json.set.md) `FPHA` argument still reports as `array`, and its elements report as `number`. The FP type (`FP16`, `BF16`, `FP32`, or `FP64`) is an internal storage representation and is not exposed by `JSON.TYPE`.

[Examples](#examples)

## Required arguments

key

is key to parse.

## Optional arguments

path

is JSONPath to specify. Default is root `$`. Returns null if the `key` or `path` do not exist.

## Examples

redis> JSON.SET doc $ '{"a":2, "nested": {"a": true}, "foo": "bar"}'
OK
redis> JSON.TYPE doc $..foo
1) "string"
redis> JSON.TYPE doc $..a
1) "integer"
2) "boolean"
redis> JSON.TYPE doc $..dummy
(empty array)

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings), where each element is the type of the matching value.

With `.`-based path argument: [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) representing the type of the matching value.

-tab-sep-

With `$`-based path argument (default): [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [array replies](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings), where each nested array contains the type of the matching value.

With `.`-based path argument: [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) representing the type of the matching value.

## See also

[`JSON.SET`](/content/commands/json.set.md) | [`JSON.ARRLEN`](/content/commands/json.arrlen.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
