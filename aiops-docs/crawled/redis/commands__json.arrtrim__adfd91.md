> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.arrtrim.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Trim an array so that it contains only the specified inclusive range of elements

[Examples](#examples)

## Required arguments

key

is key to modify.

## Optional arguments

path

is JSONPath to specify. Default is root `$`.

start

is index of the first element to keep (previous elements are trimmed). Default is 0.

stop

is the index of the last element to keep (following elements are trimmed), including the last element. Default is 0. Negative values are interpreted as starting from the end.

> [!NOTE] About out-of-range indexes
> JSON.ARRTRIM is extremely forgiving, and using it with out-of-range indexes does not produce an error. Note a few differences between how RedisJSON v2.0 and legacy versions handle out-of-range indexes.
>
> Behavior as of RedisJSON v2.0:
>
> * If `start` is larger than the array's size or `start` > `stop`, returns 0 and an empty array.
> * If `start` is < 0, then start from the end of the array.
> * If `stop` is larger than the end of the array, it is treated like the last element.

## Examples

Trim an array to a specific set of values

Create two headphone products with maximum sound levels.

redis> JSON.SET key $
"[{\"name\":\"Healthy headphones\",\"description\":\"Wireless Bluetooth headphones with noise-cancelling technology\",\"connection\":{\"wireless\":true,\"type\":\"Bluetooth\"},\"price\":99.98,\"stock\":25,\"colors\":[\"black\",\"silver\"],\"max_level\":[60,70,80]},{\"name\":\"Noisy headphones\",\"description\":\"Wireless Bluetooth headphones with noise-cancelling technology\",\"connection\":{\"wireless\":true,\"type\":\"Bluetooth\"},\"price\":99.98,\"stock\":25,\"colors\":[\"black\",\"silver\"],\"max_level\":[85,90,100,120]}]"
OK

Add new sound level values to the second product.

redis> JSON.ARRAPPEND key $.[1].max_level 140 160 180 200 220 240 260 280
1) (integer) 12

Get the updated array.

redis> JSON.GET key $.[1].max_level
"[[85,90,100,120,140,160,180,200,220,240,260,280]]"

Keep only the values between the fifth and the ninth element, inclusive of that last element.

redis> JSON.ARRTRIM key $.[1].max_level 4 8
1) (integer) 5

Get the updated array.

redis> JSON.GET key $.[1].max_level
"[[140,160,180,200,220]]"

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the array's new size, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the array's new size, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

-tab-sep-

With `$`-based path argument (default): [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the array's new size, or `null` if the matching value is not an array.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the array's new size, or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not an array.

## See also

[`JSON.ARRINDEX`](/content/commands/json.arrindex.md) | [`JSON.ARRINSERT`](/content/commands/json.arrinsert.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
