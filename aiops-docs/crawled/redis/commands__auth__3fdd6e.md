> 来源：Redis 官方文档（英文）
> 原文路径：commands/auth.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The AUTH command authenticates the current connection in two cases:

1. If the Redis server is password protected via the `requirepass` option.
2. A Redis 6.0 instance, or greater, is using the [Redis ACL system](/content/operate/oss_and_stack/management/security/acl.md).

Redis versions prior of Redis 6 were only able to understand the one argument
version of the command:

AUTH "temp-pass"

This form just authenticates against the password set with `requirepass`.
In this configuration Redis will deny any command executed by the just
connected clients, unless the connection gets authenticated via `AUTH`.

If the password provided via AUTH matches the password in the configuration file, the server replies with the `OK` status code and starts accepting commands.
Otherwise, an error is returned and the clients needs to try a new password.

When Redis ACLs are used, the command should be given in an extended way:

AUTH "test-user" "strong_password"

In order to authenticate the current connection with one of the connections
defined in the ACL list (see [`ACL SETUSER`](/content/commands/acl-setuser.md)) and the official [ACL guide](/content/operate/oss_and_stack/management/security/acl.md) for more information.

When ACLs are used, the single argument form of the command, where only the password is specified, assumes that the implicit username is "default".

## Required arguments

password

The password to authenticate with. With `requirepass`, this is the server password; with ACLs, it is the user's password.

## Optional arguments

username

The ACL username to authenticate as. If omitted, the `default` user is used.

## Details

### Security notice

Because of the high performance nature of Redis, it is possible to try
a lot of passwords in parallel in very short time, so make sure to generate a
strong and very long password so that this attack is infeasible.
A good way to generate strong passwords is via the [`ACL GENPASS`](/content/commands/acl-genpass.md) command.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`, or an error if the password, or username/password pair, is invalid.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`, or an error if the password, or username/password pair, is invalid.
