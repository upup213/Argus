> 来源：Redis 官方文档（英文）
> 原文路径：commands/unlink.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

This command is very similar to [`DEL`](/content/commands/del.md): it removes the specified keys.
Just like [`DEL`](/content/commands/del.md) a key is ignored if it does not exist. However the command
performs the actual memory reclaiming in a different thread, so it is not
blocking, while [`DEL`](/content/commands/del.md) is. This is where the command name comes from: the
command just unlinks the keys from the keyspace. The actual removal
will happen later asynchronously.

## Required arguments

key [key ...]

One or more keys to delete asynchronously.

## Examples

redis> SET key1 "Hello"
OK
redis> SET key2 "World"
OK
redis> UNLINK key1 key2 key3
(integer) 2

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of keys that were unlinked.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of keys that were unlinked.
