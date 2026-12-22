"""Export a reviewed Java error-code enum at an immutable local Git commit."""
import argparse
import json
import re
import subprocess
import sys


def export(repo, repository, commit, path):
    if not re.fullmatch(r"[A-Za-z0-9_.-]{1,64}", repository):
        raise ValueError("repository must be a logical identifier")
    if not re.fullmatch(r"(?:[a-f0-9]{40}|[a-f0-9]{64})", commit):
        raise ValueError("provide a full commit hash")
    if len(path) > 512 or not re.fullmatch(r"(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.java", path):
        raise ValueError("provide a repository-relative Java path")

    def git(*args):
        return subprocess.check_output(["git", "--no-replace-objects", "-C", repo, *args], timeout=15)

    if git("cat-file", "-t", commit).strip() != b"commit":
        raise ValueError("object must be a commit")
    object_name = f"{commit}:{path}"
    if git("cat-file", "-t", object_name).strip() != b"blob" or int(git("cat-file", "-s", object_name)) > 131072:
        raise ValueError("expected a Java source blob of at most 128 KiB")
    source = git("cat-file", "blob", object_name).decode("utf-8")
    header = re.search(r"(?m)^\s*(?:public\s+)?enum\s+\w+\s*\{", source)
    if not header:
        raise ValueError("unsupported enum declaration")
    pattern = re.compile(r'\s*([A-Z][A-Z0-9_]{0,63})\(\s*(\d{1,10})\s*,\s*("(?:[^"\\\r\n]|\\["\\nrtbf])*")\s*,\s*(\d{3})\s*\)\s*([,;])')
    pos, entries = header.end(), []
    while True:
        match = pattern.match(source, pos)
        if not match:
            raise ValueError("unsupported enum constant syntax")
        symbol, code, message, status, separator = match.groups()
        entry = dict(code=int(code), symbol=symbol, message=json.loads(message), httpStatus=int(status),
                     line=source.count("\n", 0, match.start(1)) + 1)
        if not (entry["code"] <= 2147483647 and 100 <= entry["httpStatus"] <= 599
                and entry["message"].strip() and len(entry["message"]) <= 512):
            raise ValueError("invalid enum constant")
        entries.append(entry)
        if len(entries) > 2000:
            raise ValueError("dictionary too large")
        if separator == ";":
            break
        pos = match.end()
    if any(len({e[key] for e in entries}) != len(entries) for key in ("code", "symbol")):
        raise ValueError("duplicate enum definition")
    return dict(repository=repository, commit=commit, path=path, entries=entries)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("repo", "repository", "commit", "path"):
        parser.add_argument(f"--{option}", required=True)
    parser.add_argument("--revision", type=int, help="Wrap the export for the deployment sync review API")
    parser.add_argument("--artifact-sha256", help="Verified SHA-256 of the deployed artifact for sync review")
    args = parser.parse_args()
    try:
        if (args.revision is None) != (args.artifact_sha256 is None):
            raise ValueError("revision and artifact-sha256 must be supplied together")
        if args.revision is not None and not (
            0 < args.revision <= 2**63 - 1 and re.fullmatch(r"[a-f0-9]{64}", args.artifact_sha256)
        ):
            raise ValueError("invalid deployment revision or artifact digest")
        dictionary = export(args.repo, args.repository, args.commit, args.path)
        packet = (dict(revision=args.revision, artifactSha256=args.artifact_sha256, dictionary=dictionary)
                  if args.revision is not None else dictionary)
        print(json.dumps(packet))
    except (ValueError, subprocess.SubprocessError, OSError) as error:
        sys.exit(str(error))
