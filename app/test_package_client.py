"""Validate actual ZIP contents, executable bits, line endings and stale-build rejection."""
import hashlib
import importlib.util
import os
from pathlib import Path
import stat
import tempfile
import unittest
import zipfile

MODULE = Path(__file__).with_name("package_client.py")
SPEC = importlib.util.spec_from_file_location("package_client", MODULE)
package = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(package)


class ClientPackageTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory(prefix="MMM 맥 package ")
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        for source in ("app/run.command", "app/connect.command", "app/run.cmd", "join-server.cmd",
                       "app/resources/fonts/OFL.txt", "app/docs/CLOUDFLARE-TUNNEL.md", "app/docs/MAC-CLIENT.md"):
            target = self.root / source
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes((package.ROOT / source).read_bytes())
        (self.root / ".env").write_text("do-not-ship", encoding="utf-8")
        self.jar = self.root / "latest client.jar"
        with zipfile.ZipFile(self.jar, "w") as archive:
            archive.writestr("META-INF/MANIFEST.MF", "Main-Class: mmm.MMM\n")
            for name in ("MMM", "ServerConnection", "SharedWeekPanel", "LogoPlayground"):
                archive.writestr(f"mmm/{name}.class", b"\xca\xfe\xba\xbe\x00\x00\x00\x41")

    def build(self, platform):
        return package.build_client(self.root, self.jar, self.root / "output", platform, "test-revision")

    def test_macos_has_unix_scripts_and_executable_permissions(self):
        with zipfile.ZipFile(self.build("macos")) as archive:
            prefix = "MMM-client-macOS/"
            for name in ("run.command", "connect.command", "join-server.command"):
                entry = archive.getinfo(prefix + name)
                self.assertEqual(entry.create_system, 3)
                self.assertEqual(stat.S_IMODE(entry.external_attr >> 16), 0o755)
                self.assertNotIn(b"\r", archive.read(entry))
                self.assertTrue(archive.read(entry).startswith(b"#!/bin/sh\n"))
            self.assertEqual(archive.read(prefix + "connect.command"),
                             (package.ROOT / "app/connect.command").read_bytes().replace(b"\r\n", b"\n"))
            self.assertIn(b"--connect", archive.read(prefix + "connect.command"))
            self.assertNotIn(".env", " ".join(archive.namelist()))
            self.assertFalse(any(name.endswith((".exe", ".cmd")) for name in archive.namelist()))

    def test_windows_uses_existing_launchers_and_crlf(self):
        with zipfile.ZipFile(self.build("windows")) as archive:
            prefix = "MMM-client-Windows/"
            self.assertIn(b"\r\n", archive.read(prefix + "join-server.cmd"))
            self.assertIn(b"build\\MMM.jar", archive.read(prefix + "run.cmd"))
            self.assertFalse(any(name.endswith(".command") for name in archive.namelist()))

    def test_both_packages_ship_the_same_verified_jar(self):
        expected = self.jar.read_bytes()
        for platform, label in (("macos", "macOS"), ("windows", "Windows")):
            with zipfile.ZipFile(self.build(platform)) as archive:
                prefix = f"MMM-client-{label}/"
                self.assertEqual(expected, archive.read(prefix + "build/MMM.jar"))
                self.assertIn(hashlib.sha256(expected).hexdigest(), archive.read(prefix + "SHA256SUMS.txt").decode())
                self.assertIn("test-revision", archive.read(prefix + "README-ko.txt").decode("utf-8-sig"))

    def test_newer_source_rejects_a_stale_jar(self):
        source = self.root / "app/src/main/java/mmm/Latest.java"
        source.parent.mkdir(parents=True)
        source.write_text("// newer than JAR")
        stamp = self.jar.stat().st_mtime + 10
        os.utime(source, (stamp, stamp))
        with self.assertRaisesRegex(ValueError, "새로운 소스"):
            self.build("macos")

    def test_old_or_invalid_jar_is_rejected(self):
        self.jar.write_bytes(b"not a jar")
        with self.assertRaises(ValueError):
            self.build("macos")


if __name__ == "__main__":
    unittest.main()
