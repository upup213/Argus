> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.strappend.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Appends a string to JSON strings at the paths matching a given path expression.

[Examples](#examples)

## Required arguments

key

is a Redis key storing a value of type JSON.

value

is a string to append to the JSON strings at the paths matching `path`.

> [!NOTE] About using strings with JSON commands
> To specify a string as an array value to append, wrap the quoted string with an additional set of single quotes. Example: `'"silver"'`. For more detailed use, see [Examples](#examples).

## Optional arguments

path

is either

- A JSONPath expression
  - The root "`$`", or any string that starts with "`$.`" or "`$[`".
  - Resolves to all matching locations in `key`.
- A legacy path expression
  - Any string that does not match the JSONPath syntax above.
  - Allow the leading "`.`" to be omitted (for example, "`name`" and "`.name`" are equivalent).
  - Resolves to only the first matching location in `key`.

Default: "`.`" (legacy path pointing to the root of the document).

Starting with Redis 8.12, if the [`json-auto-create-deep-paths`](/content/develop/data-types/json/configuration.md#json-auto-create-deep-paths) configuration parameter is enabled and `path` doesn't exist, `JSON.STRAPPEND` creates the missing objects, starts the new location as an empty string, and appends to it. The key must already exist. See [Auto-create missing paths](/content/develop/data-types/json/configuration.md#auto-create-missing-paths).

## Examples

redis> JSON.SET doc $ '{"a":"foo", "nested": {"a": "hello"}, "nested2": {"a": 31}}'
OK
redis> JSON.STRAPPEND doc $..a '"baz"'
1) (integer) 6
2) (integer) 8
3) (nil)
redis> JSON.GET doc $
"[{\"a\":\"foobaz\",\"nested\":{\"a\":\"hellobaz\"},\"nested2\":{\"a\":31}}]"

## Redis Software and Redis Cloud compatibility

## Return information

If `path` is a JSONPath expression:

- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if `key` does not exist.
- An empty [array reply](/content/develop/reference/protocol-spec.md#arrays) if `path` has no matches.
- An [array reply](/content/develop/reference/protocol-spec.md#arrays) where each array element corresponds to one match:
  - [`nil`](/content/develop/reference/protocol-spec.md#null-bulk-strings) if the match is not a string.
  - An [integer reply](/content/develop/reference/protocol-spec.md#integers): the new length of the string.

If `path` is a legacy path expression:

- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if `key` does not exist.
- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if `path` has no matches.
- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if the first match is not a string.
- An [integer reply](/content/develop/reference/protocol-spec.md#integers): the new length of the string at the first match.

-tab-sep-

If `path` is a JSONPath expression:

- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if `key` does not exist.
- An empty [array reply](/content/develop/reference/protocol-spec.md#arrays) if `path` has no matches.
- An [array reply](/content/develop/reference/protocol-spec.md#arrays) where each array element corresponds to one match:
  - [`nil`](/content/develop/reference/protocol-spec.md#nulls) if the match is not a string.
  - An [integer reply](/content/develop/reference/protocol-spec.md#integers): the new length of the string.

If `path` is a legacy path expression:

- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if `key` does not exist.
- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if `path` has no matches.
- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if the first match is not a string.
- An [integer reply](/content/develop/reference/protocol-spec.md#integers): the new length of the string at the first match.

## See also

[`JSON.STRLEN`](/content/commands/json.strlen.md) | [`JSON.ARRAPPEND`](/content/commands/json.arrappend.md)

## Related topics

* [The JSON data type](/content/develop/data-types/json/_index.md)
* [JSONPath](/content/develop/data-types/json/path.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
