> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.arrlen.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Report the length of the JSON array at `path` in `key`

[Examples](#examples)

## Required arguments

key

is key to parse.

## Optional arguments

path

is JSONPath to specify. Default is root `$`, if not provided. Returns null if the `key` or `path` do not exist.

## Examples

Get lengths of JSON arrays in a document

Create a document for wireless earbuds.

redis> JSON.SET item:2 $ '{"name":"Wireless earbuds","description":"Wireless Bluetooth in-ear headphones","connection":{"wireless":true,"type":"Bluetooth"},"price":64.99,"stock":17,"colors":["black","white"], "max_level":[80, 100, 120]}'
OK

Find lengths of arrays in all objects of the document.

redis> JSON.ARRLEN item:2 '$.[*]'
1) (nil)
2) (nil)
3) (nil)
4) (nil)
5) (nil)
6) (integer) 2
7) (integer) 3

Return the length of the `max_level` array.

redis> JSON.ARRLEN item:2 '$..max_level'
1) (integer) 3

Get all the maximum level values.

redis> JSON.GET item:2 '$..max_level'
"[[80,100,120]]"

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the array length, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the array length, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

-tab-sep-

With `$`-based path argument (default): [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the array length, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the array length, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

## See also

[`JSON.ARRINDEX`](/content/commands/json.arrindex.md) | [`JSON.ARRINSERT`](/content/commands/json.arrinsert.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
