> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.debug-memory.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Report a value's memory usage in bytes

> [!WARNING]
> The actual total memory consumption by a key could be much lower than the value reported by this command because of an internal JSON string reuse mechanism. For more information, see the [JSON memory usage page](/content/develop/data-types/json/ram.md#json-string-reuse-mechanism).

[Examples](#examples)

## Required arguments

key

is key to parse.

## Optional arguments

path

is JSONPath to specify. Default is root `$`.

## Examples

Report a value's memory usage in bytes

Create a JSON document.

redis> JSON.SET item:2 $ '{"name":"Wireless earbuds","description":"Wireless Bluetooth in-ear headphones","connection":{"wireless":true,"type":"Bluetooth"},"price":64.99,"stock":17,"colors":["black","white"], "max_level":[80, 100, 120]}'
OK

Get the values' memory usage in bytes.

redis> JSON.DEBUG MEMORY item:2
(integer) 573

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the value size in bytes.

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the value size in bytes.

## See also

[`JSON.SET`](/content/commands/json.set.md) | [`JSON.ARRLEN`](/content/commands/json.arrlen.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
