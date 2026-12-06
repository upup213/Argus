> 来源：Redis 官方文档（英文）
> 原文路径：commands/fcall.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Invoke a function.

Functions are loaded to the server with the [`FUNCTION LOAD`](/content/commands/function-load.md) command.
The first argument is the name of a loaded function.

The second argument is the number of input key name arguments, followed by all the keys accessed by the function.
In Lua, these input keys names are available to the function as a table that is the callback's first argument.

**Important:**
To ensure the correct execution of functions, both in standalone and clustered deployments, all the key names that a function accesses must be explicitly provided as input key arguments.
The function should only access keys whose names are given as input arguments.
Functions should never access keys with programmatically-generated names or based on the contents of data structures stored in the database.

Any additional input arguments should not represent names of keys.
These are regular arguments and are passed in a Lua table as the callback's second argument.

For more information please refer to the [Redis Programmability](/content/develop/programmability/_index.md) and [Introduction to Redis Functions](/content/develop/programmability/functions-intro.md) pages.

## Required arguments

function

The name of the function to call.

numkeys

The number of key names that follow. Arguments after the keys are passed as regular arguments.

## Optional arguments

key [key ...]

The key names the function accesses, provided to it via the Lua  `KEYS` global variable. There must be exactly `numkeys` of them.

arg [arg ...]

Additional arguments provided to the function via the Lua `ARGV` variable.

## Examples

The following example will create a library named `mylib` with a single function, `myfunc`, that returns the first argument it gets.

```
redis> FUNCTION LOAD "#!lua name=mylib \n redis.register_function('myfunc', function(keys, args) return args[1] end)"
"mylib"
redis> FCALL myfunc 0 hello
"hello"
```

## Redis Software and Redis Cloud compatibility

## Return information

The return value depends on the function that was executed.

-tab-sep-

The return value depends on the function that was executed.
