> 来源：Redis 官方文档（英文）
> 原文路径：commands/hotkeys-start.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Starts hotkeys tracking with specified metrics.

This command initiates a hotkey tracking session. You must specify which metrics to track using the required `METRICS` parameter.
An error is returned if a tracking session is already in progress.

The tracking session continues until manually stopped with [`HOTKEYS STOP`](/content/commands/hotkeys-stop.md) or automatically stopped after the specified duration.

## Required arguments

METRICS count [CPU] [NET]

**Required.** Specifies which metrics to track and how many hotkeys to track.

- `count` - The number of metrics to collect (required).
- `CPU` - Track hotkeys by CPU time percentage (optional).
- `NET` - Track hotkeys by network bytes percentage (optional).

At least one of `CPU` or `NET` must be specified.

## Optional arguments

COUNT

Specifies the value of K for the top-K hotkeys tracking.

DURATION

The duration in seconds for how long the hotkeys tracking should run. After this time period, tracking will automatically stop. If not specified, tracking continues until manually stopped with `HOTKEYS STOP`.

SAMPLE

Sampling ratio for probabilistic tracking. Each key is sampled with probability `1/ratio`. Higher values reduce performance impact but may miss some hotkeys. Lower values provide more accurate results but with higher performance cost.

SLOTS

Specifies which hash slots to track in a cluster environment. Takes a count followed by that many slot numbers. Only keys that hash to the specified slots will be tracked. Useful for tracking hotkeys on specific shards in a Redis cluster. Using `SLOTS` when not in cluster mode will result in an error.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

- [Simple string](/content/develop/reference/protocol-spec.md#simple-strings) reply: `OK` when tracking is successfully started.
- [Error reply](/content/develop/reference/protocol-spec.md#simple-errors): when invalid parameters are provided.

-tab-sep-

One of the following:

- [Simple string](/content/develop/reference/protocol-spec.md#simple-strings) reply: `OK` when tracking is successfully started.
- [Error reply](/content/develop/reference/protocol-spec.md#simple-errors): when invalid parameters are provided.
