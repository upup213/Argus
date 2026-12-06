> 来源：Redis 官方文档（英文）
> 原文路径：commands/fcall_ro.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This is a read-only variant of the [`FCALL`](/content/commands/fcall.md) command that cannot execute commands that modify data.

For more information about when to use this command vs [`FCALL`](/content/commands/fcall.md), please refer to [Read-only scripts](/content/develop/programmability/_index.md#read-only_scripts).

For more information please refer to [Introduction to Redis Functions](/content/develop/programmability/functions-intro.md).

## Required arguments

function

The name of the function to call. It must be a read-only function.

numkeys

The number of key names that follow. Arguments after the keys are passed as regular arguments.

## Optional arguments

key [key ...]

The key names the function accesses, provided to it via the Lua `KEYS` global variable. There must be exactly `numkeys` of them.

arg [arg ...]

Additional arguments provided to the function via the Lua `ARGV` variable.

## Redis Software and Redis Cloud compatibility

## Return information

The return value depends on the function that was executed.

-tab-sep-

The return value depends on the function that was executed.
