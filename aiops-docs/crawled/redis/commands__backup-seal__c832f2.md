> 来源：Redis 官方文档（英文）
> 原文路径：commands/backup-seal.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Freezes the current backup, producing the final immutable file set: the BASE snapshot, the incremental append-only file (INCR), and a standalone manifest.

## Examples

```
127.0.0.1:6379> BACKUP SEAL
OK
```

## Details

`BACKUP SEAL` moves the backup state machine from `incrementing` to `sealed`. Restore loads `BASE + INCR`, so the restored dataset reflects the state at the seal boundary, not merely the earlier BASE snapshot. Sealing performs the following steps:

* Flushes and fsyncs the current INCR file.
* Hard-links the INCR file into the backup directory.
* Writes a standalone manifest that references only this backup's `{BASE, INCR}` file set.
* Rotates the live AOF when AOF persistence is enabled.
* Stops and removes the temporary AOF state when the backup created it for an `appendonly no` instance.

After sealing, the file set is complete and immutable. The data plane can copy the files reported by [`BACKUP LIST`](/content/commands/backup-list.md), then call [`BACKUP CLEANUP`](/content/commands/backup-cleanup.md) to release them.

For the full workflow and restore procedure, see [Redis persistence](/content/operate/oss_and_stack/management/persistence.md#online-backups-with-the-backup-command-family).

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

## See also

[`BACKUP START`](/content/commands/backup-start.md) | [`BACKUP STATUS`](/content/commands/backup-status.md) | [`BACKUP LIST`](/content/commands/backup-list.md) | [`BACKUP ABORT`](/content/commands/backup-abort.md) | [`BACKUP CLEANUP`](/content/commands/backup-cleanup.md)

## Related topics

- [Redis persistence](/content/operate/oss_and_stack/management/persistence.md)
