> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.del.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Delete a value

[Examples](#examples)

## Required arguments

key

is key to modify.

## Optional arguments

path

is JSONPath to specify. Default is root `$`. Nonexisting paths are ignored.

> [!NOTE]
>
> Deleting an object's root is equivalent to deleting the key from Redis.
> If `JSON.DEL` deletes a value and leaves the root object or array empty,
> the key is also deleted from Redis.

## Examples

Delete a value

Create a JSON document.

redis> JSON.SET doc $ '{"a": 1, "nested": {"a": 2, "b": 3}}'
OK

Delete specified values.

redis> JSON.DEL doc $..a
(integer) 2

Get the updated document.

redis> JSON.GET doc $
"[{\"nested\":{\"b\":3}}]"

Delete the last value from the root object.

redis> JSON.SET doc $ '{"a": 1}'
OK
redis> JSON.DEL doc $.a
(integer) 1
redis> EXISTS doc
(integer) 0

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the number of paths deleted (0 or more).

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): the number of paths deleted (0 or more).

## See also

[`JSON.SET`](/content/commands/json.set.md) | [`JSON.ARRLEN`](/content/commands/json.arrlen.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
