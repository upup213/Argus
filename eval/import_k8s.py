# 从 kubernetes/website 的 content/zh-cn/docs 导入清洗后的 markdown
# 用法：python eval/import_k8s.py <源码目录> [最小字符数]
# 输出：aiops-docs/crawled/k8s/*.md（扁平化命名，带短哈希防重名）

import hashlib
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "aiops-docs" / "crawled" / "k8s"
SRC_MARK = "content/zh-cn/docs/"


def clean(text):
    # 去 Hugo front matter
    if text.startswith("---"):
        parts = text.split("---", 2)
        if len(parts) >= 3:
            text = parts[2]
    # 去 shortcode 与 HTML 注释
    text = re.sub(r"\{\{[<%].*?[>%]\}\}", "", text, flags=re.S)
    text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
    # 去图片与纯链接定义行
    text = re.sub(r"!\[[^\]]*\]\([^)]*\)", "", text)
    text = re.sub(r"^\[[^\]]+\]:\s*\S+.*$", "", text, flags=re.M)
    # 压缩空行与行尾空格
    text = re.sub(r"[ \t]+$", "", text, flags=re.M)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def main():
    src = Path(sys.argv[1])
    min_chars = int(sys.argv[2]) if len(sys.argv) > 2 else 500
    OUT.mkdir(parents=True, exist_ok=True)

    imported = skipped_index = skipped_small = 0
    total_chars = 0
    names = set()

    for path in sorted(src.rglob("*.md")):
        if path.name == "_index.md":
            skipped_index += 1
            continue
        raw = path.read_text(encoding="utf-8", errors="ignore")
        body = clean(raw)
        if len(body) < min_chars:
            skipped_small += 1
            continue

        rel = str(path).replace("\\", "/")
        idx = rel.find(SRC_MARK)
        rel_path = rel[idx + len(SRC_MARK):] if idx >= 0 else path.name
        flat = rel_path[:-3].replace("/", "__")
        digest = hashlib.sha1(rel_path.encode("utf-8")).hexdigest()[:6]
        name = f"{flat}__{digest}.md"
        if name in names:
            continue
        names.add(name)

        header = (
            f"> 来源：Kubernetes 官方文档（中文）\n"
            f"> 原文路径：content/zh-cn/docs/{rel_path}\n"
            f"> 抓取时间：2026-11-30\n"
            f"> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode\n\n"
        )
        (OUT / name).write_text(header + body + "\n", encoding="utf-8")
        imported += 1
        total_chars += len(body)

    print(f"imported={imported} skipped_index={skipped_index} skipped_small={skipped_small}")
    print(f"total_chars={total_chars} avg_chars={total_chars // max(imported, 1)}")
    print(f"est_chunks_512tok≈{total_chars // 450}")


if __name__ == "__main__":
    main()
