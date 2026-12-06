> 来源：Redis 官方文档（英文）
> 原文路径：commands/acl-users.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The command shows a list of all the usernames of the currently configured
users in the Redis ACL system.

## Examples

```
> ACL USERS
1) "anna"
2) "antirez"
3) "default"
```

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): list of existing ACL users.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): list of existing ACL users.
