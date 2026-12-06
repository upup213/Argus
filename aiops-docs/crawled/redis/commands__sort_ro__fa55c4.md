> 来源：Redis 官方文档（英文）
> 原文路径：commands/sort_ro.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Read-only variant of the [`SORT`](/content/commands/sort.md) command. It is exactly like the original [`SORT`](/content/commands/sort.md) but refuses the `STORE` option and can safely be used in read-only replicas.

Since the original [`SORT`](/content/commands/sort.md) has a `STORE` option it is technically flagged as a writing command in the Redis command table. For this reason read-only replicas in a Redis Cluster will redirect it to the master instance even if the connection is in read-only mode (see the [`READONLY`](/content/commands/readonly.md) command of Redis Cluster).

The `SORT_RO` variant was introduced in order to allow [`SORT`](/content/commands/sort.md) behavior in read-only replicas without breaking compatibility on command flags.

See original [`SORT`](/content/commands/sort.md) for more details.

## Required arguments

key

The name of the key to sort. It may hold a list, set, or sorted set.

## Optional arguments

BY pattern

Sort by the values of the external keys matched by `pattern` (each `*` is replaced by an element) instead of by the elements themselves. A pattern with no `*`, or a hash-field pattern that resolves the same for all elements, skips sorting.

LIMIT offset count

Return a slice of the sorted result: skip `offset` elements and return up to `count`.

GET pattern [GET pattern ...]

Return the values of the external keys matched by `pattern` for each sorted element. Use `GET #` to also return the element itself. May be given multiple times.

ASC | DESC

Sort in ascending (`ASC`, the default) or descending (`DESC`) order.

ALPHA

Sort the elements lexicographically instead of numerically.

## Examples

```
SORT_RO mylist BY weight_*->fieldname GET object_*->fieldname
```

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a list of sorted elements.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): a list of sorted elements.
