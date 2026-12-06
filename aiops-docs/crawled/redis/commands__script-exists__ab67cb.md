> 来源：Redis 官方文档（英文）
> 原文路径：commands/script-exists.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns information about the existence of the scripts in the script cache.

This command accepts one or more SHA1 digests and returns a list of 1 and 0 values to indicate whether each script exists in the script cache. Before you run a pipeline, use this command to check whether Redis has loaded the scripts you need. For missing scripts, use [`SCRIPT LOAD`](/content/commands/script-load.md); then use [`EVALSHA`](/content/commands/evalsha.md) instead of [`EVAL`](/content/commands/eval.md) in the pipeline to save bandwidth.

For more information about [`EVAL`](/content/commands/eval.md) scripts see [Introduction to Eval Scripts](/content/develop/programmability/eval-intro.md).

## Required arguments

sha1 [sha1 ...]

One or more SHA1 digests to look up in the script cache.

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): an array of integers that correspond to the specified SHA1 digest arguments.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): an array of integers that correspond to the specified SHA1 digest arguments.
