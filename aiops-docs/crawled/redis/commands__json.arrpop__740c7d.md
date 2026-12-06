> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.arrpop.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Remove and return an element from the index in the array

[Examples](#examples)

## Required arguments

key

is key to modify.

index

is position in the array to start popping from. Default is `-1`, meaning the last element. Out-of-range indexes round to their respective array ends. Popping an empty array returns null.

## Optional arguments

path

is JSONPath to specify. Default is root `$`.

## Examples

Pop a value from an index and insert a new value

Create two headphone products with maximum sound levels.

redis> JSON.SET key $ '[{"name":"Healthy headphones","description":"Wireless Bluetooth headphones with noise-cancelling technology","connection":{"wireless":true,"type":"Bluetooth"},"price":99.98,"stock":25,"colors":["black","silver"],"max_level":[60,70,80]},{"name":"Noisy headphones","description":"Wireless Bluetooth headphones with noise-cancelling technology","connection":{"wireless":true,"type":"Bluetooth"},"price":99.98,"stock":25,"colors":["black","silver"],"max_level":[80,90,100,120]}]'
OK

Get all maximum values for the second product.

redis> JSON.GET key $.[1].max_level
"[[80,90,100,120]]"

Update the `max_level` field of the product: remove an unavailable value and add a newly available value.

redis> JSON.ARRPOP key $.[1].max_level 0
1) "80"

Get the updated array.

redis> JSON.GET key $.[1].max_level
"[[90,100,120]]"

Now insert a new lowest value.

redis> JSON.ARRINSERT key $.[1].max_level 0 85
1) (integer) 4

Get the updated array.

redis> JSON.GET key $.[1].max_level
"[[85,90,100,120]]"

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the popped JSON value as a string, or `null` if the matching value is not an array.

-tab-sep-

[Array reply](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the popped JSON value as a string, or `null` if the matching value is not an array.

## See also

[`JSON.ARRAPPEND`](/content/commands/json.arrappend.md) | [`JSON.ARRINDEX`](/content/commands/json.arrindex.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
