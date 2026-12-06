> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/contribute/generate-ref-docs/prerequisites-ref-docs.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

### 需求 {#requirements}

- 你需要一台 Linux 或 macOS 机器。在 Windows 上，
  请使用[适用于 Linux 的 Windows 子系统（WS）](https://learn.microsoft.com/en-us/windows/wsl/install)，
  因为构建工具依赖于 `make` 和 Bash 脚本。

- 你需要安装以下工具：

  - [Git](https://git-scm.com/book/en/v2/Getting-Started-Installing-Git)
  - [Go](https://go.dev/dl/)，任意近期版本（Go 会自动下载生成器所需的特定工具链）
  - [make](https://www.gnu.org/software/make/)
  - [gcc compiler/linker](https://gcc.gnu.org/)
  - [Docker](https://docs.docker.com/engine/installation/) （仅在使用 `make container-serve` 进行本地网站预览时需要）

- 你需要知道如何为一个 GitHub 仓库创建拉取请求（PR）。
  这牵涉到创建仓库的派生（fork）副本。
  有关信息可进一步查看[基于本地副本开展工作](/zh-cn/docs/contribute/new-content/open-a-pr/#fork-the-repo)。
