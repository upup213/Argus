> 来源：Redis 官方文档（英文）
> 原文路径：commands/function-list.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return information about loaded functions and libraries.

For more information see [Introduction to Redis Functions](/content/develop/programmability/functions-intro.md).

## Optional arguments

LIBRARYNAME library-name-pattern

List only libraries whose names match the given pattern.

WITHCODE

Include the source code of each library in the reply.

## Details

The following information is provided for each of the libraries in the response:

* `library_name:` the name of the library.
* `engine:` the engine of the library.
* `functions:` the list of functions in the library.
  Each function has the following fields:
  * `name:` the name of the function.
  * `description:` the function's description.
  * `flags:` an array of [function flags](/content/develop/programmability/functions-intro.md#function-flags).
* `library_code:` the library's source code (when given the `WITHCODE` modifier).

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): information about loaded functions and libraries.

-tab-sep-

[Map reply](../../develop/reference/protocol-spec#maps): information about loaded functions and libraries.
