> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/classes/readers/commandoverrider.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `CommandOverrider` allows you to override and customize Redis commands.

1. Pass the `CommandOverrider` to the [`GearsBuilder.CreateGearsBuilder()`](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/classes/gearsbuilder/creategearsbuilder.md) function in your Java code.
1. Call the [`register()`](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/classes/gearsbuilder/register.md) function.
1. Run `RG.JEXECUTE` to register your code.

> [!NOTE]
> If you register code that uses `CommandOverrider`, its `reader` value is `"CommandReader"` when you run the `RG.DUMPREGISTRATIONS` command, not `"CommandOverrider"`.

## Parameters

| Name | Type | Description |
|------|------|-------------|
| command | string | The command to override |
| prefix | string | Only override the command for keys that start with this string |

## Output records

Outputs a record with the command's name and arguments.

## Example

The following example shows how to override the `HSET` command so that it also adds a `last_modified` timestamp for "user:" hashes.

Add some user data as a hash:

```sh
redis> HSET user:1 name "morgan" posts 201
(integer) 2
```

Example code:

```java
// Create the reader that will pass data to the pipe
CommandOverrider overrider = new CommandOverrider();
// Override the HSET command
overrider.setCommand("HSET");
// Only override HSET for keys that start with "user:"
overrider.setPrefix("user:");

// Create the data pipe builder
GearsBuilder.CreateGearsBuilder(overrider).map(r-> {
    // Get the operation arguments
    ArrayList operationArguments = new ArrayList();
    for (int i = 1; i < r.length; i++) {
        operationArguments.add(new String((byte[]) r[i], StandardCharsets.UTF_8));
    }

    // Add a last-modified field and a corresponding timestamp to the operation arguments
    operationArguments.add("last-modified");
    operationArguments.add(Long.toString(System.currentTimeMillis()));

    // Run the enriched HSET operation
    Object reply = GearsBuilder.callNext(operationArguments.toArray(new String[0]));

    return reply.toString();
}).register(ExecutionMode.SYNC);
```

After you register the previous code with the `RG.JEXECUTE` command, try to update the user's data with `HSET` to test it:

```sh
redis> HSET user:1 posts 234
"OK"
```

Now the user's profile should have the updated value for `posts` and a `last_modified` timestamp:

```sh
redis> HGETALL user:1
1) "name"
2) "morgan"
3) "posts"
4) "234"
5) "last_modified"
6) "1643237927663"
```
