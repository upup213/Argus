import tempfile
import unittest
from pathlib import Path

from publish import publish


class WebReleaseTest(unittest.TestCase):
    def test_switch_and_rollback_without_replacing_live_assets(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            dist = root / "dist"
            chunks = dist / "vendor/workspace"
            chunks.mkdir(parents=True)
            site = root / "site"

            def build(tag):
                entry = f'index-{tag}.js'
                graph = f'Topology-{tag}.js'
                (dist / "index.html").write_text(
                    f'<div id="app"></div><script src="/vendor/workspace/{entry}"></script>'
                    f'<link href="/vendor/workspace/index-{tag}.css">')
                (chunks / entry).write_text(f'import("./{graph}")')
                (chunks / f'index-{tag}.css').write_text("body{}")
                return chunks / graph

            (chunks / "old-12345678.js").write_text("unused")
            build("aaaaaaaa").write_text("old graph")
            previous = publish(root, dist, None)
            original = (site / "index.html").read_bytes()
            missing = build("bbbbbbbb")
            with self.assertRaises(FileNotFoundError):
                publish(root, dist, None)
            self.assertEqual((site / "index.html").read_bytes(), original)
            missing.write_text("new graph")
            current = publish(root, dist, None)
            self.assertNotEqual(current, previous)
            self.assertFalse((site / "vendor/workspace/old-12345678.js").exists())
            missing.write_text("conflicting data")
            with self.assertRaises(ValueError):
                publish(root, dist, None)
            self.assertEqual(publish(root, None, previous), previous)
            self.assertEqual((site / "index.html").read_bytes(), original)
            self.assertEqual(publish(root, None, current), current)


if __name__ == "__main__":
    unittest.main()
