// SPDX-License-Identifier: GPL-3.0-or-later
//
// The slim package's fallback libcurl (CSWEB_CURL_FALLBACK, docs/runtime/download.md). The kit dlopens
// "libcurl.so.4" for all HTTP; firmware before webOS 5.3.1 has none. Called from main() before the
// kit starts: when the TV's libcurl loads, nothing changes; when it does not, the package's
// curl-fallback/libcurl.so.4 is loaded by path, and the kit's later dlopen by name gets that library
// (the dynamic loader matches an already loaded library by its SONAME). Without CSWEB_CURL_FALLBACK
// both calls do nothing. CSWEB_FORCE_CURL_FALLBACK=1 skips the TV's libcurl (tests on newer TVs).
#pragma once

#include <string>

namespace csweb::app {

void load_curl_fallback();
// What load_curl_fallback() did, for the log; empty when the package has no fallback.
const std::string &curl_fallback_status();

}  // namespace csweb::app
