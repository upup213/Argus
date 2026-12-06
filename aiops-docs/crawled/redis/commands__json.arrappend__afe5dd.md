> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.arrappend.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Append the JSON values into the array at `path` after the last element in it.

[Examples](#examples)

## Required arguments

key

is the key to modify.

path

is the JSONPath to match.

Starting with Redis 8.12, if the [`json-auto-create-deep-paths`](/content/develop/data-types/json/configuration.md#json-auto-create-deep-paths) configuration parameter is enabled and `path` doesn't exist, `JSON.ARRAPPEND` creates the missing objects, starts the new location as an empty array, and appends to it. The key must already exist. See [Auto-create missing paths](/content/develop/data-types/json/configuration.md#auto-create-missing-paths).

value

is one or more values to append to one or more arrays.

> [!NOTE] About using strings with JSON commands
> To specify a string as an array value to append, wrap the quoted string with an additional set of single quotes. Example: `'"silver"'`. For more detailed use, see [Examples](#examples).

## Examples

Add a new color to a list of product colors

Create a document for noise-cancelling headphones in black and silver colors.

redis> JSON.SET item:1 $ '{"name":"Noise-cancelling Bluetooth headphones","description":"Wireless Bluetooth headphones with noise-cancelling technology","connection":{"wireless":true,"type":"Bluetooth"},"price":99.98,"stock":25,"colors":["black","silver"]}'
OK

Add `blue` to the end of the `colors` array. `JSON.ARRAPPEND` returns the new length of the `colors` array.

redis> JSON.ARRAPPEND item:1 $.colors '"blue"'
1) (integer) 3

Get the updated value of the `colors` array.

redis> JSON.GET item:1 $.colors
"[[\"black\",\"silver\",\"blue\"]]"

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the array's new length, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the array's new length, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

-tab-sep-

With `$`-based path argument (default): [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the array's new length, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the array's new length, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

## See also

[`JSON.ARRINDEX`](/content/commands/json.arrindex.md) | [`JSON.ARRINSERT`](/content/commands/json.arrinsert.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
