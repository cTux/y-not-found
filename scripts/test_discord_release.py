import importlib.util
import json
import os
from pathlib import Path
import tempfile
import unittest
import release
from release_targets import matrix, downloads, filename, REPO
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
        self.assertIn(f"/files/{self.record['curseFileId']}", json.dumps(message))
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

    def test_every_download(self):
        entries = matrix()
        self.assertEqual(12, len(entries))
        records = {e["id"]: {"curseFileId": 10000000 + i} for i, e in enumerate(entries)}
        body = "notes\n\n" + downloads(entries, self.version, records)
        assets = []
        for entry in entries:
            name = filename(entry, self.version)
            url = f"https://github.com/{REPO}/releases/download/{self.tag}/{name}"
            assets.append(dict(name=name, state="uploaded", browser_download_url=url))
        data = dict(tag_name=self.tag, draft=False, published_at="today", assets=assets,
                    body=body, html_url="release-url")
        single = dict(data, assets=assets[:1], body=downloads(entries[:1], self.version, records))
        self.assertIn(assets[0]["name"], discord.render(single)["embeds"][0]["description"])
        message = discord.render(data)
        links = message["embeds"][0]["description"]
        self.assertEqual(12, links.count("[CurseForge]"))
        for asset in assets:
            self.assertIn(asset["browser_download_url"], links)
        for invalid in (assets[:-1], assets + [assets[0]], assets[:-1] + [assets[0]]):
            with self.assertRaises(ValueError):
                discord.render(dict(data, assets=invalid))
        with self.assertRaises(ValueError):
            discord.render(dict(data, body=body.replace("/files/", "/other/")))
        assets[-1]["state"] = "pending"
        with self.assertRaises(ValueError):
            discord.render(data)

    def test_resume_uploads(self):
        entries = matrix()
        receipt = self.root / "receipt.json"
        jars = {e["id"]: self.root / filename(e, self.version) for e in entries}
        for path in jars.values():
            path.write_bytes(b"test")
        args = entries, jars, self.version, "commit", "fingerprint", receipt, "notes"
        with patch.object(release, "upload", side_effect=[123, TimeoutError()]):
            with self.assertRaises(TimeoutError):
                release.publish_files(*args)
        with patch.object(release, "upload", side_effect=range(200, 212)) as upload:
            with self.assertRaises(ValueError):
                release.publish_files(*args)
            upload.assert_not_called()
            records = json.loads(receipt.read_text())
            self.assertEqual(12, len(records))
            self.assertEqual("ready", records[entries[-1]["id"]]["status"])
            records[entries[1]["id"]]["curseFileId"] = 124
            release.save(receipt, records)
            result = release.publish_files(*args)
            self.assertEqual(10, upload.call_count)
            self.assertEqual(12, len(result))
            jars[entries[-1]["id"]].write_bytes(b"different")
            with self.assertRaises(ValueError):
                release.publish_files(*args)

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
