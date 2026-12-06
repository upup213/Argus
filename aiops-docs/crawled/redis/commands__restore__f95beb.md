> 来源：Redis 官方文档（英文）
> 原文路径：commands/restore.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Create a key associated with a value that is obtained by deserializing the
provided serialized value (obtained via [`DUMP`](/content/commands/dump.md)).

If `ttl` is 0 the key is created without any expire, otherwise the specified
expire time (in milliseconds) is set.

If the `ABSTTL` modifier was used, `ttl` should represent an absolute
[Unix timestamp](http://en.wikipedia.org/wiki/Unix_time) (in milliseconds) in which the key will expire.

For eviction purposes, you may use the `IDLETIME` or `FREQ` modifiers. See
[`OBJECT`](/content/commands/object.md) for more information.

`RESTORE` will return a "Target key name is busy" error when `key` already
exists unless you use the `REPLACE` modifier.

`RESTORE` checks the RDB version and data checksum.
If they don't match an error is returned.

## Required arguments

key

The name of the key to create.

ttl

The time to live for the key, in milliseconds. `0` means no expiration. With `ABSTTL`, this is an absolute Unix timestamp in milliseconds.

serialized-value

The serialized value, as produced by `DUMP`.

## Optional arguments

REPLACE

Replace the key if it already exists.

ABSTTL

Interpret `ttl` as an absolute Unix timestamp in milliseconds rather than a relative time.

IDLETIME seconds

Set the key's idle time (for LRU eviction) to this many seconds.

FREQ frequency

Set the key's access-frequency counter (for LFU eviction) to this value.

## Examples

```
redis> DEL mykey
0
redis> RESTORE mykey 0 "\n\x17\x17\x00\x00\x00\x12\x00\x00\x00\x03\x00\
                        x00\xc0\x01\x00\x04\xc0\x02\x00\x04\xc0\x03\x00\
                        xff\x04\x00u#<\xc0;.\xe9\xdd"
OK
redis> TYPE mykey
list
redis> LRANGE mykey 0 -1
1) "1"
2) "2"
3) "3"
```

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
