# 通用导入：把仓库中的 markdown/mdx 清洗后放进 aiops-docs/crawled/<子目录>/
# 用法：python eval/import_repo.py <源目录> <子目录名> <来源名称> [最小字符数]

import hashlib
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_ROOT = ROOT / "aiops-docs" / "crawled"


def clean(text):
    # front matter（--- ... ---）
    if text.lstrip().startswith("---"):
        stripped = text.lstrip()
        parts = stripped.split("---", 2)
        if len(parts) >= 3:
            text = parts[2]
    # Docusaurus / Hugo shortcode、import 语句
    text = re.sub(r"\{\{[<%].*?[>%]\}\}", "", text, flags=re.S)
    text = re.sub(r"^import\s+.*$", "", text, flags=re.M)
    text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
    # 图片、纯链接定义、HTML 标签残留
    text = re.sub(r"!\[[^\]]*\]\([^)]*\)", "", text)
    text = re.sub(r"^\[[^\]]+\]:\s*\S+.*$", "", text, flags=re.M)
    text = re.sub(r"<[^>\n]{1,80}>", "", text)
    # 行尾空格与多余空行
    text = re.sub(r"[ \t]+$", "", text, flags=re.M)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def main():
    src = Path(sys.argv[1])
    sub = sys.argv[2]
    source_name = sys.argv[3]
    min_chars = int(sys.argv[4]) if len(sys.argv) > 4 else 500

    out = OUT_ROOT / sub
    out.mkdir(parents=True, exist_ok=True)

    imported = small = 0
    total_chars = 0
    for path in sorted(src.rglob("*")):
        if not path.is_file() or path.suffix.lower() not in (".md", ".mdx"):
            continue
        if path.name.lower() in ("readme.md", "index.md", "_index.md"):
            continue
        body = clean(path.read_text(encoding="utf-8", errors="ignore"))
        if len(body) < min_chars:
            small += 1
            continue

        rel = str(path.relative_to(src)).replace("\\", "/")
        flat = rel.rsplit(".", 1)[0].replace("/", "__")
        digest = hashlib.sha1(rel.encode("utf-8")).hexdigest()[:6]
        name = f"{flat}__{digest}.md"

        header = (
            f"> 来源：{source_name}\n"
            f"> 原文路径：{rel}\n"
            f"> 抓取时间：2026-11-30\n"
            f"> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接\n\n"
        )
        (out / name).write_text(header + body + "\n", encoding="utf-8")
        imported += 1
        total_chars += len(body)

    print(f"[{sub}] imported={imported} skipped_small={small} total_chars={total_chars} est_chunks≈{total_chars // 450}")


if __name__ == "__main__":
    main()
