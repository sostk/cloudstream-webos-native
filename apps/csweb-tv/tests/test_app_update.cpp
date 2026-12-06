// SPDX-License-Identifier: GPL-3.0-or-later
// core/app_update: the release manifest's version and the comparison behind "Check for updates".
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "core/app_update.hpp"

using namespace csweb::core;

TEST("each build reads its own release manifest") {
#if defined(CSWEB_LEGACY)
    CHECK_EQ(std::string(release_app_id()), std::string("org.csweb.tv.legacy"));
#else
    CHECK_EQ(std::string(release_app_id()), std::string("org.csweb.tv"));
#endif
    CHECK_EQ(update_manifest_url(), "https://github.com/sostk/cloudstream-webos-native/releases/latest/download/" +
                                        std::string(release_app_id()) + ".manifest.json");
}

TEST("the version comes from a manifest of this app only") {
    const std::string tv = R"({"id": "org.csweb.tv", "version": "0.9.2", "type": "native"})";
    const std::string legacy = R"({"id": "org.csweb.tv.legacy", "version": "0.9.3"})";
    CHECK_EQ(manifest_version(tv, "org.csweb.tv"), std::string("0.9.2"));
    CHECK_EQ(manifest_version(legacy, "org.csweb.tv.legacy"), std::string("0.9.3"));
    CHECK(manifest_version(legacy, "org.csweb.tv").empty());
    CHECK(manifest_version(tv, "org.csweb.tv.legacy").empty());
    CHECK(manifest_version("<html>Not Found</html>", "org.csweb.tv").empty());
    CHECK(manifest_version(R"({"id": "org.csweb.tv", "version": 3})", "org.csweb.tv").empty());
    CHECK(manifest_version(R"({"id": "org.csweb.tv", "version": "1.0-beta"})", "org.csweb.tv").empty());
}

TEST("versions compare part by part as numbers") {
    CHECK(version_newer("0.9.3", "0.9.2"));
    CHECK(version_newer("0.10.0", "0.9.2"));
    CHECK(version_newer("1.0", "0.9.9"));
    CHECK(version_newer("0.9.2.1", "0.9.2"));
    CHECK(!version_newer("0.9.2", "0.9.2"));
    CHECK(!version_newer("0.9.2", "0.9.2.0"));
    CHECK(!version_newer("0.9.1", "0.9.2"));
    CHECK(!version_newer("0.9.3", "dev"));
    CHECK(!version_newer("", "0.9.2"));
    CHECK(!version_newer("0..3", "0.9.2"));
}
