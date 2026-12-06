> 来源：Redis 官方文档（英文）
> 原文路径：commands/backup-status.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Reports the current backup state.

## Examples

```
127.0.0.1:6379> BACKUP STATUS
1) "state"
2) "incrementing"
3) "error"
4) ""
5) "start_time"
6) "1717921800"
7) "end_time"
8) "0"
```

## Details

`BACKUP STATUS` reports the current state of the backup state machine along with timing and error information. The reply contains the following fields:

| Field | Description |
|:------|:------------|
| `state` | The current backup state (see below). |
| `error` | The error message if the backup failed; an empty string otherwise. |
| `start_time` | The Unix time, in seconds, when the current backup started; `0` if no backup has started. |
| `end_time` | The Unix time, in seconds, when the current backup was sealed; `0` if it has not been sealed. |

The `state` field is one of the following:

| State | Description |
|:------|:------------|
| `idle` | No backup is in progress. |
| `pending` | A backup was requested but is waiting for an append-only file rewrite (AOFRW) to become available. |
| `snapshotting` | Redis is producing the BASE snapshot. |
| `incrementing` | The BASE snapshot is complete and pinned; Redis is accumulating incremental writes and waiting to be sealed. |
| `sealed` | The backup is frozen; the file set is complete and immutable, awaiting data-plane consumption and cleanup. |
| `failed` | The backup failed or was aborted. A new backup can be started. |

For lightweight monitoring, `INFO persistence` also exposes a `backup_in_progress` boolean. Full backup state, error, and timestamps are available only through `BACKUP STATUS`.

For the full workflow, see [Redis persistence](/content/operate/oss_and_stack/management/persistence.md#online-backups-with-the-backup-command-family).

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a flat array of field-value pairs describing the current backup state.

-tab-sep-

[Map reply](../../develop/reference/protocol-spec#maps): a map of fields to values describing the current backup state.

## See also

[`BACKUP START`](/content/commands/backup-start.md) | [`BACKUP SEAL`](/content/commands/backup-seal.md) | [`BACKUP LIST`](/content/commands/backup-list.md) | [`BACKUP ABORT`](/content/commands/backup-abort.md) | [`BACKUP CLEANUP`](/content/commands/backup-cleanup.md)

## Related topics

- [Redis persistence](/content/operate/oss_and_stack/management/persistence.md)
