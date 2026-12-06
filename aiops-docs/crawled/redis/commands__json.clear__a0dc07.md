> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.clear.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Clear container values (arrays/objects) and set numeric values to `0`

[Examples](#examples)

## Required arguments

key

is key to parse.

## Optional arguments

path

is JSONPath to specify. Default is root `$`. Nonexisting paths are ignored.

> [!NOTE]
>
> Already cleared values are ignored for empty containers and zero numbers.

## Examples

Clear container values and set numeric values to 0

Create a JSON document.

redis> JSON.SET doc $ '{"obj":{"a":1, "b":2}, "arr":[1,2,3], "str": "foo", "bool": true, "int": 42, "float": 3.14}'
OK

Clear all container values. This returns the number of objects with cleared values.

redis> JSON.CLEAR doc $.*
(integer) 4

Get the updated document. Note that numeric values have been set to `0`.

redis> JSON.GET doc $
"[{\"obj\":{},\"arr\":[],\"str\":\"foo\",\"bool\":true,\"int\":0,\"float\":0}]"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the number of matching JSON arrays and objects cleared plus the number of matching JSON numerical values zeroed.

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the number of matching JSON arrays and objects cleared plus the number of matching JSON numerical values zeroed.

## See also

[`JSON.ARRINDEX`](/content/commands/json.arrindex.md) | [`JSON.ARRINSERT`](/content/commands/json.arrinsert.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
