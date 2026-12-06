> 来源：Redis 官方文档（英文）
> 原文路径：commands/brpop.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

`BRPOP` is a blocking list pop primitive.
It is the blocking version of [`RPOP`](/content/commands/rpop.md) because it blocks the connection when there
are no elements to pop from any of the given lists.
An element is popped from the tail of the first list that is non-empty, with the
given keys being checked in the order that they are given.

See the [BLPOP documentation](/content/commands/blpop.md) for the exact semantics, since `BRPOP` is
identical to [`BLPOP`](/content/commands/blpop.md) with the only difference being that it pops elements from
the tail of a list instead of popping from the head.

## Required arguments

key [key ...]

One or more keys of lists to operate on.

timeout

The maximum time to block, in seconds. A timeout of `0` blocks indefinitely.

## Examples

```
redis> DEL list1 list2
(integer) 0
redis> RPUSH list1 a b c
(integer) 3
redis> BRPOP list1 list2 0
1) "list1"
2) "c"
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Nil reply](../../develop/reference/protocol-spec#bulk-strings): no element could be popped and the timeout expired.
* [Array reply](../../develop/reference/protocol-spec#arrays): the key from which the element was popped and the value of the popped element

-tab-sep-

One of the following:
* [Null reply](../../develop/reference/protocol-spec#nulls): no element could be popped and the timeout expired.
* [Array reply](../../develop/reference/protocol-spec#arrays): the key from which the element was popped and the value of the popped element
