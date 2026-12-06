> 来源：Redis 官方文档（英文）
> 原文路径：commands/eval_ro.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Runs a read-only Lua script. Unlike EVAL, this command can’t run commands that modify data.

For more information about when to use this command versus [`EVAL`](/content/commands/eval.md), please refer to [Read-only scripts](/content/develop/programmability/_index.md#read-only-scripts).

For more information about [`EVAL`](/content/commands/eval.md) scripts please refer to [Introduction to Eval Scripts](/content/develop/programmability/eval-intro.md).

## Required arguments

script

The Lua script to evaluate. It must not modify data.

numkeys

The number of key names that follow. Arguments after the keys are passed as regular arguments.

## Optional arguments

key [key ...]

The key names the script accesses, provided to it via the Lua `KEYS` global variable. There must be exactly `numkeys` of them.

arg [arg ...]

Additional arguments provided to the script via the Lua `ARGV` variable.

## Examples

```
> SET mykey "Hello"
OK
> EVAL_RO "return redis.call('GET', KEYS[1])" 1 mykey
"Hello"
> EVAL_RO "return redis.call('DEL', KEYS[1])" 1 mykey
(error) ERR Error running script (call to b0d697da25b13e49157b2c214a4033546aba2104): @user_script:1: @user_script: 1: Write commands are not allowed from read-only scripts.
```

## Redis Software and Redis Cloud compatibility

## Return information

The return value depends on the script that was executed.

-tab-sep-

The return value depends on the script that was executed.
