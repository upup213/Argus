> 来源：Redis 官方文档（英文）
> 原文路径：commands/evalsha_ro.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This is a read-only variant of the [`EVALSHA`](/content/commands/evalsha.md) command that cannot execute commands that modify data.

For more information about when to use this command vs [`EVALSHA`](/content/commands/evalsha.md), please refer to [Read-only scripts](/content/develop/programmability/_index.md#read-only-scripts).

For more information about [`EVALSHA`](/content/commands/evalsha.md) scripts please refer to [Introduction to Eval Scripts](/content/develop/programmability/eval-intro.md).

## Required arguments

sha1

The SHA1 digest of a read-only script previously cached with `SCRIPT LOAD` or `EVAL_RO`.

numkeys

The number of key names that follow. Arguments after the keys are passed as regular arguments.

## Optional arguments

key [key ...]

The key names the script accesses, provided to it via the Lua `KEYS` global variable. There must be exactly `numkeys` of them.

arg [arg ...]

Additional arguments provided to the script via the Lua `ARGV` variable.

## Redis Software and Redis Cloud compatibility

## Return information

The return value depends on the script that was executed.

-tab-sep-

The return value depends on the script that was executed.
