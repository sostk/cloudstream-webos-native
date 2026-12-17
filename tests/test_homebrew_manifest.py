# SPDX-License-Identifier: GPL-3.0-or-later
import hashlib
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "tools"))
import homebrew_manifest  # noqa: E402


class HomebrewManifest(unittest.TestCase):
    def make(self, kind, name):
        with tempfile.TemporaryDirectory() as d:
            ipk = os.path.join(d, name)
            with open(ipk, "wb") as f:
                f.write(name.encode())
            return homebrew_manifest.manifest(kind, "1.2.3", ipk, "o/r", "abc")

    def test_slim_is_the_same_app_in_another_file(self):
        full = self.make("full", "org.csweb.tv_1.2.3_arm.ipk")
        slim = self.make("slim", "org.csweb.tv_1.2.3_arm-slim.ipk")
        self.assertEqual(slim["ipkUrl"], "org.csweb.tv_1.2.3_arm-slim.ipk")
        self.assertEqual(slim["ipkHash"]["sha256"], hashlib.sha256(b"org.csweb.tv_1.2.3_arm-slim.ipk").hexdigest())
        same = {k: v for k, v in full.items() if not k.startswith("ipk")}
        self.assertEqual(same, {k: v for k, v in slim.items() if not k.startswith("ipk")})
        self.assertEqual(full["id"], "org.csweb.tv")

    def test_legacy_is_an_app_of_its_own(self):
        self.assertEqual(self.make("legacy", "x.ipk")["id"], "org.csweb.tv.legacy")


if __name__ == "__main__":
    unittest.main()
