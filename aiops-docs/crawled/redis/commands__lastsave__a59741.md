> 来源：Redis 官方文档（英文）
> 原文路径：commands/lastsave.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return the UNIX TIME of the last DB save executed with success.
A client may check if a [`BGSAVE`](/content/commands/bgsave.md) command succeeded reading the `LASTSAVE` value,
then issuing a [`BGSAVE`](/content/commands/bgsave.md) command and checking at regular intervals every N
seconds if `LASTSAVE` changed. Redis considers the database saved successfully at startup.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): UNIX TIME of the last DB save executed with success.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): UNIX TIME of the last DB save executed with success.
