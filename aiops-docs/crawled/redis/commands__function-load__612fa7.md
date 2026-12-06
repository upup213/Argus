> 来源：Redis 官方文档（英文）
> 原文路径：commands/function-load.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Load a library to Redis.

The command takes one required parameter: the source code that implements the library. The library payload must start with a _shebang_ statement that provides the library metadata, including the engine to use and the library name.

Use this shebang format:

`#! name=`.

Currently, `` must be `lua`.

For the Lua engine, the implementation should declare one or more entry points to the library with the [`redis.register_function()`](/content/develop/programmability/lua-api.md#redis.register_function) API.
Once loaded, you can call the functions in the library with the [`FCALL`](/content/commands/fcall.md) or [`FCALL_RO`](/content/commands/fcall_ro.md) commands, as appropriate.

For more information please refer to [Introduction to Redis Functions](/content/develop/programmability/functions-intro.md).

## Required arguments

function-code

The library's source code. It must begin with a Shebang statement that declares the engine and library name, for example `#!lua name=mylib`.

## Optional arguments

REPLACE

Replace an existing library that has the same name.

## Examples

The following example will create a library named `mylib` with a single function, `myfunc`, that returns the first argument it gets.

```
redis> FUNCTION LOAD "#!lua name=mylib \n redis.register_function('myfunc', function(keys, args) return args[1] end)"
mylib
redis> FCALL myfunc 0 hello
"hello"
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

- [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings): the library name that was loaded.
- [Simple error string](/content/develop/reference/protocol-spec.md#simple-errors) in the following circumstances: an invalid engine-name was provided,
the library's name already exists without the `REPLACE` modifier,
a function in the library is created with a name that already exists in another library (even when `REPLACE` is specified),
the engine failed in creating the library's functions (for example, because of a compilation error), or
no functions were declared by the library.

-tab-sep-

One of the following:

- [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings): the library name that was loaded.
- [Simple error string](/content/develop/reference/protocol-spec.md#simple-errors) in the following circumstances: an invalid engine-name was provided,
the library's name already exists without the `REPLACE` modifier,
a function in the library is created with a name that already exists in another library (even when `REPLACE` is specified),
the engine failed in creating the library's functions (for example, because of a compilation error), or
no functions were declared by the library.
