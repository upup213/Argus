"""Verify the Git importer against a fresh worktree and loopback Argus."""

import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from urllib.error import HTTPError
from urllib.request import Request, urlopen


def main():
    origin = "http://127.0.0.1:" + str(int(sys.argv[1]))
    env = os.environ.copy()
    env.update(ARGUS_MANUAL_API_KEY=env["BROWSER_UAT_KEY"], ARGUS_MANUAL_ASSET_USER="writer",
               ARGUS_MANUAL_ASSET_TOKEN=env["BROWSER_UAT_TOKEN"])
    route = "/api/manuals/git-pool?env=browser-uat"
    reader = {"X-API-Key": env["BROWSER_UAT_KEY"], "X-Asset-User": "reader",
              "X-Asset-Token": env["BROWSER_UAT_READER"]}

    def active(expected):
        try:
            with urlopen(Request(origin + route, headers=reader), timeout=10) as response:
                assert response.status == expected
                return json.load(response)
        except HTTPError as error:
            assert error.code == expected

    with tempfile.TemporaryDirectory(prefix="argus-manual-git-") as tmp:
        repo = Path(tmp)

        def git(*args):
            return subprocess.check_output(["git", "-C", tmp, *args], text=True).strip()

        git("init", "-q")
        git("config", "user.name", "Fixture")
        git("config", "user.email", "fixture@example.invalid")
        source = repo / "pool.md"
        source.write_text("committed fixture manual", encoding="utf-8")
        git("add", "pool.md")
        git("commit", "-qm", "First version")
        commit = git("rev-parse", "HEAD")
        source.write_text("uncommitted worktree edit", encoding="utf-8")
        args = [sys.executable, "deploy/import_manual_from_git.py", "--repo", tmp, "--revision", commit,
                "--source", "pool.md", "--repository-id", "fixture-git", "--base-url", origin, "--environment", "browser-uat",
                "--manual-id", "git-pool", "--title", "Pool manual"]

        def invoke(extra=(), settings=env):
            return subprocess.run([*args, *extra], text=True, capture_output=True, env=settings, timeout=30)

        rejected = invoke(settings=dict(env, ARGUS_MANUAL_ASSET_USER="reader",
                                        ARGUS_MANUAL_ASSET_TOKEN=env["BROWSER_UAT_READER"]))
        assert rejected.returncode == 1 and "403" in rejected.stderr
        draft = invoke()
        assert draft.returncode == 0, draft.stderr
        assert json.loads(draft.stdout)["published"] is False
        active(404)
        published = invoke(["--publish-expected", "0"])
        assert published.returncode == 0, published.stderr
        receipt = json.loads(published.stdout)
        assert receipt["commit"] == commit and receipt["published"] and receipt["generation"] == 1
        current = active(200)
        assert current["markdown"] == "committed fixture manual" and "source" not in current
        writer = dict(reader)
        writer.update({"X-Asset-User": "writer", "X-Asset-Token": env["BROWSER_UAT_TOKEN"]})
        history = origin + "/api/manuals/git-pool/versions?env=browser-uat"
        with urlopen(Request(history, headers=writer), timeout=10) as response:
            revisions = json.load(response)
            assert revisions[0]["source"] == {"repository": "fixture-git", "commit": commit, "path": "pool.md"}
        try:
            with urlopen(Request(history, headers=reader), timeout=10):
                raise AssertionError("Reader was able to retrieve Git provenance")
        except HTTPError as error:
            assert error.code == 403
        headers = dict(writer, **{"Content-Type": "application/json"})
        broken = {"title": "bad", "markdown": "bad",
                  "source": {"repository": "fixture-git", "commit": commit, "path": "../pool.md"}}
        try:
            with urlopen(Request(history, headers=headers, data=json.dumps(broken).encode(), method="POST"), timeout=10):
                raise AssertionError("Server accepted an invalid provenance path")
        except HTTPError as error:
            assert error.code == 400
        with urlopen(Request(history, headers=writer), timeout=10) as response:
            assert json.load(response) == revisions
        stale = invoke(["--publish-expected", "0"])
        assert stale.returncode == 1 and "409" in stale.stderr
        assert not json.loads(stale.stdout)["published"]
        assert active(200)["version"] == receipt["version"]
        outside = invoke(["--source", "../pool.md"])
        assert outside.returncode == 1
        print(json.dumps({"status": "PASS", "commit": commit, "checks": [
            "reader denied", "draft invisible", "committed blob selected", "publication generation",
            "stale publication leaves active version in place", "outside path rejected",
            "provenance persisted for authorized editors", "invalid provenance leaves history unchanged"]}))


if __name__ == "__main__":
    main()
