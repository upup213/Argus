> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/2.0.0/reference/cli/redis-di-stop.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Stops a pipeline. By default, the command waits for the pipeline to reach the `stopped` state before
returning.

## Usage

```
redis-di stop [pipeline] [flags]
```

The pipeline name is an optional argument that defaults to `default`.

## Options

| Option      | Description                                                                       |
| :---------- | :-------------------------------------------------------------------------------- |
| `--source`  | Target only this source instead of the whole pipeline.                            |
| `--wait`    | Wait for the pipeline to reach the expected state (default `true`).               |
| `--timeout` | Maximum time to wait for the pipeline to reach the expected state (default `2m`). |

This command also accepts the
[global options](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di stop

# Stop only source mysql
redis-di stop --source mysql
```
