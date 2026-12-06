> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/administer-cluster/migrating-from-dockershim/change-runtime-containerd.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本任务给出将容器运行时从 Docker 改为 containerd 所需的步骤。
此任务适用于运行 1.23 或更早版本 Kubernetes 的集群操作人员。
同时，此任务也涉及从 dockershim 迁移到 containerd 的示例场景。
有关其他备选的容器运行时，可查阅
[此页面](/zh-cn/docs/setup/production-environment/container-runtimes/)进行拣选。

##

安装 containerd。进一步的信息可参见
[containerd 的安装文档](https://containerd.io/docs/getting-started/)。
关于一些特定的环境准备工作，请遵循 [containerd 指南](/zh-cn/docs/setup/production-environment/container-runtimes/#containerd)。

## 腾空节点    {#drain-the-node}

```shell
kubectl drain <node-to-drain> --ignore-daemonsets
```

将 `<node-to-drain>` 替换为你所要腾空的节点的名称。

## 停止 Docker 守护进程   {#stop-the-docker-daemon}

```shell
systemctl stop kubelet
systemctl disable docker.service --now
```

## 安装 Containerd    {#install-containerd}

遵循此[指南](/zh-cn/docs/setup/production-environment/container-runtimes/#containerd)
了解安装 containerd 的详细步骤。

1. 从官方的 Docker 仓库安装 `containerd.io` 包。关于为你所使用的 Linux 发行版来设置
   Docker 仓库，以及安装 `containerd.io` 包的详细说明，
   可参见[开始使用 containerd](https://github.com/containerd/containerd/blob/main/docs/getting-started.md)。

2. 配置 containerd：

   ```shell
   sudo mkdir -p /etc/containerd
   containerd config default | sudo tee /etc/containerd/config.toml
   ```

3. 重启 containerd：

   ```shell
   sudo systemctl restart containerd
   ```

启动一个 Powershell 会话，将 `$Version` 设置为期望的版本（例如：`$Version="1.4.3"`），
之后运行下面的命令：

1. 下载 containerd：

   ```powershell
   curl.exe -L https://github.com/containerd/containerd/releases/download/v$Version/containerd-$Version-windows-amd64.tar.gz -o containerd-windows-amd64.tar.gz
   tar.exe xvf .\containerd-windows-amd64.tar.gz
   ```

2. 解压缩并执行配置：

   ```powershell
   Copy-Item -Path ".\bin\" -Destination "$Env:ProgramFiles\containerd" -Recurse -Force
   cd $Env:ProgramFiles\containerd\
   .\containerd.exe config default | Out-File config.toml -Encoding ascii

   # 请审查配置信息。取决于你的安装环境，你可能需要调整：
   # - sandbox_image （Kubernetes pause 镜像）
   # - CNI 的 bin_dir 和 conf_dir 的位置
   Get-Content config.toml

   # （可选步骤，但强烈建议执行）将 containerd 排除在 Windows Defender 扫描之外
   Add-MpPreference -ExclusionProcess "$Env:ProgramFiles\containerd\containerd.exe"
   ```

3. 启动 containerd：

   ```powershell
   .\containerd.exe --register-service
   Start-Service containerd
   ```

## 配置 kubelet 使用 containerd 作为其容器运行时

编辑文件 `/var/lib/kubelet/kubeadm-flags.env`，将 containerd 运行时添加到标志中；
`--container-runtime-endpoint=unix:///run/containerd/containerd.sock`。

使用 kubeadm 的用户应注意，kubeadm 工具在每个节点的
`/var/lib/kubelet/instance-config.yaml` 文件中存储主机的
CRI 套接字。你可以在节点上创建这个 `/var/lib/kubelet/instance-config.yaml` 文件。

`/var/lib/kubelet/instance-config.yaml` 文件允许设置
`containerRuntimeEndpoint` 参数。

你可以将此参数的值设置为你所选择的 CRI
套接字的路径（例如 `unix:///run/containerd/containerd.sock`）。

## 重启 kubelet    {#restart-the-kubelet}

```shell
systemctl start kubelet
```

## 验证节点处于健康状态   {#verify-that-the-node-is-healthy}

运行 `kubectl get nodes -o wide`，containerd 会显示为我们所更改的节点上的运行时。

## 移除 Docker Engine  {#remove-docker-engine}

如果节点显示正常，删除 Docker。

```shell
sudo dnf remove docker-ce docker-ce-cli
```

```shell
sudo apt-get purge docker-ce docker-ce-cli
```

```shell
sudo dnf remove docker-ce docker-ce-cli
```

```shell
sudo apt-get purge docker-ce docker-ce-cli
```

上面的命令不会移除你的主机上的镜像、容器、卷或者定制的配置文件。
要删除这些内容，参阅 Docker 的指令来[卸载 Docker Engine](https://docs.docker.com/engine/install/ubuntu/#uninstall-docker-engine)。

Docker 所提供的卸载 Docker Engine 命令指导中，存在删除 containerd 的风险。
在执行命令时要谨慎。

## uncordon 节点

```shell
kubectl uncordon <node-to-uncordon>
```

将 `<node-to-uncordon>` 替换为你之前腾空的节点的名称。
