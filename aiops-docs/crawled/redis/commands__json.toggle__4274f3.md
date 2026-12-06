> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.toggle.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Toggle a Boolean value stored at `path`

[Examples](#examples)

## Required arguments

key

is key to modify.

## Optional arguments

path

is JSONPath to specify. Default is root `$`.

## Examples

Toggle a Boolean value stored at path

Create a JSON document.

redis> JSON.SET doc $ '{"bool": true}'
OK

Toggle the Boolean value.

redis> JSON.TOGGLE doc $.bool
1) (integer) 0

Get the updated document.

redis> JSON.GET doc $
"[{\"bool\":false}]"

Toggle the Boolean value.

redis> JSON.TOGGLE doc $.bool
1) (integer) 1

Get the updated document.

redis> JSON.GET doc $
"[{\"bool\":true}]"

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the new value (`0` if `false` or `1` if `true`), or `null` if the matching value is not Boolean.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the new value (`0` if `false` or `1` if `true`), or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not Boolean.

-tab-sep-

With `$`-based path argument (default): [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) or [null replies](/content/develop/reference/protocol-spec.md#nulls), where each element is the new value (`0` if `false` or `1` if `true`), or `null` if the matching value is not Boolean.

With `.`-based path argument: [Integer reply](/content/develop/reference/protocol-spec.md#integers) representing the new value (`0` if `false` or `1` if `true`), or [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not Boolean.

## See also

[`JSON.SET`](/content/commands/json.set.md) | [`JSON.GET`](/content/commands/json.get.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
