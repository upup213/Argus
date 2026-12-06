> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/busykey.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Redis returns this error when [`RESTORE`](/content/commands/restore.md) would create a key that already exists. `RESTORE` creates a key from a value that [`DUMP`](/content/commands/dump.md) serialized. By default, it doesn't overwrite an existing key.

```
BUSYKEY Target key name already exists.
```

## In client libraries

## Example

```
> SET mykey "value"
OK
> RESTORE mykey 0 ""
(error) BUSYKEY Target key name already exists.
```

## How to fix it

- **To replace the existing key,** add the `REPLACE` option: `RESTORE mykey 0 "" REPLACE`.
- **To keep the existing key,** restore the value under a different key name.

[`MIGRATE`](/content/commands/migrate.md), which moves keys to another Redis server, also has a `REPLACE` option for keys that already exist on the target server.
