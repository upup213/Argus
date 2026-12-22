"""Import one committed Markdown file through the managed-manual draft API."""

import argparse
import json
import os
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
from urllib.error import HTTPError, URLError
from urllib.parse import quote, urlencode, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def git(repo, *args):
    result = subprocess.run(["git", "-C", str(repo), *args], check=False, capture_output=True)
    if result.returncode != 0:
        raise ValueError("Git could not read the requested commit or file")
    return result.stdout


def import_source(repo, revision, source):
    path = PurePosixPath(source)
    if path.is_absolute() or str(path) != source or ".." in path.parts or ":" in source or "\\" in source:
        raise ValueError("Use a repository-relative path with forward slashes")
    if path.suffix.lower() != ".md":
        raise ValueError("The source path must identify a Markdown file")
    head = git(repo, "rev-parse", "--show-prefix").decode().strip()
    if head:
        raise ValueError("--repo must name the repository root")
    commit = git(repo, "rev-parse", "--verify", "--end-of-options", revision + "^{commit}").decode().strip()
    if not re.fullmatch(r"[0-9a-f]{40}|[0-9a-f]{64}", commit):
        raise ValueError("Could not resolve a Git commit")
    # Require a committed regular file. Reject symlinks, submodules and directories.
    item = git(repo, "--literal-pathspecs", "ls-tree", "-z", commit, "--", source)
    match = re.fullmatch(rb"100(?:644|755) blob ([0-9a-f]{40}|[0-9a-f]{64})\t([^\x00]+)\x00", item)
    if not match or match.group(2).decode("utf-8") != source:
        raise ValueError("Source is not a committed regular file")
    oid = match.group(1).decode("ascii")
    if int(git(repo, "cat-file", "-s", oid)) > 4 * 65536 + 3:
        raise ValueError("Markdown source is too large")
    markdown = git(repo, "cat-file", "blob", oid).decode("utf-8-sig")
    if not markdown.strip() or len(markdown.encode("utf-16-le")) > 2 * 65536:
        raise ValueError("Markdown must be nonempty and at most 65,536 UTF-16 units")
    return commit, markdown


def request(base, headers, method, route, params, payload=None):
    data = json.dumps(payload, ensure_ascii=False).encode("utf-8") if payload is not None else None
    req = Request(base + route + "?" + urlencode(params), headers=headers, data=data, method=method)
    with build_opener(NoRedirect()).open(req, timeout=25) as response:
        return json.load(response)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", required=True, type=Path)
    parser.add_argument("--revision", required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--repository-id", required=True, help="Stable repository label for the manual history")
    parser.add_argument("--base-url", required=True)
    parser.add_argument("--environment", required=True)
    parser.add_argument("--manual-id", required=True)
    parser.add_argument("--title", required=True)
    parser.add_argument("--publish-expected", type=int,
                        help="Publish after saving the draft using the supplied generation")
    args = parser.parse_args()
    url = urlsplit(args.base_url)
    if (url.scheme != "https" and not (url.scheme == "http" and url.hostname in {"127.0.0.1", "::1", "localhost"})) or (
            not url.hostname or url.username or url.password or url.path not in {"", "/"} or url.query or url.fragment):
        parser.error("--base-url must be an HTTPS origin or a loopback HTTP origin")
    if not all(re.fullmatch(r"[a-zA-Z0-9_.-]{1,64}", value) for value in (args.environment, args.manual_id)):
        parser.error("Invalid manual ID or environment")
    if not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9_.-]{0,127}", args.repository_id):
        parser.error("Invalid repository ID")
    if args.publish_expected is not None and args.publish_expected < 0:
        parser.error("--publish-expected must be nonnegative")
    try:
        headers = {
            "X-API-Key": os.environ["ARGUS_MANUAL_API_KEY"],
            "X-Asset-User": os.environ["ARGUS_MANUAL_ASSET_USER"],
            "X-Asset-Token": os.environ["ARGUS_MANUAL_ASSET_TOKEN"],
            "Content-Type": "application/json",
        }
        commit, markdown = import_source(args.repo, args.revision, args.source)
        base = args.base_url.rstrip("/")
        manual = "/api/manuals/" + quote(args.manual_id, safe="")
        params = {"env": args.environment}
        git_source = {"repository": args.repository_id, "commit": commit, "path": args.source}
        version = request(base, headers, "POST", manual + "/versions", params,
                          {"title": args.title, "markdown": markdown, "source": git_source})
        evidence = {"repository": args.repository_id, "commit": commit, "source": args.source, "environment": args.environment,
                    "manual": args.manual_id, "version": version, "published": False}
        if args.publish_expected is not None:
            try:
                state = request(base, headers, "PUT", manual + "/active",
                                dict(params, expected=args.publish_expected, version=version))
            except HTTPError as error:
                print(json.dumps(evidence, ensure_ascii=False))
                print(f"Draft saved. Publish returned HTTP {error.code}.", file=sys.stderr)
                return 1
            evidence["published"] = state["activeVersion"] == version
            evidence["generation"] = state["generation"]
        print(json.dumps(evidence, ensure_ascii=False))
        return 0
    except HTTPError as error:
        print(f"Manual API returned HTTP {error.code}.", file=sys.stderr)
    except (OSError, URLError, ValueError, KeyError) as error:
        print(f"Import failed ({type(error).__name__}). Check the Git source, URL and credential variables.",
              file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
