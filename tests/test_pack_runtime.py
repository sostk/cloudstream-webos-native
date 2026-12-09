# SPDX-License-Identifier: GPL-3.0-or-later
"""tools/pack_runtime.py: the runtime archive a slim package downloads is reproducible, holds only
regular files and directories under runtime-<arch>/, and the generated header matches it."""
import hashlib
import json
import os
import pathlib
import subprocess
import sys
import tarfile
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
TOOL = ROOT / "tools/pack_runtime.py"


def pack(runtimes, out, header=None, aot_path=None):
    args = [sys.executable, "-I", str(TOOL), "--out", str(out), "--url-base", "https://example.invalid/v1/"]
    if header:
        args += ["--header", str(header)]
    if aot_path:
        args += ["--aot-path", aot_path]
    if not isinstance(runtimes, list):
        runtimes = [runtimes]
    return subprocess.run(args + [str(r) for r in runtimes], capture_output=True, text=True)


class PackRuntimeTest(unittest.TestCase):
    def make_runtime(self, d, name="runtime-test"):
        rt = d / name
        (rt / "bin").mkdir(parents=True)
        (rt / "bin/tool").write_text("#!/bin/sh\n")
        os.chmod(rt / "bin/tool", 0o775)
        (rt / "lib").mkdir()
        (rt / "lib/libx.so").write_bytes(b"x" * 5000)
        os.chmod(rt / "lib/libx.so", 0o664)
        return rt

    def test_archive_header_and_reproducibility(self):
        with tempfile.TemporaryDirectory() as d:
            d = pathlib.Path(d)
            rt = self.make_runtime(d)
            r = pack(rt, d / "a", d / "h.hpp")
            self.assertEqual(r.returncode, 0, r.stderr)
            info = json.loads(r.stdout)
            archive = d / "a" / info["file"]
            data = archive.read_bytes()
            self.assertEqual(info["sha256"], hashlib.sha256(data).hexdigest())
            self.assertEqual(info["file"], f"runtime-test-{info['sha256'][:16]}.tar.gz")
            self.assertEqual(info["url"], "https://example.invalid/v1/" + info["file"])
            self.assertEqual((info["arch"], info["size"], info["unpacked"]), ("test", len(data), 5000 + 10))
            header = (d / "h.hpp").read_text()
            self.assertIn(f'{{"test", "{info["sha256"]}", {len(data)}LL, 5010LL, "{info["url"]}"}}', header)
            with tarfile.open(archive) as t:
                members = {m.name: m for m in t.getmembers()}
            self.assertEqual(sorted(members), ["runtime-test", "runtime-test/bin", "runtime-test/bin/tool",
                                               "runtime-test/lib", "runtime-test/lib/libx.so"])
            self.assertEqual(members["runtime-test/bin/tool"].mode, 0o755)
            self.assertEqual(members["runtime-test/lib/libx.so"].mode, 0o644)
            self.assertTrue(all(m.uid == 0 and m.gid == 0 and (m.isfile() or m.isdir()) for m in members.values()))
            os.utime(rt / "lib/libx.so", (0, 0))  # times do not matter
            self.assertEqual(json.loads(pack(rt, d / "b").stdout)["sha256"], info["sha256"])

    def test_several_runtimes_make_one_table(self):
        with tempfile.TemporaryDirectory() as d:
            d = pathlib.Path(d)
            a, b = self.make_runtime(d, "runtime-aarch64"), self.make_runtime(d, "runtime-armv7")
            (b / "extra").write_text("armv7")
            r = pack([a, b], d / "out", d / "h.hpp")
            self.assertEqual(r.returncode, 0, r.stderr)
            infos = [json.loads(line) for line in r.stdout.splitlines()]
            self.assertEqual([i["arch"] for i in infos], ["aarch64", "armv7"])
            self.assertTrue(all((d / "out" / i["file"]).is_file() for i in infos))
            header = (d / "h.hpp").read_text()
            self.assertEqual(header.count('{"'), 2)
            self.assertNotEqual(pack([a, a], d / "x").returncode, 0)

    def test_symlinks_and_bad_names_are_refused(self):
        with tempfile.TemporaryDirectory() as d:
            d = pathlib.Path(d)
            rt = self.make_runtime(d)
            (rt / "link").symlink_to("bin/tool")
            r = pack(rt, d / "a")
            self.assertNotEqual(r.returncode, 0)
            self.assertIn("not a regular file", r.stderr)
            other = d / "notruntime"
            other.mkdir()
            self.assertNotEqual(pack(other, d / "a").returncode, 0)

    def test_boot_image_for_another_app_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            d = pathlib.Path(d)
            rt = self.make_runtime(d, "runtime-armv7")
            # No AOT.json: started imageless whatever the path, so it packs.
            self.assertEqual(pack(rt, d / "a", aot_path="/tmp/org.csweb.tv/rt").returncode, 0)
            (rt / "AOT.json").write_text(json.dumps({"stable_path": "/tmp/org.csweb.tv.legacy/rt"}))
            r = pack(rt, d / "b", aot_path="/tmp/org.csweb.tv/rt")
            self.assertNotEqual(r.returncode, 0)
            self.assertIn("retarget-aot.sh", r.stderr)
            self.assertFalse((d / "b").exists())
            self.assertEqual(pack(rt, d / "c", aot_path="/tmp/org.csweb.tv.legacy/rt").returncode, 0)
            self.assertEqual(pack(rt, d / "d").returncode, 0)  # without the option nothing is checked


if __name__ == "__main__":
    unittest.main()
