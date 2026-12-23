"""Publish a trusted Vite dist on the web host. Only index.html is mutable."""
import argparse
import hashlib
import os
import re
import tempfile
from pathlib import Path


def replace(path, data):
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as f:
        tmp = Path(f.name)
        try:
            f.write(data)
            f.flush()
            os.fsync(f.fileno())
            tmp.chmod(0o644)
            f.close()
            os.replace(tmp, path)
        finally:
            tmp.unlink(missing_ok=True)


def publish(root, source, rollback):
    site = root / "site"
    assets = site / "vendor/workspace"
    history = root / "releases"
    assets.mkdir(parents=True, exist_ok=True)
    history.mkdir(exist_ok=True)
    for directory in (site, assets.parent, assets):
        directory.chmod(0o755)
    if rollback:
        if not re.fullmatch(r"[a-f0-9]{64}", rollback):
            raise ValueError("Expected a full release SHA-256")
        source = history / rollback
    index = (source / "index.html").read_bytes()
    refs = set(re.findall(rb'/vendor/workspace/([a-zA-Z0-9_.-]+)', index))
    if b'id="app"' not in index or not {b"js", b"css"} <= {r.split(b".")[-1] for r in refs}:
        raise ValueError("Expected the Argus Vite index and hashed JS/CSS")
    files = {}
    # Some build directories still hold older chunks. Follow only this entry's imports.
    pending = {r.decode() for r in refs}
    base = assets if rollback else source / "vendor/workspace"
    while pending:
        name = pending.pop()
        if not re.fullmatch(r"[\w-]+-[\w-]{8,}\.(js|css)", name, re.ASCII):
            raise ValueError("Unexpected workspace file: " + name)
        files[name] = (base / name).read_bytes()
        for ref in re.findall(rb'[\w-]+-[\w-]{8,}\.(?:js|css)\b', files[name]):
            if ref.decode() not in files:
                pending.add(ref.decode())
    if not any(n.startswith("Topology-") for n in files):
        raise ValueError("Incomplete workspace build")
    digest = hashlib.sha256(index)
    for name, data in sorted(files.items()):
        path = assets / name
        if not data or (path.exists() and path.read_bytes() != data):
            raise ValueError("Empty or conflicting immutable asset: " + name)
        digest.update(name.encode() + b"\0" + hashlib.sha256(data).digest())
    release = digest.hexdigest()
    if rollback and rollback != release:
        raise ValueError("Stored release checksum mismatch")
    if not rollback:
        for name, data in files.items():
            if not (assets / name).exists():
                replace(assets / name, data)
        saved = history / release
        saved.mkdir(exist_ok=True)
        replace(saved / "index.html", index)
    # Old tabs can still fetch their lazy chunks after a deployment.
    replace(site / "index.html", index)
    return release


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    args = parser.add_mutually_exclusive_group(required=True)
    args.add_argument("--dist", type=Path)
    args.add_argument("--rollback")
    opts = parser.parse_args()
    print(publish(Path(__file__).resolve().parent, opts.dist, opts.rollback))
