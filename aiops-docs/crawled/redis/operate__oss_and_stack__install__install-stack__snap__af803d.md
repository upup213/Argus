> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/install/install-stack/snap.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

## Install Redis Open Source on Ubuntu Linux using Snap

> [!NOTE]
> If you only need the Redis CLI (`redis-cli`) and not the full Redis Open Source distribution, see [Install redis-cli](/content/operate/oss_and_stack/install/install-stack/install-redis-cli.md).

To install Redis via snap, run the following commands:

sudo apt update
sudo apt install redis-tools # this will install `redis-cli`
sudo snap install redis

Redis will start automatically after installation and also at boot time.

## Connect to Redis

Once Redis is running, you can test it by running `redis-cli`:

redis-cli

Test the connection with the `ping` command:

127.0.0.1:6379> PING
PONG
