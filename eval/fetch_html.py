# 抓取网页并转为粗略 markdown，用于官方文档入库
# 用法：python eval/fetch_html.py <url> <目标文件名> <来源说明>

import re
import sys
from html.parser import HTMLParser
from pathlib import Path
from urllib import request

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "aiops-docs"

BLOCK = {"p", "div", "section", "article", "br", "tr", "ul", "ol", "table", "dl", "dt", "dd"}
HEAD = {"h1": "# ", "h2": "## ", "h3": "### ", "h4": "#### ", "h5": "##### ", "h6": "###### "}
SKIP = {"script", "style", "nav", "header", "footer", "aside", "form", "noscript"}


class ToMarkdown(HTMLParser):
    def __init__(self):
        super().__init__()
        self.out = []
        self.skip_depth = 0
        self.in_pre = False
        self.in_head = None
        self.in_li = False

    def handle_starttag(self, tag, attrs):
        if tag in SKIP:
            self.skip_depth += 1
            return
        if tag == "pre":
            self.in_pre = True
            self.out.append("\n```\n")
        elif tag in HEAD:
            self.in_head = tag
            self.out.append("\n\n" + HEAD[tag])
        elif tag == "li":
            self.in_li = True
            self.out.append("\n- ")
        elif tag in ("dt", "dd"):
            self.out.append("\n\n")
        elif tag == "tr":
            self.out.append("\n| ")
        elif tag in ("td", "th"):
            self.out.append(" ")
        elif tag in BLOCK:
            self.out.append("\n\n")
        elif tag == "code" and not self.in_pre:
            self.out.append("`")

    def handle_endtag(self, tag):
        if tag in SKIP:
            self.skip_depth = max(0, self.skip_depth - 1)
            return
        if tag == "pre":
            self.in_pre = False
            self.out.append("\n```\n")
        elif tag in HEAD:
            self.in_head = None
            self.out.append("\n\n")
        elif tag == "li":
            self.in_li = False
        elif tag in ("td", "th"):
            self.out.append(" |")
        elif tag == "tr":
            self.out.append(" |")
        elif tag == "code" and not self.in_pre:
            self.out.append("`")

    def handle_data(self, data):
        if self.skip_depth:
            return
        text = data if self.in_pre else re.sub(r"\s+", " ", data)
        if text.strip() or self.in_pre:
            self.out.append(text)


def main():
    url, name, source = sys.argv[1], sys.argv[2], sys.argv[3]
    req = request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with request.urlopen(req, timeout=60) as resp:
        html = resp.read().decode("utf-8", errors="ignore")

    parser = ToMarkdown()
    parser.feed(html)
    text = "".join(parser.out)
    text = re.sub(r"\n{3,}", "\n\n", text).strip()

    header = (
        f"> 来源：{source}\n"
        f"> 原文：{url}\n"
        f"> 抓取时间：2026-11-30\n"
        f"> 说明：由页面正文自动转换，已跳过导航与页脚\n\n"
    )
    target = OUT / name
    target.write_text(header + text + "\n", encoding="utf-8")
    print(f"{name}: {len(text)} 字符")


if __name__ == "__main__":
    main()
