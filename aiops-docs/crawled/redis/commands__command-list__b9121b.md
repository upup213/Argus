> 来源：Redis 官方文档（英文）
> 原文路径：commands/command-list.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return an array of the Redis server's command names.

## Optional arguments

FILTERBY MODULE module-name | ACLCAT category | PATTERN pattern

Filter the listed commands by module (`MODULE`), [ACL category](/content/operate/oss_and_stack/management/security/acl.md#command-categories) (`ACLCAT`), or a glob-style name pattern (`PATTERN`).

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a list of command names.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): a list of command names.
