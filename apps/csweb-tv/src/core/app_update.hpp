// SPDX-License-Identifier: GPL-3.0-or-later
//
// "Check for updates" (issue #59), as CloudStream's InAppUpdater asks its GitHub releases: the latest
// release's Homebrew Channel manifest names the version. The legacy build (32-bit TVs) reads its own
// manifest, so each build is only told about releases of itself.
#pragma once

#include <string>

namespace csweb::core {

// The app id this build is released as: org.csweb.tv, or org.csweb.tv.legacy.
const char *release_app_id();

// https://github.com/sostk/cloudstream-webos-native/releases/latest/download/<app id>.manifest.json
std::string update_manifest_url();

// Where to tell people to get the update.
inline constexpr const char *kReleasesPage = "github.com/sostk/cloudstream-webos-native/releases";

// The manifest's version, when it is a manifest of `app_id` with a version of integers ("0.9.2").
// Empty for anything else.
std::string manifest_version(const std::string &body, const std::string &app_id);

// Whether `candidate` is a later version than `current` (dotted integers, missing parts are 0).
// False when either is not such a version ("dev" builds are never told to update).
bool version_newer(const std::string &candidate, const std::string &current);

}  // namespace csweb::core
