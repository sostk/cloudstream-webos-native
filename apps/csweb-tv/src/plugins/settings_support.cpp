// SPDX-License-Identifier: GPL-3.0-or-later
#include "plugins/settings_support.hpp"

namespace csweb::plugins {

bool settings_need_activity(const std::string &error) {
    // Kotlin's `x as AppCompatActivity` on null, or a ClassCastException from the headless context
    // to an Activity or fragment type.
    for (const char *type : {"androidx.appcompat.app.AppCompatActivity", "androidx.fragment.app.FragmentActivity",
                             "android.app.Activity", "androidx.fragment.app.FragmentManager",
                             "com.lagradost.cloudstream3.MainActivity"}) {
        if (error.find(type) != std::string::npos &&
            (error.find("cannot be cast") != std::string::npos || error.find("null") != std::string::npos)) {
            return true;
        }
    }
    return false;
}

std::string settings_failure_message(const std::string &error) {
    if (settings_need_activity(error)) {
        return "This plugin's settings are an Android screen, which CSWeb TV cannot show yet. "
               "The plugin itself still works.";
    }
    if (error == "request did not finish in time") {
        // The runtime's limit: 10 minutes without an answer, or a plugin that stopped responding. Its
        // dialog has been closed.
        return "The plugin's settings were closed after 10 minutes without a reply. Open them again to continue.";
    }
    return "Settings: " + (error.empty() ? std::string("the plugin's settings failed") : error);
}

std::string settings_unshown_message(const std::string &reason) {
    if (reason == "compose") {
        return "This plugin's settings are built with Jetpack Compose, which CSWeb TV cannot show yet. "
               "The plugin itself still works.";
    }
    return "This plugin's settings showed nothing CSWeb TV can display. The plugin itself still works.";
}

}  // namespace csweb::plugins
