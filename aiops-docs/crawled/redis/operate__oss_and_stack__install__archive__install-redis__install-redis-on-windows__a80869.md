> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/install/archive/install-redis/install-redis-on-windows.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

## Run Redis on Windows using Memurai

Redis is now natively supported on Windows through [Memurai](https://www.memurai.com/), the official Redis partner for Windows compatibility.

## Run Redis on Windows using WSL (Windows Subsystem for Linux)

To install Redis on Windows using WSL, you'll first need to enable [WSL2](https://docs.microsoft.com/en-us/windows/wsl/install) (Windows Subsystem for Linux). WSL2 lets you run Linux binaries natively on Windows. For this method to work, you'll need to be running Windows 10 version 2004 and higher or Windows 11.

### Install or enable WSL2

Microsoft provides [detailed instructions for installing WSL](https://docs.microsoft.com/en-us/windows/wsl/install). Follow these instructions, and take note of the default Linux distribution it installs. This guide assumes Ubuntu.

### Install Redis

Once you're running Ubuntu on Windows, you can follow the steps detailed at [Install on Ubuntu/Debian](/content/operate/oss_and_stack/install/archive/install-redis/install-redis-on-linux.md#install-on-ubuntu-debian) to install recent stable versions of Redis from the official `packages.redis.io` APT repository.
Add the repository to the apt index, update it, and then install:

curl -fsSL https://packages.redis.io/gpg | sudo gpg --dearmor -o /usr/share/keyrings/redis-archive-keyring.gpg

echo "deb [signed-by=/usr/share/keyrings/redis-archive-keyring.gpg] https://packages.redis.io/deb $(lsb_release -cs) main" | sudo tee /etc/apt/sources.list.d/redis.list

sudo apt-get update
sudo apt-get install redis

Lastly, start the Redis server like so:

redis-server --daemonize yes

### Connect to Redis

Once Redis is running, you can test it by running `redis-cli`:

redis-cli

Test the connection with the `ping` command:

127.0.0.1:6379> ping
PONG

You can also test that your Redis server is running using
[Redis Insight](/content/develop/tools/insight/_index.md).

## Next steps

Once you have a running Redis instance, you may want to:

* Try the [Redis CLI tutorial](/content/develop/tools/cli.md)
* Connect using one of the [Redis clients](/content/develop/clients/_index.md)
* [Install Redis "properly"](/content/operate/oss_and_stack/install/archive/install-redis/_index.md#install-redis-properly)
  for production use.
