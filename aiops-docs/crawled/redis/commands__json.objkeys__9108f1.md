> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.objkeys.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the key names of JSON objects at the paths matching a given path expression.

> [!NOTE]
> A JSON object is a structure within a JSON document that contains an unordered set of key-value pairs (also called name-value pairs). Do not confuse Redis keys with JSON object keys.

[Examples](#examples)

## Required arguments

key

is a Redis key storing a value of type JSON.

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

## Examples

redis> JSON.SET doc $ '{"a":[3], "nested": {"a": {"b":2, "c": 1}}}'
OK
redis> JSON.OBJKEYS doc $..a
1) (nil)
2) 1) "b"
   2) "c"

## Redis Software and Redis Cloud compatibility

## Return information

If `path` is a JSONPath expression:

- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if `key` does not exist.
- An empty [array reply](/content/develop/reference/protocol-spec.md#arrays) if `path` has no matches.
- An [array reply](/content/develop/reference/protocol-spec.md#arrays) where each array element corresponds to one match:
  - [`nil`](/content/develop/reference/protocol-spec.md#null-bulk-strings) if the match is not an object.
  - An [array reply](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) containing the object's key names if the match is an object.

If `path` is a legacy path expression:

- [`nil`](/content/develop/reference/protocol-spec.md#null-bulk-strings) if `key` does not exist.
- [`nil`](/content/develop/reference/protocol-spec.md#null-bulk-strings) if `path` has no matches.
- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if the first match is not an object.
- An [array reply](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) containing the object's key names of the first match.

-tab-sep-

If `path` is a JSONPath expression:

- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if `key` does not exist.
- An empty [array reply](/content/develop/reference/protocol-spec.md#arrays) if `path` has no matches.
- An [array reply](/content/develop/reference/protocol-spec.md#arrays) where each array element corresponds to one match:
  - [`nil`](/content/develop/reference/protocol-spec.md#nulls) if the match is not an object.
  - An [array reply](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) containing the object's key names if the match is an object.

If `path` is a legacy path expression:

- [`nil`](/content/develop/reference/protocol-spec.md#nulls) if `key` does not exist.
- [`nil`](/content/develop/reference/protocol-spec.md#nulls) if `path` has no matches.
- A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) if the first match is not an object.
- An [array reply](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) containing the object's key names of the first match.

## See also

[`JSON.OBJLEN`](/content/commands/json.objlen.md)

## Related topics

* [The JSON data type](/content/develop/data-types/json/_index.md)
* [JSONPath](/content/develop/data-types/json/path.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
