import importlib.util
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from urllib.error import HTTPError

spec = importlib.util.spec_from_file_location("discord", Path(__file__).with_name("discord-release.py"))
discord = importlib.util.module_from_spec(spec)
spec.loader.exec_module(discord)


class AnnouncementTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.record = json.loads(Path(".release-state.json").read_text())["1.21.1-neoforge"]
        self.version = self.record["version"]
        self.tag = "release-" + self.version
        self.missing = HTTPError("", 404, "missing", {}, None)
        self.addCleanup(self.missing.close)

    def prepare(self, responses, pages=None):
        with patch.dict(os.environ, GITHUB_REPOSITORY="example/repo", GITHUB_EVENT_NAME="push",
                        RUNNER_TEMP=str(self.root), GITHUB_OUTPUT=str(self.root / "output")),                 patch.object(discord, "github", side_effect=responses),                 patch.object(discord.subprocess, "check_output", return_value=json.dumps(pages or [[]])):
            discord.prepare(self.tag)

    def test_curse_only(self):
        self.prepare([self.missing, self.missing])
        message = json.loads((self.root / "message.json").read_text())
        self.assertIn(f"/files/{self.record['curseFileId']}", message["content"])
        self.assertIn(Path(f"releases/{self.version}.md").read_text(encoding="utf8").strip(), message["content"])
        self.assertEqual([], message["allowed_mentions"]["parse"])
        self.assertIn(self.record["commit"], (self.root / "output").read_text())

    def test_github(self):
        ref = {"object": {"type": "commit", "sha": self.record["commit"]}}
        asset = {"name": Path(self.record["jar"]).name, "state": "uploaded", "browser_download_url": "jar-url"}
        release = {"tag_name": self.tag, "draft": False, "published_at": "today",
                   "assets": [asset], "body": "notes", "html_url": "release-url"}
        self.prepare([ref, release])
        self.assertIn("jar-url", (self.root / "message.json").read_text())
        asset["name"] = "other.jar"
        with self.assertRaises(ValueError):
            self.prepare([ref, release])

    def test_receipt_on_later_page(self):
        receipt = {"context": "discord/" + self.tag, "state": "success", "target_url": "receipt"}
        self.prepare([self.missing], [[{"context": "build"}], [receipt]])
        self.assertFalse((self.root / "output").exists())
        self.assertFalse(discord.should_send([receipt], self.tag, True))

    def test_uncertain_delivery(self):
        pending = [{"context": "discord/" + self.tag, "state": "pending"}]
        with self.assertRaises(RuntimeError):
            discord.should_send(pending, self.tag, False)
        self.assertTrue(discord.should_send(pending, self.tag, True))

    def test_fail_closed(self):
        with HTTPError("", 503, "unavailable", {}, None) as unavailable:
            with self.assertRaises(HTTPError):
                self.prepare([self.missing, unavailable])
        with self.assertRaises(ValueError):
            self.prepare([{"object": {"type": "commit", "sha": "0" * 40}}])
        with self.assertRaises(ValueError):
            discord.payload("😀" * 1001)


if __name__ == "__main__":
    unittest.main()
