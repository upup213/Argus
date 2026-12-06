> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/err-unknown-command.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Redis returns this error when it doesn't recognize the command you sent. The message repeats the command name and its first arguments, so you can see exactly what the server received. For a command without arguments, the message ends after the command name: `ERR unknown command 'FOO'`.

```
ERR unknown command 'FOO', with args beginning with: 'bar'
```

## In client libraries

## Example

```
> FOO bar
(error) ERR unknown command 'FOO', with args beginning with: 'bar'
```

A command that has subcommands, such as `CONFIG`, gives a similar error for a subcommand it doesn't know:

```
> CONFIG FOO
(error) ERR unknown subcommand 'FOO'. Try CONFIG HELP.
```

## How to fix it

- **The command name is misspelled.** Check the name on the command's page, such as [`GET`](/content/commands/get.md).
- **The command is newer than your server.** Each command page shows the version that added the command, under **Available since**. To find your server's version, run [`INFO server`](/content/commands/info.md) and look at the `redis_version` field. Upgrade the server if you need the command.
- **The command needs a feature that the server doesn't include.** For example, `JSON.SET` and `FT.SEARCH` only work when the server includes JSON and Redis Search. Some Redis builds and packages don't include them. To see which modules the server has loaded, run [`MODULE LIST`](/content/commands/module-list.md).
- **The server's configuration renamed or disabled the command.** The `rename-command` setting can give a command a different name, or remove it. See [Disallowing specific commands](/content/operate/oss_and_stack/management/security/_index.md#disallowing-specific-commands).

In a transaction, an unknown command also makes [`EXEC`](/content/commands/exec.md) fail with [`EXECABORT`](/content/develop/reference/errors/common/execabort.md).
