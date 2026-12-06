> 来源：Redis 官方文档（英文）
> 原文路径：commands/sexpiretime.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the absolute Unix timestamp, in seconds since the Unix epoch, at which one or more set members expire.

See also the [`SPEXPIRETIME`](/content/commands/spexpiretime.md) command, which returns the same information with millisecond resolution.

## Required arguments

key

The name of the key that holds the set.

MEMBERS nummembers member [member ...]

The set members to retrieve the expiration time for. `nummembers` is the number of members, followed by that many member names.

## Examples

```redis
redis> SADD myset member1 member2
(integer) 2
redis> SEXPIRE myset 300 MEMBERS 1 member1
1) (integer) 1
redis> SEXPIRETIME myset MEMBERS 3 member1 member2 member3
1) (integer) 1792684428
2) (integer) -1
3) (integer) -2
```

## Redis Software and Redis Cloud compatibility

## Return information

* [Array reply](/content/develop/reference/protocol-spec.md#arrays). For each member:
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-2` if no such member exists in the set, or the key does not exist.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-1` if the member exists but has no associated expiration.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): the expiration time, as a Unix timestamp in seconds.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors):
    - if parsing failed, mandatory arguments are missing, unknown arguments are specified, or argument values are of the wrong type or out of range.
    - if the key exists but is not a set.

-tab-sep-

* [Array reply](/content/develop/reference/protocol-spec.md#arrays). For each member:
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-2` if no such member exists in the set, or the key does not exist.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-1` if the member exists but has no associated expiration.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): the expiration time, as a Unix timestamp in seconds.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors):
    - if parsing failed, mandatory arguments are missing, unknown arguments are specified, or argument values are of the wrong type or out of range.
    - if the key exists but is not a set.

## See also

[`SEXPIRE`](/content/commands/sexpire.md) | [`SPEXPIRE`](/content/commands/spexpire.md) | [`SEXPIREAT`](/content/commands/sexpireat.md) | [`SPEXPIREAT`](/content/commands/spexpireat.md) | [`SADDEX`](/content/commands/saddex.md) | [`STTL`](/content/commands/sttl.md) | [`SPTTL`](/content/commands/spttl.md) | [`SPEXPIRETIME`](/content/commands/spexpiretime.md) | [`SPERSIST`](/content/commands/spersist.md)

## Related topics

- [Set member expiration](/content/develop/data-types/sets.md#member-expiration)
