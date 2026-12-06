> 来源：Redis 官方文档（英文）
> 原文路径：commands/brpoplpush.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

`BRPOPLPUSH` is the blocking variant of [`RPOPLPUSH`](/content/commands/rpoplpush.md).
When `source` contains elements, this command behaves exactly like [`RPOPLPUSH`](/content/commands/rpoplpush.md).
When used inside a [`MULTI`](/content/commands/multi.md)/[`EXEC`](/content/commands/exec.md) block or a Lua script, this command behaves exactly like [`RPOPLPUSH`](/content/commands/rpoplpush.md).
When `source` is empty, Redis will block the connection until another client
pushes to it or until `timeout` is reached.
A `timeout` of zero can be used to block indefinitely.

See [`RPOPLPUSH`](/content/commands/rpoplpush.md) for more information.

## Required arguments

source

The key of the source list.

destination

The key of the destination list.

timeout

The maximum time to block, in seconds. A timeout of `0` blocks indefinitely.

## Details

### Pattern: reliable queue

Please see the pattern description in the [`RPOPLPUSH`](/content/commands/rpoplpush.md) documentation.

### Pattern: circular list

Please see the pattern description in the [`RPOPLPUSH`](/content/commands/rpoplpush.md) documentation.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the element being popped from _source_ and pushed to _destination_.
* [Nil reply](../../develop/reference/protocol-spec#bulk-strings): the timeout is reached.

-tab-sep-

One of the following:
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the element being popped from _source_ and pushed to _destination_.
* [Null reply](../../develop/reference/protocol-spec#nulls): the timeout is reached.
