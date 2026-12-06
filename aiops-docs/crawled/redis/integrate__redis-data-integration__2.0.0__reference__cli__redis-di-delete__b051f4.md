> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/2.0.0/reference/cli/redis-di-delete.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Deleting a pipeline is currently not supported, and the `redis-di delete` command is no longer
available.

To stop a pipeline and discard its configuration, deploy an empty configuration instead:

```bash
redis-di deploy --empty
```

See [Clear a pipeline](/content/integrate/redis-data-integration/2.0.0/data-pipelines/deploy.md#clear-a-pipeline)
for what this removes and what it keeps, and
[`redis-di deploy`](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di-deploy.md)
for the command's options.
