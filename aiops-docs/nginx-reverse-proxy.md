> 来源：NGINX 官方文档（英文原文，节选）
> 原文：https://docs.nginx.com/nginx/admin-guide/web-server/reverse-proxy/
> 抓取时间：2026-11-30
> 说明：节选反向代理与缓冲相关章节，导航与示例目录已省略

# NGINX Reverse Proxy

This article describes the basic configuration of a proxy server: passing requests to proxied servers, modifying request headers, and configuring buffering of responses from proxied servers.

## Passing a Request to a Proxied Server

When NGINX proxies a request, it sends the request to a specified proxy server, fetches the response, and sends the response back to the client.

To pass a request to an HTTP proxied server, the `proxy_pass` directive is specified inside a `location`:

```nginx
location /some/path/ {
    proxy_pass http://www.example.com/link/;
}
```

```nginx
location ~ \.php {
    proxy_pass http://127.0.0.1:8000;
}
```

If the address of the proxied server is followed by a URI (`/link/` in the first example), it replaces the part of the request URI that matches the location parameter. For example, a request with the `/some/path/page.html` URI will be proxied to `http://www.example.com/link/page.html`. If the address is specified without a URI, the full request URI is passed.

To pass a request to a non-HTTP proxied server, use the appropriate `*_pass` directive: `fastcgi_pass`, `uwsgi_pass`, `scgi_pass`, or `memcached_pass`.

## Passing Request Headers

By default, NGINX modifies two header fields in proxied requests, "Host" and "Connection", and eliminates the header fields whose values are empty strings. "Host" is set to the value of the `$proxy_host` variable, and "Connection" is set to `close`.

To change these settings, use the `proxy_set_header` directive:

```nginx
location /some/path/ {
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_pass http://localhost:8000;
}
```

To prevent a header field from being passed to the proxied server, set it to an empty string:

```nginx
proxy_set_header Accept-Encoding "";
```

## Configuring Buffers

By default NGINX buffers responses from proxied servers. A response is stored in the internal buffers and is not sent to the client until the whole response is received. Buffering helps to optimize performance with slow clients, which can waste proxied server time if the response is passed from NGINX to the client synchronously. However, when buffering is enabled NGINX allows the proxied server to process responses quickly, while NGINX stores the responses for as much time as the clients need to download them.

The directive that is responsible for enabling and disabling buffering is `proxy_buffering`. By default it is set to `on` and buffering is enabled.

The `proxy_buffers` and `proxy_buffer_size` directives control how NGINX stores and buffers data. The first part of the response from a proxied server is stored in a separate buffer, the size of which is set with `proxy_buffer_size`. This part usually contains a comparatively small response header and can be made smaller than the buffers for the rest of the response.

```nginx
location /some/path/ {
    proxy_buffers 16 4k;
    proxy_buffer_size 2k;
    proxy_pass http://localhost:8000;
}
```

If buffering is disabled, the response is sent to the client synchronously while it is receiving it from the proxied server. This behavior may be desirable for fast interactive clients that need to start receiving the response as soon as possible.

To disable buffering in a specific location, place `proxy_buffering` in the location with the `off` parameter:

```nginx
location /some/path/ {
    proxy_buffering off;
    proxy_pass http://localhost:8000;
}
```

In this case NGINX uses only the buffer configured by `proxy_buffer_size` to store the current part of a response.

A common use of a reverse proxy is to provide load balancing. See HTTP Load Balancing and TCP and UDP Load Balancing in the official documentation.

## Choosing an Outgoing IP Address

If your proxy server has several network interfaces, you can specify `proxy_bind` with the IP address of the necessary network interface:

```nginx
location /app1/ {
    proxy_bind 127.0.0.1;
    proxy_pass http://example.com/app1/;
}
```

The IP address can also be specified with a variable, for example `$server_addr`.
