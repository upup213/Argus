> 来源：Redis 官方文档（英文）
> 原文路径：commands/hello.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Switches to a different protocol version, optionally authenticates the connection and sets the connection name. When you call HELLO with no arguments, or with a protocol version (2 or 3) and optional authentication information, the command also returns server and connection properties.

Redis 6 and later support two protocols: RESP2 and RESP3. RESP3 lets Redis return more semantic replies. For example, [HGETALL](/content/commands/hgetall.md) returns a [map](/content/develop/reference/protocol-spec.md#maps) instead of an [array](/content/develop/reference/protocol-spec.md#arrays), so a client library does not need command-specific logic to convert the reply into a hash before returning it to the caller.

In Redis 6+, connections start in RESP2 mode, so clients implementing RESP2 do
not need to updated or changed.

## Optional arguments

protover

The RESP protocol version to switch to (`2` or `3`). Required if any other option is given.

AUTH username password

Authenticate the connection in addition to switching to the specified protocol version. This makes calling [`AUTH`](/content/commands/auth.md) before `HELLO` unnecessary when setting up a new connection. Note that the `username` can be set to "default" to authenticate against a server that does not use ACLs, but rather the simpler `requirepass` mechanism of Redis prior to version 6.

SETNAME clientname

Set the name of the current connection. This is equivalent to calling [`CLIENT SETNAME`](/content/commands/client-setname.md).

## Details

`HELLO` always replies with a list of current server and connection properties,
such as: version, loaded modules, client ID, replication role and so on.
When called without any arguments in Redis 6.2 or greater and its default use of RESP2
protocol, the reply looks like this:

    > HELLO
     1) "server"
     2) "redis"
     3) "version"
     4) "8.8.0"
     5) "proto"
     6) (integer) 2
     7) "id"
     8) (integer) 5
     9) "mode"
    10) "standalone"
    11) "role"
    12) "master"
    13) "modules"
    14) ...

Clients that want to handshake using the RESP3 mode need to call the `HELLO`
command and specify the value "3" as the `protover` argument, like so:

    > HELLO 3
    1# "server" => "redis"
    2# "version" => "8.8.0"
    3# "proto" => (integer) 3
    4# "id" => (integer) 10
    5# "mode" => "standalone"
    6# "role" => "master"
    7# "modules" => ...

Because `HELLO` replies with useful information, and given that `protover` is
optional or can be set to "2", client library authors may consider using this
command instead of the canonical [`PING`](/content/commands/ping.md) when setting up the connection.

## Redis Software and Redis Cloud compatibility

## Return information

[Map reply](../../develop/reference/protocol-spec#maps): a list of server properties.
[Simple error reply](../../develop/reference/protocol-spec#simple-errors): if the `protover` requested does not exist.

-tab-sep-

[Map reply](../../develop/reference/protocol-spec#maps): a list of server properties.
[Simple error reply](../../develop/reference/protocol-spec#simple-errors): if the `protover` requested does not exist.
