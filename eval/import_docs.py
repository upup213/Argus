# 把抓取到的 markdown 清洗后导入 aiops-docs/
# 用法：python eval/import_docs.py <源txt> <目标文件名> <来源说明> <原文URL>

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "aiops-docs"


def clean(text):
    lines = text.splitlines()
    heads = [i for i, l in enumerate(lines)
             if re.match(r"^#{1,6} ", l) and len(l) < 120]
    start = 0
    if heads:
        # 若前两个标题文本相同，说明第一个是页面标题、其后是站点面包屑，取第二个
        if len(heads) > 1 and lines[heads[0]].strip() == lines[heads[1]].strip():
            start = heads[1]
        else:
            start = heads[0]
    body = lines[start:]

    kept = []
    for line in body:
        s = line.strip()
        # 去掉纯链接行（导航/目录残留），保留列表项
        if s.startswith("[") and s.endswith(")") and "](" in s and not s.startswith("- "):
            continue
        # 去掉编号面包屑，如 "1. [Kubernetes 文档](...)"
        if re.match(r"^\d+\.\s*\[", s):
            continue
        # 去掉页面尾部的反馈/版权区块
        if s.startswith("最后修改") or s.startswith("此页面是否有帮助") or "Creative Commons" in s:
            continue
        if s.startswith("Related Documentation") or s.startswith("Download  this Manual"):
            continue
        kept.append(line)

    # 压缩连续空行
    out, blank = [], 0
    for line in kept:
        if not line.strip():
            blank += 1
            if blank > 1:
                continue
        else:
            blank = 0
        out.append(line)
    return "\n".join(out).strip() + "\n"


def main():
    src, name, source, url = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
    text = Path(src).read_text(encoding="utf-8")
    body = clean(text)
    header = (
        f"> 来源：{source}\n"
        f"> 原文：{url}\n"
        f"> 抓取时间：2026-11-30\n"
        f"> 说明：节选自官方文档正文，已清理导航与目录链接\n\n"
    )
    target = OUT / name
    target.write_text(header + body, encoding="utf-8")
    print(f"{name}: {len(body)} 字符")


if __name__ == "__main__":
    main()
