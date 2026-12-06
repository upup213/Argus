> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.numincrby.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Increment the number value stored at `path` by `value`

[Examples](#examples)

## Required arguments

key

is key to modify.

path

is JSONPath to specify.

Starting with Redis 8.12, if the [`json-auto-create-deep-paths`](/content/develop/data-types/json/configuration.md#json-auto-create-deep-paths) configuration parameter is enabled and `path` doesn't exist, `JSON.NUMINCRBY` creates the missing objects and starts the new location at `0`, so the result is `value`. The key must already exist. See [Auto-create missing paths](/content/develop/data-types/json/configuration.md#auto-create-missing-paths).

value

is number value to increment.

## Examples

Increment number values

Create a document.

redis> JSON.SET doc . '{"a":"b","b":[{"a":2}, {"a":5}, {"a":"c"}]}'
OK

Increment a value of `a` object by 2. The command fails to find a number and returns `null`.

redis> JSON.NUMINCRBY doc $.a 2
"[null]"

Recursively find and increment a value of all `a` objects. The command increments numbers it finds and returns `null` for nonnumber values.

redis> JSON.NUMINCRBY doc $..a 2
"[null,4,7,null]"

## Redis Software and Redis Cloud compatibility

## Return information

With `$`-based path argument: [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) containing a JSON array with one element per matching path: the new value, or `null` if the matching value is not a number. The array is empty if no path matches.

With `.`-based path argument: [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) representing the stringified new value. If the path matches more than one number, the command updates all of them and returns the last new value. [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if no matching value is a number.

With either path argument: [simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if the key doesn't exist or the result is out of range.

-tab-sep-

The path syntax doesn't change the reply. [Array reply](/content/develop/reference/protocol-spec.md#arrays) with one element per matching path: an [integer reply](/content/develop/reference/protocol-spec.md#integers) or [double reply](/content/develop/reference/protocol-spec.md#doubles) containing the new value, or a [null reply](/content/develop/reference/protocol-spec.md#nulls) if the matching value is not a number. The array is empty if no path matches.

[Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if the key doesn't exist or the result is out of range.

## See also

[`JSON.ARRINDEX`](/content/commands/json.arrindex.md) | [`JSON.ARRINSERT`](/content/commands/json.arrinsert.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
