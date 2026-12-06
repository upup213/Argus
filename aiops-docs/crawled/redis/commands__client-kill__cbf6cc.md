> 来源：Redis 官方文档（英文）
> 原文路径：commands/client-kill.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `CLIENT KILL` command closes a given client connection. This command support two formats, the old format:

    CLIENT KILL addr:port

The `ip:port` should match a line returned by the [`CLIENT LIST`](/content/commands/client-list.md) command (`addr` field).

The new format:

    CLIENT KILL   ... ...

With the new form it is possible to kill clients by different attributes
instead of killing just by address. See below for the list of supported filters.

It is possible to provide multiple filters at the same time. Multiple filters are combined using logical AND.

    CLIENT KILL addr 127.0.0.1:12345 type pubsub

is valid and will kill only a pubsub client with the specified address.

When the new form is used the command no longer returns `OK` or an error, but instead the number of killed clients, which may be zero.

## Optional arguments

Provide the legacy `ip:port` argument to close a client by address, or one or more of the following filters, which can be combined to select the clients to close.

ip:port

Close the client at the given address. This is the legacy single-argument form.

ID client-id

Close only the client with the given unique ID.

TYPE NORMAL | MASTER | SLAVE | REPLICA | PUBSUB

Close only clients of the given type.

USER username

Close only clients authenticated as the given ACL user.

ADDR ip:port

Close only clients connected from the given address.

LADDR ip:port

Close only clients connected to the given local (server) address.

SKIPME YES | NO

Whether to skip the calling client (`YES`, the default) or allow it to be closed too (`NO`).

MAXAGE maxage

Close only clients older than the given age, in seconds.

## Details

### CLIENT KILL and Redis Sentinel

Recent versions of Redis Sentinel (Redis 2.8.12 or greater) use CLIENT KILL
in order to kill clients when an instance is reconfigured, in order to
force clients to perform the handshake with one Sentinel again and update
its configuration.

### Notes

Due to the single-threaded nature of Redis, it is not possible to
kill a client connection while it is executing a command. From
the client point of view, the connection can never be closed
in the middle of the execution of a command. However, the client
will notice the connection has been closed only when the
next command is sent (and results in network error).

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` when called in 3 argument format and the connection has been closed.
* [Integer reply](../../develop/reference/protocol-spec#integers): when called in filter/value format, the number of clients killed.

-tab-sep-

One of the following:
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` when called in 3 argument format and the connection has been closed.
* [Integer reply](../../develop/reference/protocol-spec#integers): when called in filter/value format, the number of clients killed.
