> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/loading.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Redis returns this error while it's loading your data into memory. This happens when the server starts and reads its data files from disk. It can also happen on a replica while it loads a full copy of the data from its primary. Most commands fail until loading finishes.

```
LOADING Redis is loading the dataset in memory
```

## In client libraries

## Example

Most commands, including `PING`, return this error while Redis is loading. A few commands, such as `INFO`, still work:

```
> GET mykey
(error) LOADING Redis is loading the dataset in memory
> PING
(error) LOADING Redis is loading the dataset in memory
> INFO persistence
# Persistence
loading:1
...
```

## How to fix it

Wait for loading to finish, and then send the command again. The bigger your dataset is, the longer loading takes. To follow the progress, run [`INFO persistence`](/content/commands/info.md). `loading:1` means that Redis is still loading, and `loading_eta_seconds` estimates the time left.

In your app, treat this error as temporary, and retry the command after a delay. See [Retry with backoff](/content/develop/clients/error-handling.md#pattern-3-retry-with-backoff).
