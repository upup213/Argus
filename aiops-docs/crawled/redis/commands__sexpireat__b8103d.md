> 来源：Redis 官方文档（英文）
> 原文路径：commands/sexpireat.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This command works like [`SEXPIRE`](/content/commands/sexpire.md), but instead of a TTL in seconds, it takes the absolute [Unix time](https://en.wikipedia.org/wiki/Unix_time) at which the members expire, in seconds since the Unix epoch.

## Required arguments

key

The name of the key that holds the set.

unix-time-seconds

The expiration time, as a Unix timestamp in seconds. A time in the past removes the members immediately.

MEMBERS nummembers member [member ...]

The set members to specify expiration for. `nummembers` is the number of members, followed by that many member names.

## Optional arguments

The following options modify the command's behavior. They are mutually exclusive.

NX

For each specified member, apply the expiration only when the member has no expiration.

XX

For each specified member, apply the expiration only when the member has an existing expiration.

GT

For each specified member, apply the expiration only when the new expiration is greater than the current one. A member with no expiration is treated as having an infinite TTL for the purposes of `GT`.

LT

For each specified member, apply the expiration only when the new expiration is less than the current one. A member with no expiration is treated as having an infinite TTL for the purposes of `LT`.

## Examples

```redis
redis> SADD myset member1 member2
(integer) 2
redis> SEXPIREAT myset 4102444800 MEMBERS 1 member1
1) (integer) 1
redis> SEXPIRETIME myset MEMBERS 2 member1 member2
1) (integer) 4102444800
2) (integer) -1
redis> SEXPIREAT myset 1 MEMBERS 1 member2
1) (integer) 2
redis> SMEMBERS myset
1) "member1"
```

## Details

See [`SEXPIRE`](/content/commands/sexpire.md#details) for how member expiration interacts with other set commands. Use [`SEXPIRETIME`](/content/commands/sexpiretime.md) to read back the expiration time of a member.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array reply](/content/develop/reference/protocol-spec.md#arrays). For each member:
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-2` if no such member exists in the set, or the key does not exist.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `0` if the specified `NX`, `XX`, `GT`, or `LT` condition was not met.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `1` if the expiration time was set or updated.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `2` if the member was removed because the specified time is in the past.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors):
    - if parsing failed, mandatory arguments are missing, unknown arguments are specified, or argument values are of the wrong type or out of range.
    - if the key exists but is not a set.

-tab-sep-

One of the following:
* [Array reply](/content/develop/reference/protocol-spec.md#arrays). For each member:
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `-2` if no such member exists in the set, or the key does not exist.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `0` if the specified `NX`, `XX`, `GT`, or `LT` condition was not met.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `1` if the expiration time was set or updated.
    - [Integer reply](/content/develop/reference/protocol-spec.md#integers): `2` if the member was removed because the specified time is in the past.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors):
    - if parsing failed, mandatory arguments are missing, unknown arguments are specified, or argument values are of the wrong type or out of range.
    - if the key exists but is not a set.

## See also

[`SEXPIRE`](/content/commands/sexpire.md) | [`SPEXPIRE`](/content/commands/spexpire.md) | [`SPEXPIREAT`](/content/commands/spexpireat.md) | [`SADDEX`](/content/commands/saddex.md) | [`STTL`](/content/commands/sttl.md) | [`SPTTL`](/content/commands/spttl.md) | [`SEXPIRETIME`](/content/commands/sexpiretime.md) | [`SPEXPIRETIME`](/content/commands/spexpiretime.md) | [`SPERSIST`](/content/commands/spersist.md)

## Related topics

- [Set member expiration](/content/develop/data-types/sets.md#member-expiration)
