> 来源：Redis 官方文档（英文）
> 原文路径：commands/command-getkeysandflags.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`COMMAND GETKEYSANDFLAGS` is a helper command to let you find the keys from a full Redis `command`, together with flags that indicate what each key is used for.

[COMMAND](/content/commands/command.md) describes how Redis identifies key names for each command, including `firstkey`, [key specifications](/content/develop/reference/key-specs.md#logical-operation-flags), and `movablekeys`. For some commands, Redis can identify the keys only by parsing the full command. Use [COMMAND GETKEYS](/content/commands/command-getkeys.md) or COMMAND GETKEYSANDFLAGS to get key names directly from the Redis command parser.

Refer to [key specifications](/content/develop/reference/key-specs.md#logical-operation-flags) for information about the meaning of the key flags.

## Required arguments

command

The name of the command to analyze.

## Optional arguments

arg [arg ...]

The arguments that would be passed to the command.

## Examples

redis> COMMAND GETKEYS MSET a b c d e f
1) "a"
2) "c"
3) "e"
redis> COMMAND GETKEYS EVAL "not consulted" 3 key1 key2 key3 arg1 arg2 arg3 argN
1) "key1"
2) "key2"
3) "key3"
redis> COMMAND GETKEYSANDFLAGS LMOVE mylist1 mylist2 left left
1) 1) "mylist1"
   2) 1) RW
      2) access
      3) delete
2) 1) "mylist2"
   2) 1) RW
      2) insert

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a list of keys from the given command and their usage flags.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): a list of keys from the given command and their usage flags.
