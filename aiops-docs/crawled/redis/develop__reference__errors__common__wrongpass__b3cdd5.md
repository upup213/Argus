> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/wrongpass.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Redis returns this error from [`AUTH`](/content/commands/auth.md) or [`HELLO`](/content/commands/hello.md) when it can't authenticate you. For security, the message is the same in each of these cases:

- The password is wrong.
- The user doesn't exist.
- The user exists, but it's disabled.

```
WRONGPASS invalid username-password pair or user is disabled.
```

## In client libraries

## How to fix it

- **Check the credentials that your app uses.** Look for a password from a different environment, a space or newline at the end of the password, or a missing username. Without a username, `AUTH` checks the password of the `default` user.
- **Check that the user exists and is enabled.** An administrator can list the users with [`ACL USERS`](/content/commands/acl-users.md), and see a user's settings with [`ACL GETUSER`](/content/commands/acl-getuser.md). A disabled user has the `off` flag. To enable it, run `ACL SETUSER  on`.

You get a different error when you send a password to a server that doesn't have one:

```
ERR AUTH  called without any password configured for the default user. Are you sure your configuration is correct?
```

In that case, either remove the password from your app's configuration, or set a password on the server. See [access control lists (ACLs)](/content/operate/oss_and_stack/management/security/acl.md).
