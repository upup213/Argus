> 来源：Redis 官方文档（英文）
> 原文路径：commands/spersist.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Removes the existing expiration from one or more set members. This turns each member from _volatile_ (a member with an expiration) back into _persistent_ (a member with no TTL, which never expires).

## Required arguments

key

The name of the key that holds the set.

MEMBERS nummembers member [member ...]

The set members to remove the expiration from. `nummembers` is the number of members, followed by that many member names.

## Examples

```redis
redis> SADD myset member1 member2
(integer) 2
redis> SEXPIRE myset 300 MEMBERS 2 member1 member2
1) (integer) 1
2) (integer) 1
redis> SPERSIST myset MEMBERS 1 member2
1) (integer) 1
redis> STTL myset MEMBERS 2 member1 member2
1) (integer) 300
2) (integer) -1
redis> SPERSIST myset MEMBERS 2 member2 member3
1) (integer) -1
2) (integer) -2
```

## Redis Software and Redis Cloud compatibility

## Return information

* [Array reply](/content/develop/reference/protocol-spec.md#arrays). For each member:
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-2` if no such member exists in the set, or the key does not exist.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-1` if the member exists but has no associated expiration.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `1` if the expiration was removed.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors):
    - if parsing failed, mandatory arguments are missing, unknown arguments are specified, or argument values are of the wrong type or out of range.
    - if the key exists but is not a set.

-tab-sep-

* [Array reply](/content/develop/reference/protocol-spec.md#arrays). For each member:
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-2` if no such member exists in the set, or the key does not exist.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-1` if the member exists but has no associated expiration.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `1` if the expiration was removed.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors):
    - if parsing failed, mandatory arguments are missing, unknown arguments are specified, or argument values are of the wrong type or out of range.
    - if the key exists but is not a set.

## See also

[`SEXPIRE`](/content/commands/sexpire.md) | [`SPEXPIRE`](/content/commands/spexpire.md) | [`SEXPIREAT`](/content/commands/sexpireat.md) | [`SPEXPIREAT`](/content/commands/spexpireat.md) | [`SADDEX`](/content/commands/saddex.md) | [`STTL`](/content/commands/sttl.md) | [`SPTTL`](/content/commands/spttl.md) | [`SEXPIRETIME`](/content/commands/sexpiretime.md) | [`SPEXPIRETIME`](/content/commands/spexpiretime.md)

## Related topics

- [Set member expiration](/content/develop/data-types/sets.md#member-expiration)
