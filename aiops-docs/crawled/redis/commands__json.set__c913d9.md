> 来源：Redis 官方文档（英文）
> 原文路径：commands/json.set.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Set or replace the value at each location resolved by `path`.

If the key does not exist, a new JSON document can be created only by setting the root path (`$` or `.`).

`JSON.SET` can also create new object members when the parent object exists.

Starting with Redis 8.12, if the [`json-auto-create-deep-paths`](/content/develop/data-types/json/configuration.md#json-auto-create-deep-paths) configuration parameter is enabled, `JSON.SET` also creates missing parent objects, and can create a new key from a path other than the root. See [Auto-create missing paths](/content/develop/data-types/json/configuration.md#auto-create-missing-paths).

[Examples](#examples)

## Required arguments

key

is a new key to create or an existing JSON key to modify.

path

A JSONPath expression that resolves to zero or more locations within the JSON document.

- The root of the document is specified as `$` or `.`.
- If `path` resolves to one or more existing locations, the value at each matched location is replaced with `value`.
- If the final token of `path` is a non-existing object member and the parent location exists and is an object, the member is created and set to `value`.
- If any intermediate path element does not exist, the path cannot be created, and the command returns nil. If `json-auto-create-deep-paths` is enabled, the command creates the missing objects instead.

Optional arguments `NX` and `XX` modify this behavior for both new keys and existing JSON keys.

value

A valid JSON value to set at the specified path.

The value can be a scalar (string, number, boolean, or null) or a compound value such as an object or array.

## Optional arguments

NX

Sets the value only if `path` has no matches.

XX

Sets the value only if `path` has one or more matches.

FPHA

Force floating point homogeneous arrays (FPHAs) to use a specified FP type. Added in Redis 8.8.

The available types offer a trade-off between precision and memory footprint. FP64 (64-bit) and FP32 (32-bit) provide higher precision for scientific and general computing workloads. BF16 and FP16 (both 16-bit) use half the memory of FP32 and require less memory, making them well suited for AI training and inference. A common strategy is to store and compute in BF16/FP16 for speed while accumulating results in FP32 to maintain accuracy.

Since JSON's numeric representation is textual, Redis cannot always infer the best FP type to use for FPHAs (for example, for vector embeddings). If your JSON was generated from an array of FP values with a given FP type, you should pass this type here.

If at least one of the specified values within the given FPHA doesn’t fit into the type specified (an overflow situation), the command will issue
a "`value out of range`" error.

## Examples

Replace an existing value

redis> JSON.SET doc $ '{"a":2}'
OK
redis> JSON.SET doc $.a '3'
OK
redis> JSON.GET doc $
"[{\"a\":3}]"

Add a new value

redis> JSON.SET doc $ '{"a":2}'
OK
redis> JSON.SET doc $.b '8'
OK
redis> JSON.GET doc $
"[{\"a\":2,\"b\":8}]"

Add a new value with FPHA

redis> JSON.SET doc $ '[[1,2,3,4e3],[5,6.0,7,8]]' FPHA FP16
OK
redis> JSON.GET doc $
"[[[1.0,2.0,3.0,4000.0],[5.0,6.0,7.0,8.0]]]"

Update multiple matches

redis> JSON.SET doc $ '{"f1": {"a":1}, "f2":{"a":2}}'
OK
redis> JSON.SET doc $..a 3
OK
redis> JSON.GET doc
"{\"f1\":{\"a\":3},\"f2\":{\"a\":3}}"

path does not exist and cannot be created

redis> JSON.SET doc $ 1
OK
redis> JSON.SET doc $.x.y 2
(nil)

create missing parent objects (requires json-auto-create-deep-paths)

redis> JSON.SET doc $ '{"a":{}}'
OK
redis> JSON.SET doc $.a.b.c 5
OK
redis> JSON.GET doc $
"[{\"a\":{\"b\":{\"c\":5}}}]"

XX condition unmet

redis> JSON.SET nonexistentkey $ 5 XX
(nil)
redis> JSON.GET nonexistentkey
(nil)

key does not exist and path is not root

redis> JSON.SET nonexistentkey $.x 5
(error) ERR new objects must be created at the root

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Null reply](/content/develop/reference/protocol-spec.md#nulls): if `key` exists but `path` does not exist and cannot be created, or if an `NX` or `XX` condition is unmet.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) expected ...` - if the value is invalid.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) Error occurred on position ... expected ...` - if the path is invalid.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) ERR new objects must be created at the root` - if `key` does not exist and `path` is not root (`$` or `.`). If `json-auto-create-deep-paths` is enabled, only if `path` also contains an array index or recursive descent (`..`).
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) ERR recursion limit exceeded` - if `json-auto-create-deep-paths` is enabled and creating `path` would exceed the nesting depth limit.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) ERR wrong static path` - if a dynamic path expression has no matching locations.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) ERR index out of bounds` - if the path refers to an array index outside the array bounds.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) value out of range for ...` - if one or more values of a FP array are out of range for the given type.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Null reply](/content/develop/reference/protocol-spec.md#nulls): if `key` exists but `path` does not exist and cannot be created, or if an `NX` or `XX` condition is unmet.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) expected ...` - if the value is invalid.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) Error occurred on position ... expected ...` - if the path is invalid.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) ERR new objects must be created at the root` - if `key` does not exist and `path` is not root (`$` or `.`). If `json-auto-create-deep-paths` is enabled, only if `path` also contains an array index or recursive descent (`..`).
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) ERR recursion limit exceeded` - if `json-auto-create-deep-paths` is enabled and creating `path` would exceed the nesting depth limit.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) ERR wrong static path` - if a dynamic path expression has no matching locations.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) ERR index out of bounds` - if the path refers to an array index outside the array bounds.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): `(error) value out of range for ...` - if one or more values of a FP array are out of range for the given type.

## See also

[`JSON.GET`](/content/commands/json.get.md) | [`JSON.MGET`](/content/commands/json.mget.md)

## Related topics

* [RedisJSON](/content/develop/data-types/json/_index.md)
* [Index and search JSON documents](/content/develop/ai/search-and-query/indexing/_index.md)
