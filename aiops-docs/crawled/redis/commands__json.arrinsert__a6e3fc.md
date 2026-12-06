> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.arrinsert.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Insert the `json` values into the array at `path` before the `index` (shifts to the right)

[Examples](#examples)

## Required arguments

key

is key to modify.

value

is one or more values to insert in one or more arrays.

> [!NOTE] About using strings with JSON commands
> To specify a string as an array value to insert, wrap the quoted string with an additional set of single quotes. Example: `'"silver"'`. For more detailed use, see [Examples](#examples).

index

is position in the array where you want to insert a value. The index must be in the array's range. Inserting at `index` 0 prepends to the array. Negative index values start from the end of the array.

## Optional arguments

path

is JSONPath to specify. Default is root `$`.

Starting with Redis 8.12, if the [`json-auto-create-deep-paths`](/content/develop/data-types/json/configuration.md#json-auto-create-deep-paths) configuration parameter is enabled and `path` doesn't exist, `JSON.ARRINSERT` creates the missing objects, starts the new location as an empty array, and inserts into it. This works only when `index` is `0`. With any other index, nothing is created. The key must already exist. See [Auto-create missing paths](/content/develop/data-types/json/configuration.md#auto-create-missing-paths).

## Examples

Add new colors to a specific place in a list of product colors

Create a document for noise-cancelling headphones in black and silver colors.

redis> JSON.SET item:1 $ '{"name":"Noise-cancelling Bluetooth headphones","description":"Wireless Bluetooth headphones with noise-cancelling technology","connection":{"wireless":true,"type":"Bluetooth"},"price":99.98,"stock":25,"colors":["black","silver"]}'
OK

Add color `blue` to the end of the `colors` array. `JSON.ARRAPEND` returns the array's new size.

redis> JSON.ARRAPPEND item:1 $.colors '"blue"'
1) (integer) 3

Return the new length of the `colors` array.

redis> JSON.GET item:1
"{\"name\":\"Noise-cancelling Bluetooth headphones\",\"description\":\"Wireless Bluetooth headphones with noise-cancelling technology\",\"connection\":{\"wireless\":true,\"type\":\"Bluetooth\"},\"price\":99.98,\"stock\":25,\"colors\":[\"black\",\"silver\",\"blue\"]}"

Get the list of colors for the product.

redis> JSON.GET item:1 '$.colors[*]'
"[\"black\",\"silver\",\"blue\"]"

Insert two more colors after the second color. You now have five colors.

redis> JSON.ARRINSERT item:1 $.colors 2 '"yellow"' '"gold"'
1) (integer) 5

Get the updated list of colors.

redis> JSON.GET item:1 $.colors
"[[\"black\",\"silver\",\"yellow\",\"gold\",\"blue\"]]"

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the array's new size, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the array's new size, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

-tab-sep-

With `$`-based path argument (default): [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the array's new size, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the array's new size, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

## See also

[`JSON.ARRAPPEND`](/content/commands/json.arrappend.md) | [`JSON.ARRINDEX`](/content/commands/json.arrindex.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
