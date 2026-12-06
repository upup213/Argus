> 来源：Redis 官方文档（英文）
> 原文路径：commands/migrate.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Atomically transfer a key from a source Redis instance to a destination Redis
instance.
On success the key is deleted from the original instance and is guaranteed to
exist in the target instance.

The command is atomic and blocks the two instances for the time required to
transfer the key, at any given time the key will appear to exist in a given
instance or in the other instance, unless a timeout error occurs. In 3.2 and
above, multiple keys can be pipelined in a single call to `MIGRATE` by passing
the empty string ("") as key and adding the `KEYS` clause.

## Required arguments

host

The hostname or IP address of the destination Redis instance.

port

The port of the destination Redis instance.

key | ""

The key to migrate, or an empty string (`""`) when migrating multiple keys with the `KEYS` option.

destination-db

The database index to migrate the key into on the destination instance.

timeout

The maximum idle time for the transfer, in milliseconds.

## Optional arguments

COPY

Do not remove the key from the local instance.

REPLACE

Replace an existing key on the destination instance.

AUTH password

Authenticate to the destination instance with the given password. `AUTH` and `AUTH2` are mutually exclusive.

AUTH2 username password

Authenticate to the destination instance with the given username and password (ACL-style auth, Redis 6 or later).

KEYS key [key ...]

Migrate all the listed keys. Use this when the key argument is an empty string (`""`).

## Details

The command internally uses [`DUMP`](/content/commands/dump.md) to generate the serialized version of the key
value, and [`RESTORE`](/content/commands/restore.md) in order to synthesize the key in the target instance.
The source instance acts as a client for the target instance.
If the target instance returns OK to the [`RESTORE`](/content/commands/restore.md) command, the source instance
deletes the key using [`DEL`](/content/commands/del.md).

The timeout specifies the maximum idle time in any moment of the communication
with the destination instance in milliseconds.
This means that the operation does not need to be completed within the specified
amount of milliseconds, but that the transfer should make progresses without
blocking for more than the specified amount of milliseconds.

`MIGRATE` needs to perform I/O operations and to honor the specified timeout.
When there is an I/O error during the transfer or if the timeout is reached the
operation is aborted and the special error - `IOERR` returned.
When this happens the following two cases are possible:

* The key may be on both the instances.
* The key may be only in the source instance.

It is not possible for the key to get lost in the event of a timeout, but the
client calling `MIGRATE`, in the event of a timeout error, should check if the
key is _also_ present in the target instance and act accordingly.

When any other error is returned (starting with `ERR`) `MIGRATE` guarantees that
the key is still only present in the originating instance (unless a key with the
same name was also _already_ present on the target instance).

If there are no keys to migrate in the source instance `NOKEY` is returned.
Because missing keys are possible in normal conditions, from expiry for example,
`NOKEY` isn't an error.

### Migrating multiple keys with a single command call

Starting with Redis 3.0.6 `MIGRATE` supports a new bulk-migration mode that
uses pipelining in order to migrate multiple keys between instances without
incurring in the round trip time latency and other overheads that there are
when moving each key with a single `MIGRATE` call.

In order to enable this form, the `KEYS` option is used, and the normal *key*
argument is set to an empty string. The actual key names will be provided
after the `KEYS` argument itself, like in the following example:

    MIGRATE 192.168.1.34 6379 "" 0 5000 KEYS key1 key2 key3

When this form is used the `NOKEY` status code is only returned when none
of the keys is present in the instance, otherwise the command is executed, even if
just a single key exists.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` on success.
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings): `NOKEY` when no keys were found in the source instance.

-tab-sep-

One of the following:
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` on success.
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings): `NOKEY` when no keys were found in the source instance.
