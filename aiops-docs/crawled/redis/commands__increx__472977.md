> 来源：Redis 官方文档（英文）
> 原文路径：commands/increx.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Increments or decrements the numeric value stored at `key` by the specified amount, with optional upper/lower bounds and expiration control, in a single atomic operation.
If the key does not exist, it is set to `0` before performing the operation.
An error is returned if the key contains a value of the wrong type or a string that cannot be interpreted as a number.

Unlike [`INCR`](/content/commands/incr.md) and [`INCRBY`](/content/commands/incrby.md), `INCREX` returns an array of two elements: the new value of the key after the increment, and the increment that was actually applied. When the computed result would fall outside an explicit `LBOUND`/`UBOUND` or the type limits, the default is to skip the operation and reply with `[current_value, 0]`, leaving the key and its TTL untouched. The `SATURATE` flag changes this behavior so the result is capped at the bound instead.

## Required arguments

key

The name of the key to increment.

## Optional arguments

BYFLOAT increment | BYINT increment

Specifies the increment amount and type:

* `BYFLOAT increment`: increment the value by the given long-double float. The key's existing value may be either an integer or a float, since integers can be promoted to floats losslessly. Results that would produce NaN or Infinity are rejected.
* `BYINT increment`: increment the value by the given 64-bit signed integer. The increment may be negative to decrement the value. `BYINT` requires the key's existing value to be integer-typed; a stored float such as `"1.5"` cannot be parsed back as an integer. This is consistent with [`INCR`](/content/commands/incr.md)/[`INCRBY`](/content/commands/incrby.md) (integer-only) and [`INCRBYFLOAT`](/content/commands/incrbyfloat.md) (accepts both).

If neither `BYFLOAT` nor `BYINT` is specified, the key is incremented by `1` in integer mode. `BYFLOAT` and `BYINT` are mutually exclusive.

LBOUND lowerbound

Sets a lower bound for the resulting value. If the computed result would fall below `lowerbound`, the operation is skipped and the reply is `[current_value, 0]` (or use the `SATURATE` flag to floor the result at `lowerbound` instead). When omitted, the bound is `LLONG_MIN` in integer mode or `-LDBL_MAX` in `BYFLOAT` mode. `LBOUND` must be less than or equal to `UBOUND` when both are specified.

UBOUND upperbound

Sets an upper bound for the resulting value. If the computed result would exceed `upperbound`, the operation is skipped and the reply is `[current_value, 0]` (or use the `SATURATE` flag to cap the result at `upperbound` instead). When omitted, the bound is `LLONG_MAX` in integer mode or `LDBL_MAX` in `BYFLOAT` mode. `UBOUND` must be greater than or equal to `LBOUND` when both are specified.

SATURATE

When specified, an out-of-bounds result is capped at `UBOUND` or floored at `LBOUND` (or saturated to the type limits when no explicit bound is given). The second element of the reply reflects the saturated delta. An error is returned if the delta cannot be represented as a 64-bit signed integer in integer mode, or would produce Infinity in `BYFLOAT` mode. Any expiration option is still applied as specified.

A bound violation includes both exceeding an explicit `LBOUND`/`UBOUND` and overflowing the type limits when no explicit bound is given.

expiration flags

The `INCREX` command supports a set of options that modify its expiration behavior:

* `EX seconds`: set the specified expiration time in seconds (a positive integer).
* `PX milliseconds`: set the specified expiration time in milliseconds (a positive integer).
* `EXAT unix-time-seconds`: set the specified Unix time in seconds (a positive integer) at which the key will expire.
* `PXAT unix-time-milliseconds`: set the specified Unix time in milliseconds (a positive integer) at which the key will expire.
* `PERSIST`: remove the expiration associated with the key.

When no expiration option is given, the key's existing TTL (if any) is preserved.

ENX

Only sets the TTL/expiration if the key currently has no TTL/expiration. If the key already has a TTL, the increment is still applied but the TTL is left unchanged. `ENX` can ensure that a window counter rate limiter's TTL is set only when it is created, and not reset on subsequent token requests.`ENX` must be combined with `EX`, `PX`, `EXAT`, or `PXAT` and is incompatible with `PERSIST`.

## Examples

Default increment (by 1), starting from 0 if the key does not exist:

redis> DEL mykey1
(integer) 0
redis> INCREX mykey1
1) (integer) 1
2) (integer) 1
redis> INCREX mykey1
1) (integer) 2
2) (integer) 1

Increment by a specific integer using `BYINT`, including a negative increment to decrement:

redis> SET mykey2 100
OK
redis> INCREX mykey2 BYINT 5
1) (integer) 105
2) (integer) 5
redis> INCREX mykey2 BYINT -10
1) (integer) 95
2) (integer) -10

