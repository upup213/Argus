> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.arrindex.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Search for the first occurrence of a JSON value in an array

[Examples](#examples)

## Required arguments

key

is key to parse.

path

is JSONPath to specify.

value

is value to find its index in one or more arrays.

> [!NOTE] About using strings with JSON commands
> To specify a string as an array value to index, wrap the quoted string with an additional set of single quotes. Example: `'"silver"'`. For more detailed use, see [Examples](#examples).

## Optional arguments

start

is inclusive start value to specify in a slice of the array to search. Default is `0`.

stop

is exclusive stop value to specify in a slice of the array to search, including the last element. Default is `0`. Negative values are interpreted as starting from the end.

> [!NOTE] About out-of-range indexes
> Out-of-range indexes round to the array's start and end. An inverse index range (such as the range from 1 to 0) returns unfound or `-1`.

## Examples

Find the specific place of a color in a list of product colors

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

Find the place where color `silver` is located.

redis> JSON.ARRINDEX item:1 $..colors '"silver"'
1) (integer) 1

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the first position in the array, `-1` if unfound, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the first position in the array, `-1` if unfound, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

-tab-sep-

With `$`-based path argument (default): [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the first position in the array, `-1` if unfound, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the first position in the array, `-1` if unfound, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

## See also

[`JSON.ARRAPPEND`](/content/commands/json.arrappend.md) | [`JSON.ARRINSERT`](/content/commands/json.arrinsert.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
