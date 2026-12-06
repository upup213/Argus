> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/1.19.1/reference/cli/redis-di-use-context.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Sets a context in the `~/.redis-di` context file to be the active one, so its connection details are
used by subsequent commands. Create or update a context with
[`set-context`](/content/integrate/redis-data-integration/1.19.1/reference/cli/redis-di-set-context.md).

## Usage

```
redis-di use-context  [flags]
```

## Options

This command takes only the
[global options](/content/integrate/redis-data-integration/1.19.1/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di use-context prod
```
