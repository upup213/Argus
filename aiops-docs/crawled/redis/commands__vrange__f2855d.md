> 来源：Redis 官方文档（英文）
> 原文路径：commands/vrange.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `VRANGE` command provides a stateless iterator for the elements inside a vector set. It allows you to retrieve all the elements inside a vector set in small amounts for each call, without an explicit cursor, and with guarantees about what you will miss in case the vector set is changing (elements added and/or removed) during the iteration.

The command returns elements in lexicographical order, using byte-by-byte comparison (like `memcmp()`) to establish a total order among elements.

## Required arguments

key

The name of the vector set key from which to retrieve elements.

start

The starting point of the lexicographical range. Can be:
- A string prefixed with `[` for inclusive range (e.g., `[Redis`)
- A string prefixed with `(` for exclusive range (e.g., `(a7`)
- The special symbol `-` to indicate the minimum element

end

The ending point of the lexicographical range. Can be:
- A string prefixed with `[` for inclusive range
- A string prefixed with `(` for exclusive range
- The special symbol `+` to indicate the maximum element

## Optional arguments

count

The maximum number of elements to return. If `count` is negative, the command returns all elements in the specified range (which may block the server for a long time with large sets).

## Examples

Retrieve the first 10 elements starting from the string "Redis" (inclusive):

```
VRANGE word_embeddings [Redis + 10
```

Iterate through all elements, 10 at a time:

```
VRANGE mykey - + 10
```

Continue iteration from the last element of the previous result (exclusive):

```
VRANGE mykey (a7 + 10
```

Return all elements in the set (use with caution):

```
VRANGE mykey - + -1
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

- [Array reply](/content/develop/reference/protocol-spec.md#arrays) of elements in lexicographical order within the specified range.
- [Array reply](/content/develop/reference/protocol-spec.md#arrays) (empty array) if the key doesn't exist.

-tab-sep-

One of the following:

- [Array reply](/content/develop/reference/protocol-spec.md#arrays) of elements in lexicographical order within the specified range.
- [Array reply](/content/develop/reference/protocol-spec.md#arrays) (empty array) if the key doesn't exist.

## Behavior

- **Iteration guarantees**: Each range will produce exactly the elements that were present in the range at the moment the `VRANGE` command was executed.
- **Concurrent modifications**: Elements removed or added during iteration may or may not be returned, depending on when they were modified.
- **Empty key**: If the key doesn't exist, returns an empty array.

## Related topics

- [Vector sets](/content/develop/data-types/vector-sets/_index.md)