Increment by a floating-point number using `BYFLOAT`:

redis> SET mykey3 1.5
OK
redis> INCREX mykey3 BYFLOAT 0.25
1) "1.75"
2) "0.25"

Set an expiration on every increment with `EX`:

redis> DEL mykey4
(integer) 0
redis> INCREX mykey4 BYINT 1 EX 100
1) (integer) 1
2) (integer) 1
redis> TTL mykey4
(integer) 100

Use `ENX` to set an expiration only when the key has no existing TTL. The increment is always applied regardless:

redis> SET mykey5 10
OK
redis> INCREX mykey5 BYINT 1 EX 100 ENX
1) (integer) 11
2) (integer) 1
redis> TTL mykey5
(integer) 100
redis> SET mykey5 10 EX 500
OK
redis> INCREX mykey5 BYINT 1 EX 10 ENX
1) (integer) 11
2) (integer) 1
redis> TTL mykey5
(integer) 500

Use `PERSIST` to remove the key's expiration while incrementing:

redis> SET mykey6 5 EX 1000
OK
redis> TTL mykey6
(integer) 1000
redis> INCREX mykey6 BYINT 1 PERSIST
1) (integer) 6
2) (integer) 1
redis> TTL mykey6
(integer) -1

Compare the default out-of-bounds behavior with `SATURATE` when the result would exceed `UBOUND`. By default the key is left untouched and the reply reports a zero delta; with `SATURATE` the result is capped at the bound and the reply reflects the saturated delta:

redis> SET mykey7 99
OK
redis> INCREX mykey7 BYINT 5 UBOUND 100
1) (integer) 99
2) (integer) 0
redis> SET mykey7 99
OK
redis> INCREX mykey7 BYINT 5 UBOUND 100 SATURATE
1) (integer) 100
2) (integer) 1

## Details

### Pattern: window counter rate limiter

A common rate-limiting pattern requires atomically incrementing a counter and setting its expiration. With plain [`INCR`](/content/commands/incr.md) and [`EXPIRE`](/content/commands/expire.md), this typically requires a Lua script to be atomic.

`INCREX` requires a single native command. `UBOUND` enforces the rate cap — by default, once the cap is reached the operation is skipped — and `ENX` ensures that a new window with the correct duration is created if the previous one has expired; if a window already exists, it won't be extended. When the counter has already reached the cap, `actual_increment` is `0`, giving the caller immediate feedback without extra reads or error handling:

```python
new_val, actual_incr = redis.execute_command(
    "INCREX", f"ratelimit:{user_id}",
    "BYINT", 1, "UBOUND", 100,
    "EX", 60, "ENX",
)
if actual_incr == 0:
    reject_request()  # rate limit exceeded
```

### Active-Active databases

In Active-Active databases, each replica enforces `LBOUND` and `UBOUND` against its own local value. Increments that different replicas accept concurrently can push the merged value above `UBOUND` or below `LBOUND` after the replicas synchronize. While the merged value is out of bounds, every replica rejects further increments until the value returns within bounds or the key expires.

For example, with two replicas and a key that starts at `0`:

```
Replica 1: INCREX k BYINT 6 UBOUND 10   ->  1) 6  2) 6
Replica 2: INCREX k BYINT 6 UBOUND 10   ->  1) 6  2) 6
After synchronization, both replicas:       k = 12
```

Each replica accepts its increment because its local result, `6`, is within the bound. The merged value, `12`, exceeds `UBOUND`.

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](/content/develop/reference/protocol-spec.md#arrays): a two-element array:

1. **New value** — the value of the key after the increment, or the unchanged current value when an out-of-bounds result caused the operation to be skipped.
2. **Actual increment** — the increment that was actually applied. May differ from the requested increment when `SATURATE` caps the result at a bound, and is always `0` when an out-of-bounds result caused the operation to be skipped.

Both elements are [Integer replies](/content/develop/reference/protocol-spec.md#integers) in integer mode (default or `BYINT`), or [Bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) representing the float values in `BYFLOAT` mode.

-tab-sep-

[Array reply](/content/develop/reference/protocol-spec.md#arrays): a two-element array:

1. **New value** — the value of the key after the increment, or the unchanged current value when an out-of-bounds result caused the operation to be skipped.
2. **Actual increment** — the increment that was actually applied. May differ from the requested increment when `SATURATE` caps the result at a bound, and is always `0` when an out-of-bounds result caused the operation to be skipped.

Both elements are [Integer replies](/content/develop/reference/protocol-spec.md#integers) in integer mode (default or `BYINT`), or [Double replies](/content/develop/reference/protocol-spec.md#doubles) in `BYFLOAT` mode.
