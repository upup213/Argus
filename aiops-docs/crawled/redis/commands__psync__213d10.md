> 来源：Redis 官方文档（英文）
> 原文路径：commands/psync.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Initiates a replication stream from the master.

The `PSYNC` command is called by Redis replicas for initiating a replication
stream from the master.

For more information about replication in Redis please check the
[replication page](/content/operate/oss_and_stack/management/replication.md).

## Required arguments

replicationid

The replication ID of the master.

offset

The replication offset to resume from.

## Redis Software and Redis Cloud compatibility

## Return information

**Non-standard return value**, a bulk transfer of the data followed by `PING` and write requests from the master.

-tab-sep-

**Non-standard return value**, a bulk transfer of the data followed by `PING` and write requests from the master.
