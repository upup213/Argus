> 来源：Redis 官方文档（英文）
> 原文路径：commands/client-setname.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `CLIENT SETNAME` command assigns a name to the current connection.

## Required arguments

connection-name

The name to assign to the current connection.

## Details
The assigned name is displayed in the output of [`CLIENT LIST`](/content/commands/client-list.md) so that it is possible to identify the client that performed a given connection.

For instance when Redis is used in order to implement a queue, producers and consumers of messages may want to set the name of the connection according to their role.

There is no limit to the length of the name that can be assigned if not the usual limits of the Redis string type (512 MB). However it is not possible to use spaces in the connection name as this would violate the format of the [`CLIENT LIST`](/content/commands/client-list.md) reply.

It is possible to entirely remove the connection name setting it to the empty string, that is not a valid connection name since it serves to this specific purpose.

The connection name can be inspected using [`CLIENT GETNAME`](/content/commands/client-getname.md).

Every new connection starts without an assigned name.

> [!TIP]
> Setting names to connections is a good way to debug connection leaks due to bugs in the application using Redis.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the connection name was successfully set.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the connection name was successfully set.
