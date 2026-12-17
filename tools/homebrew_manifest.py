#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Writes a package's Homebrew Channel manifest (the format of webosbrew-gen-manifest).

  tools/homebrew_manifest.py full|slim|legacy VERSION PACKAGE.ipk OUT.json

GITHUB_REPOSITORY and GITHUB_SHA name the repository and the commit the icon is taken from. The
package's address is its file name: the manifest is served beside it, in the same release. The slim
package has the full one's app id (docs/runtime/download.md), so its manifest differs in the file only.
"""
import hashlib
import json
import os
import sys

PACKAGES = {
    "full": ("org.csweb.tv", "CSWeb TV", "Runs CloudStream extensions natively on the TV. Ships no content or plugins."),
    "slim": ("org.csweb.tv", "CSWeb TV", "Runs CloudStream extensions natively on the TV. Ships no content or plugins."),
    "legacy": ("org.csweb.tv.legacy", "CSWeb TV Legacy",
               "CSWeb TV for older LG TVs with a 32-bit kernel (webOS 4.x and similar). "
               "Runs CloudStream extensions natively. Ships no content or plugins."),
}


def manifest(kind, version, ipk, repo, sha):
    app_id, title, description = PACKAGES[kind]
    with open(ipk, "rb") as f:
        digest = hashlib.sha256(f.read()).hexdigest()
    return {
        "id": app_id,
        "version": version,
        "type": "native",
        "title": title,
        "appDescription": description,
        "iconUri": f"https://raw.githubusercontent.com/{repo}/{sha}/apps/csweb-tv/packaging/icons/largeIcon.png",
        "sourceUrl": f"https://github.com/{repo}",
        "rootRequired": False,
        "ipkUrl": os.path.basename(ipk),
        "ipkHash": {"sha256": digest},
    }


def main(argv):
    if len(argv) != 5 or argv[1] not in PACKAGES:
        sys.exit(__doc__)
    m = manifest(argv[1], argv[2], argv[3], os.environ["GITHUB_REPOSITORY"], os.environ["GITHUB_SHA"])
    with open(argv[4], "w") as f:
        json.dump(m, f)
    print(json.dumps(m, indent=1))


if __name__ == "__main__":
    main(sys.argv)
