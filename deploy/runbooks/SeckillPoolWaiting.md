Runbook SeckillPoolWaiting 数据库连接池排队。用 PENDING 确认等待，比较 ACTIVE 与 MAX_POOL 同时刻值。查 logs 和 timeouts 核实连接获取超时。有锁等待时查 locks、transactions、slow。查 HTTP_5XX_RATIO 判断影响。不要把池满直接当根因。
