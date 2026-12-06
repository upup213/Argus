> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/1.19.1/reference/cli/redis-di-describe-context.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Describes a single context from the `~/.redis-di` context file, showing its API connection details.
See the [CLI reference overview](/content/integrate/redis-data-integration/1.19.1/reference/cli/_index.md#contexts)
for more about contexts.

## Usage

```
redis-di describe-context  [flags]
```

## Options

This command takes only the
[global options](/content/integrate/redis-data-integration/1.19.1/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di describe-context prod
```
