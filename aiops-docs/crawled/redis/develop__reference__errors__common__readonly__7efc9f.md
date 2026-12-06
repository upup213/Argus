> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/readonly.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Redis returns this error when you send a command that changes data to a replica. A replica keeps a copy of a primary's data, and by default it's read-only. Only the primary accepts writes.

```
READONLY You can't write against a read only replica.
```

A Lua function, or a script that starts with a `#!lua` line, gets the same error on a replica before it starts, unless it has the `no-writes` flag. A script without that line gets the error when it calls a command that changes data, with the script's details added to the end.

## In client libraries

## Example

```
> SET mykey "value"
(error) READONLY You can't write against a read only replica.
> GET mykey
"value"
```

## How to fix it

Check which node you're connected to with [`ROLE`](/content/commands/role.md). A replica replies with `slave` as the first item.

- **You meant to connect to the primary.** Check the host and port in your app's configuration.
- **The primary changed.** After a failover, a replica becomes the new primary, and the old primary can come back as a replica. An app that connects to a fixed address then ends up on a replica. Use a client that finds the current primary for you, through [Redis Sentinel](/content/operate/oss_and_stack/management/sentinel.md).

Don't make the replica writable to work around this error. The `replica-read-only no` setting exists for historical reasons, and writes to a replica can make its data differ from the primary's. See [Read-only replica](/content/operate/oss_and_stack/management/replication.md#read-only-replica).
