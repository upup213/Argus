> 来源：Redis 官方文档（英文）
> 原文路径：commands/blmpop.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

`BLMPOP` is the blocking variant of [`LMPOP`](/content/commands/lmpop.md).

When any of the lists contains elements, this command behaves exactly like [`LMPOP`](/content/commands/lmpop.md).
When used inside a [`MULTI`](/content/commands/multi.md)/[`EXEC`](/content/commands/exec.md) block or a Lua script, this command behaves exactly like [`LMPOP`](/content/commands/lmpop.md).
When all lists are empty, Redis will block the connection until another client pushes to it or until the `timeout` (a double value specifying the maximum number of seconds to block) elapses.
A `timeout` of zero can be used to block indefinitely.

See [`LMPOP`](/content/commands/lmpop.md) for more information.

## Required arguments

timeout

The maximum time to block, in seconds. A timeout of `0` blocks indefinitely.

numkeys

The number of keys that follow.

key [key ...]

One or more keys of lists to operate on.

LEFT | RIGHT

The end of the list to pop elements from: `LEFT` (head) or `RIGHT` (tail).

## Optional arguments

COUNT count

The number of elements to pop. Defaults to 1.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Nil reply](../../develop/reference/protocol-spec#bulk-strings): when no element could be popped and the _timeout_ is reached.
* [Array reply](../../develop/reference/protocol-spec#arrays): a two-element array with the first element being the name of the key from which elements were popped, and the second element being an array of the popped elements.

-tab-sep-

One of the following:
* [Null reply](../../develop/reference/protocol-spec#nulls): when no element could be popped and the _timeout_ is reached.
* [Array reply](../../develop/reference/protocol-spec#arrays): a two-element array with the first element being the name of the key from which elements were popped, and the second element being an array of the popped elements.
