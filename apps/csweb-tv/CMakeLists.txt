# SPDX-License-Identifier: GPL-3.0-or-later
# CSWeb TV, the native app (apps/csweb-tv/README.md). Built inside the kit's tree through
# WNK_EXTRA_APP_DIRS (the kit's cmake/ExtraApps.cmake).

set(CSWEB_APP_ID org.csweb.tv)
set(CSWEB_TITLE "CSWeb TV")
# The legacy package (docs/legacy-build.md): TVs whose kernel is 32-bit (uname armv7l) cannot start the
# aarch64 plugin runtime, and firmware before webOS 5.3.1 has no libcurl. With this ON the package is
# org.csweb.tv.legacy, carries runtime-armv7 and its own libcurl. OFF (default) builds exactly the
# main package.
option(CSWEB_LEGACY "Build the legacy package (armv7 runtime, bundled libcurl) for 32-bit-kernel TVs" OFF)
if (CSWEB_LEGACY)
    set(CSWEB_APP_ID org.csweb.tv.legacy)
    set(CSWEB_TITLE "CSWeb TV Legacy")
endif ()
set(CSWEB_VERSION 0.1.0 CACHE STRING "App version, three integers (the release workflow sets it)")
get_filename_component(_csweb_root "${CMAKE_CURRENT_SOURCE_DIR}/../.." ABSOLUTE)

# The kit remains pinned and unmodified. Its SDL source build gets this third-party guard, after the
# kit's own SDL patch and before configure: older compositors (webOS 3/4) may not announce
# wl_webos_foreign. Only a null check, so every TV build has it (the slim package runs on both kinds).
if (WNK_WEBOS)
    set_property(TARGET wnk_sdl_webos_ext PROPERTY CSWEB_LEGACY_GUARD_SCRIPT
        "${_csweb_root}/tools/patch-legacy-sdl.py")
    function(csweb_legacy_guard_sdl)
        find_package(Python3 REQUIRED COMPONENTS Interpreter)
        ExternalProject_Get_Property(wnk_sdl_webos_ext SOURCE_DIR)
        get_property(_guard TARGET wnk_sdl_webos_ext PROPERTY CSWEB_LEGACY_GUARD_SCRIPT)
        ExternalProject_Add_Step(wnk_sdl_webos_ext csweb_legacy_foreign_guard
            COMMAND "${Python3_EXECUTABLE}" "${_guard}" "${SOURCE_DIR}"
            DEPENDEES patch
            DEPENDERS configure
            DEPENDS "${_guard}"
            COMMENT "Guard legacy SDL video export when wl_webos_foreign is unavailable")
    endfunction()
    # ExternalProject's stamp commands belong to the kit's root directory.
    # Adding the step from this app subdirectory cannot append to those commands.
    cmake_language(DEFER DIRECTORY "${PROJECT_SOURCE_DIR}" CALL csweb_legacy_guard_sdl)
endif ()

# ---- csweb_core: no UI; runtime client, plugins, persistence, utilities ---------------------------
find_package(Threads REQUIRED)
add_library(csweb_core STATIC
        src/app/deep_link.cpp
        src/core/app_update.cpp
        src/core/tar_gz.cpp
        src/core/child_process.cpp
        src/core/core_dumps.cpp
        src/core/dir_snapshot.cpp
        src/core/html_text.cpp
        src/core/log_bundle.cpp
        src/core/share_server.cpp
        src/core/http_url.cpp
        src/core/sha256.cpp
        src/core/stall_sampler.cpp
        src/core/zip_check.cpp
        src/library/home_pages.cpp
        src/library/library.cpp
        src/library/library_store.cpp
        src/player/scrub.cpp
        src/player/video_fit.cpp
        src/plugins/load_hints.cpp
        src/plugins/settings_support.cpp
        src/plugins/dialog_image.cpp
        src/plugins/plugin_data.cpp
        src/plugins/plugin_manager.cpp
        src/plugins/plugin_store.cpp
        src/plugins/repository.cpp
        src/profiles/profiles.cpp
        src/settings/preferences.cpp
        src/runtime/network_settings.cpp
        src/settings/proxy_rules.cpp
        src/settings/settings_store.cpp
        src/runtime/episode_groups.cpp
        src/runtime/provider_test.cpp
        src/runtime/link_search.cpp
        src/runtime/runtime_client.cpp
        src/runtime/runtime_install.cpp
        src/runtime/runtime_launcher.cpp
        src/runtime/runtime_types.cpp
        src/search/cast_photos.cpp
        src/search/title_details.cpp
        src/search/title_lookup.cpp
        src/search/suggestions.cpp
        src/search/tmdb.cpp
        src/net/proxy_pool.cpp
        src/torrent/torrent_service.cpp)
target_include_directories(csweb_core PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/src")
target_include_directories(csweb_core SYSTEM PUBLIC "${PROJECT_SOURCE_DIR}/third_party")
find_package(ZLIB REQUIRED)  # runtime download (core/tar_gz.cpp); the firmware's libz.so.1, which FFmpeg needs too
target_link_libraries(csweb_core PUBLIC wnk_core wnk_storage wnk_logging wnk_net wnk_async Threads::Threads ZLIB::ZLIB)
# The package's id, for what must name it (the Starfish video plane, update checks).
target_compile_definitions(csweb_core PUBLIC CSWEB_APP_ID="${CSWEB_APP_ID}")
if (CSWEB_LEGACY)
    target_compile_definitions(csweb_core PUBLIC CSWEB_LEGACY)
endif ()

# A package without the plugin runtime (docs/runtime/download.md): the app downloads
# runtime-aarch64-<sha>.tar.gz from CSWEB_RUNTIME_URL_BASE on its first start. The archive is packed
# here (tools/pack_runtime.py) so its SHA-256 and size are built into the app; it goes to dist/ beside
# the package and must be published at that URL.
option(CSWEB_RUNTIME_DOWNLOAD "Leave the plugin runtime out of the package; download it on first start" OFF)
set(CSWEB_RUNTIME_URL_BASE "https://github.com/sostk/cloudstream-webos-native/releases/download/v${CSWEB_VERSION}"
    CACHE STRING "Where the runtime archive of a CSWEB_RUNTIME_DOWNLOAD package is published")
if (CSWEB_RUNTIME_DOWNLOAD)
    if (CSWEB_LEGACY)
        message(FATAL_ERROR "CSWEB_RUNTIME_DOWNLOAD builds the combined slim package (org.csweb.tv), which downloads the armv7 runtime itself on 32-bit TVs: build it without CSWEB_LEGACY")
    endif ()
    get_filename_component(_csweb_rt_root "${CMAKE_CURRENT_SOURCE_DIR}/../.." ABSOLUTE)
    # On the TV: the aarch64 runtime, and the armv7 one when it was built (then the package also serves
    # 32-bit-kernel TVs, with a fallback libcurl below). A host build packs its own runtime so the whole
    # flow can be tried there.
    set(_csweb_rt_srcs)
    set(_csweb_slim_armv7 FALSE)
    set(_csweb_rt_aot)
    if (WNK_WEBOS)
        # Each boot image must be compiled for this package's /tmp/<app id>/rt (runtime_launcher.cpp);
        # runtime-armv7 is built for the legacy package's id: tools/retarget-aot.sh compiles it again.
        set(_csweb_rt_aot --aot-path "/tmp/${CSWEB_APP_ID}/rt")
        list(APPEND _csweb_rt_srcs "${_csweb_rt_root}/runtime/dist/runtime-aarch64")
        if (EXISTS "${_csweb_rt_root}/runtime/dist/runtime-armv7/MANIFEST.json")
            list(APPEND _csweb_rt_srcs "${_csweb_rt_root}/runtime/dist/runtime-armv7")
            set(_csweb_slim_armv7 TRUE)
        else ()
            message(WARNING "CSWeb TV slim: runtime/dist/runtime-armv7 missing; this package will not serve 32-bit TVs")
        endif ()
    else ()
        list(APPEND _csweb_rt_srcs "${_csweb_rt_root}/runtime/dist/runtime-${CMAKE_SYSTEM_PROCESSOR}")
    endif ()
    foreach (_csweb_rt_src IN LISTS _csweb_rt_srcs)
        if (NOT EXISTS "${_csweb_rt_src}/MANIFEST.json")
            message(FATAL_ERROR "CSWEB_RUNTIME_DOWNLOAD: ${_csweb_rt_src} missing (tools/build-runtime.sh)")
        endif ()
        set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${_csweb_rt_src}/MANIFEST.json")
    endforeach ()
    find_package(Python3 REQUIRED COMPONENTS Interpreter)
    set(_csweb_rt_header "${CMAKE_CURRENT_BINARY_DIR}/generated/csweb_runtime_archive.hpp")
    file(REMOVE_RECURSE "${CMAKE_BINARY_DIR}/runtime-archive")
    execute_process(
            COMMAND "${Python3_EXECUTABLE}" "${_csweb_rt_root}/tools/pack_runtime.py" --out "${CMAKE_BINARY_DIR}/runtime-archive"
                    --url-base "${CSWEB_RUNTIME_URL_BASE}" --header "${_csweb_rt_header}" ${_csweb_rt_aot} ${_csweb_rt_srcs}
            RESULT_VARIABLE _csweb_rt_rc OUTPUT_VARIABLE _csweb_rt_out ERROR_VARIABLE _csweb_rt_err)
    if (NOT _csweb_rt_rc EQUAL 0)
        message(FATAL_ERROR "tools/pack_runtime.py failed:\n${_csweb_rt_out}\n${_csweb_rt_err}")
    endif ()
    message(STATUS "CSWeb TV: runtimes downloaded on first start:\n${_csweb_rt_out}")
    target_include_directories(csweb_core PRIVATE "${CMAKE_CURRENT_BINARY_DIR}/generated")
    target_compile_definitions(csweb_core PUBLIC CSWEB_RUNTIME_DOWNLOAD)
endif ()

# ---- tests (host) -----------------------------------------------------------------------------------
if (WNK_BUILD_TESTS)
    foreach (t sha256 zip_check repository runtime_types plugin_store runtime_client link_search episode_groups redact deep_link library home_pages dir_snapshot preferences provider_test profiles html_text log_bundle share_server http_url scrub video_fit suggestions cast_photos title_details settings_support load_hints dialog_image torrent proxy_pool proxy_rules core_dumps app_update runtime_install)
        add_executable(csweb_test_${t} tests/test_${t}.cpp)
        target_include_directories(csweb_test_${t} PRIVATE "${PROJECT_SOURCE_DIR}/tests/unit")
        target_compile_definitions(csweb_test_${t} PRIVATE CSWEB_FIXTURES="${CMAKE_CURRENT_SOURCE_DIR}/tests/fixtures")
        target_link_libraries(csweb_test_${t} PRIVATE csweb_core)
        add_test(NAME csweb.${t} COMMAND csweb_test_${t})
    endforeach ()
    add_executable(csweb_test_runtime_launcher tests/test_runtime_launcher.cpp src/runtime/runtime_launcher.cpp)
    target_include_directories(csweb_test_runtime_launcher PRIVATE
            "${CMAKE_CURRENT_SOURCE_DIR}/src" "${PROJECT_SOURCE_DIR}/tests/unit")
    target_include_directories(csweb_test_runtime_launcher SYSTEM PRIVATE "${PROJECT_SOURCE_DIR}/third_party")
    add_test(NAME csweb.runtime_launcher COMMAND csweb_test_runtime_launcher)
    add_executable(csweb_test_child_process_log tests/test_child_process_log.cpp src/core/child_process.cpp)
    target_include_directories(csweb_test_child_process_log PRIVATE
            "${CMAKE_CURRENT_SOURCE_DIR}/src" "${PROJECT_SOURCE_DIR}/tests/unit")
    target_link_libraries(csweb_test_child_process_log PRIVATE Threads::Threads)
    add_test(NAME csweb.child_process_log COMMAND csweb_test_child_process_log)
endif ()

# ---- csweb_player: link choice, subtitle files, the kit media pipeline for a link ----------------------
if (NOT TARGET wnk_media_ffmpeg)
    message(STATUS "CSWeb TV skipped: configure with WNK_FFMPEG=ON (the player needs FFmpeg)")
    return()
endif ()
add_library(csweb_player STATIC
        src/player/link_priority.cpp
        src/player/media_factory.cpp
        src/player/merged_source.cpp
        src/player/sniffing_source.cpp
        src/player/subtitle_file.cpp)
target_link_libraries(csweb_player PUBLIC csweb_core wnk_media wnk_media_ffmpeg wnk_media_ndl wnk_media_starfish)

# ---- csweb-tv: the app ------------------------------------------------------------------------------
add_executable(csweb-tv
        src/main.cpp
        src/app/curl_fallback.cpp
        src/app/application.cpp
        src/app/router.cpp
        src/ui/dialogs/clear_watch_history.cpp
        src/ui/dialogs/share_logs.cpp
        src/ui/dialogs/multi_select.cpp
        src/ui/dialogs/plugin_dialog_host.cpp
        src/ui/screens/details_screen.cpp
        src/ui/screens/extensions_screen.cpp
        src/ui/screens/home_screen.cpp
        src/ui/screens/library_screen.cpp
        src/ui/screens/player_screen.cpp
        src/ui/screens/profiles_screen.cpp
        src/ui/screens/provider_test_screen.cpp
        src/ui/screens/runtime_setup_screen.cpp
        src/ui/screens/search_screen.cpp
        src/ui/screens/settings_screen.cpp
        src/ui/screens/setup_screen.cpp
        src/ui/screens/splash_screen.cpp
        src/ui/theme/theme.cpp
        src/ui/widgets/art.cpp
        src/ui/widgets/cloud_hills.cpp
        src/ui/widgets/glass.cpp
        src/ui/widgets/glass_dialog.cpp
        src/ui/widgets/page_keys.cpp
        src/ui/widgets/icons.cpp
        src/ui/widgets/link_row.cpp
        src/ui/widgets/pill_button.cpp
        src/ui/widgets/pin_pad.cpp
        src/ui/widgets/poster_card.cpp
        src/ui/widgets/skeleton.cpp
        src/ui/widgets/profile_avatar.cpp
        src/ui/widgets/quality_badge.cpp
        src/ui/widgets/seek_bar.cpp
        src/ui/widgets/sheet_row.cpp
        src/ui/widgets/side_menu.cpp
        src/ui/widgets/type_chips.cpp
        src/ui/widgets/watch_progress.cpp)
target_link_libraries(csweb-tv PRIVATE csweb_core csweb_player wnk_app wnk_media_ui)
target_compile_definitions(csweb-tv PRIVATE CSWEB_VERSION="${CSWEB_VERSION}")
# Host runs find the runtime in the repository (runtime/make_dist.py); the TV uses the packaged one.
if (NOT WNK_WEBOS)
    execute_process(COMMAND uname -m OUTPUT_VARIABLE _csweb_arch OUTPUT_STRIP_TRAILING_WHITESPACE)
    target_compile_definitions(csweb-tv PRIVATE CSWEB_HOST_RUNTIME_DIR="${_csweb_root}/runtime/dist/runtime-${_csweb_arch}")
endif ()

set(_csweb_fonts "${PROJECT_SOURCE_DIR}/assets/fonts")

# Fallback fonts for characters the TVs' fonts lack, both OFL-1.1. Not in git: fetched from google/fonts at
# a pinned commit and checked against their SHA-256, each in its own folder with its licence beside it.
# - Noto Emoji (monochrome): the symbols providers put in names and row titles (⚡, 🎬, 🏏 ...); the TVs' own
#   Noto Emoji is years old and lacks many of them.
# - Noto Sans Math: the "bold" letters some providers write names in (CineStream's source names are
#   Mathematical Sans-Serif Bold, U+1D5D4..., #53), as Android shows them with its own math font.
set(_csweb_emoji "${CMAKE_CURRENT_BINARY_DIR}/emoji-font")
set(_csweb_math "${CMAKE_CURRENT_BINARY_DIR}/math-font")
set(_csweb_fonts_base "https://raw.githubusercontent.com/google/fonts/8b0a1d0f5983c89bc2b93f1b5fb55f9e252744b5/ofl")
foreach (_f "notoemoji/NotoEmoji%5Bwght%5D.ttf|${_csweb_emoji}/NotoEmoji.ttf|de6c18832938afc99caf132b39d6a30a19bac7f2e812e28db2535b4608d27551"
            "notoemoji/OFL.txt|${_csweb_emoji}/OFL.txt|500bb1ccf43df7bbb522112f9133a52b16e1c35e809632f5d8609b179152de5b"
            "notosansmath/NotoSansMath-Regular.ttf|${_csweb_math}/NotoSansMath-Regular.ttf|3f495fe933c06786e4d5f6d86b8ee70b6753a68ee3b9d87528726de0f6e2c47d"
            "notosansmath/OFL.txt|${_csweb_math}/OFL.txt|403a95275b469061b7d4371c328e0ada3bc7d63328abe2e88aad5cd243b2fe21")
    string(REPLACE "|" ";" _f "${_f}")
    list(GET _f 0 _src)
    list(GET _f 1 _dst)
    list(GET _f 2 _sha)
    foreach (_attempt 1 2 3)
        file(DOWNLOAD "${_csweb_fonts_base}/${_src}" "${_dst}" EXPECTED_HASH SHA256=${_sha} STATUS _st)
        list(GET _st 0 _code)
        if (_code EQUAL 0)
            break()
        endif ()
        message(WARNING "CSWeb TV: ${_src} download attempt ${_attempt} failed: ${_st}")
    endforeach ()
    if (NOT _code EQUAL 0)
        message(FATAL_ERROR "CSWeb TV: could not fetch ${_src} (${_st})")
    endif ()
endforeach ()
set(_csweb_icons "${CMAKE_CURRENT_SOURCE_DIR}/assets/icons")
set(_csweb_app_font "${CMAKE_CURRENT_SOURCE_DIR}/assets/app-font")  # Gabarito, the app's own typeface
set(_csweb_brand "${CMAKE_CURRENT_SOURCE_DIR}/assets/brand")  # tools/make_brand.py
add_custom_command(TARGET csweb-tv POST_BUILD
        COMMAND "${CMAKE_COMMAND}" -E copy_directory "${_csweb_fonts}" "$<TARGET_FILE_DIR:csweb-tv>/fonts"
        COMMAND "${CMAKE_COMMAND}" -E copy_directory "${_csweb_app_font}" "$<TARGET_FILE_DIR:csweb-tv>/app-font"
        COMMAND "${CMAKE_COMMAND}" -E copy_directory "${_csweb_icons}" "$<TARGET_FILE_DIR:csweb-tv>/icons"
        COMMAND "${CMAKE_COMMAND}" -E copy_directory "${_csweb_brand}" "$<TARGET_FILE_DIR:csweb-tv>/brand"
        COMMAND "${CMAKE_COMMAND}" -E copy_directory "${_csweb_emoji}" "$<TARGET_FILE_DIR:csweb-tv>/emoji-font"
        COMMAND "${CMAKE_COMMAND}" -E copy_directory "${_csweb_math}" "$<TARGET_FILE_DIR:csweb-tv>/math-font"
        VERBATIM)

set(_csweb_runtimes)
set(_csweb_bundled_libs ${WNK_FFMPEG_RUNTIME_LIBS})
set(_csweb_extra_dirs "${_csweb_fonts}" "${_csweb_app_font}" "${_csweb_icons}" "${_csweb_brand}" "${_csweb_emoji}" "${_csweb_math}")
if (CSWEB_RUNTIME_DOWNLOAD)
    # No runtime in the package: runtime-archive/ (above) holds the archives for the release.
    if (WNK_WEBOS AND _csweb_slim_armv7)
        # Firmware before webOS 5.3.1 has no libcurl.so.4, which the kit dlopens for all HTTP, the
        # runtime download included. The slim package carries the legacy package's libcurl in
        # curl-fallback/ (not lib/, so the firmware's is found first); app/curl_fallback.cpp loads it
        # only when the TV has none. It verifies against the CA bundle beside it, at the path where
        # webOS installs the app (developer mode and Homebrew Channel alike).
        set(CSWEB_INSTALL_DIR "/media/developer/apps/usr/palm/applications/${CSWEB_APP_ID}" CACHE STRING
                "Where webOS installs the slim package (the fallback libcurl's CA bundle is under it)")
        set(_csweb_curl "${CMAKE_BINARY_DIR}/csweb-libcurl")
        get_filename_component(_csweb_ndk "${WNK_NDK_PREFIX}" DIRECTORY)
        get_filename_component(_csweb_ndk "${_csweb_ndk}" DIRECTORY)
        execute_process(
                COMMAND "${CMAKE_COMMAND}" -E env "WEBOS_NDK=${_csweb_ndk}" "${_csweb_root}/tools/build-libcurl-webos.sh"
                        "${_csweb_curl}" "${CSWEB_INSTALL_DIR}/curl-fallback/ca-bundle.pem"
                RESULT_VARIABLE _csweb_curl_rc OUTPUT_VARIABLE _csweb_curl_out ERROR_VARIABLE _csweb_curl_err)
        if (NOT _csweb_curl_rc EQUAL 0)
            message(FATAL_ERROR "tools/build-libcurl-webos.sh failed:\n${_csweb_curl_out}\n${_csweb_curl_err}")
        endif ()
        set(_csweb_cf "${CMAKE_CURRENT_BINARY_DIR}/curl-fallback-stage/curl-fallback")
        file(REMOVE_RECURSE "${_csweb_cf}")
        file(MAKE_DIRECTORY "${_csweb_cf}/licenses")
        file(COPY_FILE "${_csweb_curl}/lib/libcurl.so.4" "${_csweb_cf}/libcurl.so.4")
        file(COPY_FILE "${_csweb_root}/runtime/dist/runtime-armv7/trust/ca-bundle.pem" "${_csweb_cf}/ca-bundle.pem")
        file(COPY "${_csweb_curl}/licenses-libcurl/" DESTINATION "${_csweb_cf}/licenses/libcurl")
        file(COPY "${_csweb_root}/runtime/dist/runtime-armv7/licenses/texts/ca-certificates/"
             DESTINATION "${_csweb_cf}/licenses/ca-certificates")
        list(APPEND _csweb_extra_dirs "${_csweb_cf}")
        target_compile_definitions(csweb-tv PRIVATE CSWEB_CURL_FALLBACK)
    endif ()
elseif (NOT CSWEB_LEGACY)
    if (WNK_WEBOS AND EXISTS "${_csweb_root}/runtime/dist/runtime-aarch64/lib/ld-musl-aarch64.so.1")
        list(APPEND _csweb_runtimes "${_csweb_root}/runtime/dist/runtime-aarch64")
    elseif (WNK_WEBOS)
        message(WARNING "CSWeb TV: runtime/dist/runtime-aarch64 missing; the package will not run plugins")
    endif ()
elseif (WNK_WEBOS)
    target_sources(csweb-tv PRIVATE src/app/legacy_curl_diagnostics.cpp)
    target_compile_definitions(csweb-tv PRIVATE CSWEB_LEGACY_CURL_DIAGNOSTICS)
    target_link_libraries(csweb-tv PRIVATE ${CMAKE_DL_LIBS})
    # Legacy package: the armv7 runtime (tools/build-runtime.sh --arch armv7) ...
    if (EXISTS "${_csweb_root}/runtime/dist/runtime-armv7/lib/ld-musl-armhf.so.1")
        list(APPEND _csweb_runtimes "${_csweb_root}/runtime/dist/runtime-armv7")
    else ()
        message(WARNING "CSWeb TV Legacy: runtime/dist/runtime-armv7 missing; the package will not run plugins")
    endif ()
    # ... and libcurl (tools/build-libcurl-webos.sh), verifying against that runtime's PEM bundle where
    # webOS installs the app (developer mode and Homebrew Channel alike).
    set(CSWEB_LEGACY_INSTALL_DIR "/media/developer/apps/usr/palm/applications/${CSWEB_APP_ID}" CACHE STRING
            "Where webOS installs the legacy package (the bundled libcurl's default CA bundle is under it)")
    set(_csweb_curl "${CMAKE_BINARY_DIR}/csweb-libcurl")
    get_filename_component(_csweb_ndk "${WNK_NDK_PREFIX}" DIRECTORY)  # .../bin
    get_filename_component(_csweb_ndk "${_csweb_ndk}" DIRECTORY)
    message(STATUS "CSWeb TV Legacy: bundled libcurl in ${_csweb_curl}")
    execute_process(
            COMMAND "${CMAKE_COMMAND}" -E env "WEBOS_NDK=${_csweb_ndk}" "${_csweb_root}/tools/build-libcurl-webos.sh"
                    "${_csweb_curl}" "${CSWEB_LEGACY_INSTALL_DIR}/runtime-armv7/trust/ca-bundle.pem"
            RESULT_VARIABLE _csweb_curl_rc OUTPUT_VARIABLE _csweb_curl_out ERROR_VARIABLE _csweb_curl_err)
    if (NOT _csweb_curl_rc EQUAL 0)
        message(FATAL_ERROR "tools/build-libcurl-webos.sh failed:\n${_csweb_curl_out}\n${_csweb_curl_err}")
    endif ()
    list(APPEND _csweb_bundled_libs "${_csweb_curl}/lib/libcurl.so.4")
    list(APPEND _csweb_extra_dirs "${_csweb_curl}/licenses-libcurl")
endif ()

# TorrServer for torrent and magnet links (tools/build-torrserver.sh, GPL-3.0): staged as torrserver/ in
# the package with its licence and source note, as a private runtime (started as a separate process). Without it torrent links fail with a clear message.
if (WNK_WEBOS)
    set(_csweb_ts_arch arm64)
    # armv7 in the legacy package, and in the slim one, which runs on both kinds of TV (the app itself
    # is 32-bit ARM, so every TV runs armv7 programs).
    if (CSWEB_LEGACY OR CSWEB_RUNTIME_DOWNLOAD)
        set(_csweb_ts_arch armv7)
    endif ()
    set(_csweb_ts_bin "${_csweb_root}/build/torrserver/torrserver-${_csweb_ts_arch}")
    if (EXISTS "${_csweb_ts_bin}")
        set(_csweb_ts_dir "${CMAKE_CURRENT_BINARY_DIR}/torrserver-stage/torrserver")
        file(MAKE_DIRECTORY "${_csweb_ts_dir}")
        file(COPY_FILE "${_csweb_ts_bin}" "${_csweb_ts_dir}/torrserver" ONLY_IF_DIFFERENT)
        file(COPY_FILE "${_csweb_root}/build/torrserver/LICENSE" "${_csweb_ts_dir}/LICENSE" ONLY_IF_DIFFERENT)
        file(COPY_FILE "${_csweb_root}/build/torrserver/SOURCE.txt" "${_csweb_ts_dir}/SOURCE.txt" ONLY_IF_DIFFERENT)
        file(CHMOD "${_csweb_ts_dir}/torrserver" PERMISSIONS OWNER_READ OWNER_WRITE OWNER_EXECUTE GROUP_READ
             GROUP_EXECUTE WORLD_READ WORLD_EXECUTE)
        # A static binary with no DT_NEEDED: packaged and checked as a self-contained private runtime
        # (an ARM64 or ARM executable outside the app's own ARM soft-float rules).
        list(APPEND _csweb_runtimes "${_csweb_ts_dir}")
    else ()
        message(WARNING "CSWeb TV: ${_csweb_ts_bin} missing (tools/build-torrserver.sh); torrent links will not play")
    endif ()
endif ()

# Lightwebview's lwv-host (MIT, github.com/sostk/Lightwebview): the engine behind android.webkit.WebView
# (runtime/android-compat). Built by tools/build-webview-host.sh into build/webview/.
set(_csweb_glibc_runtimes)
if (WNK_WEBOS AND EXISTS "${_csweb_root}/build/webview/lwv-host")
    list(APPEND _csweb_glibc_runtimes "${_csweb_root}/build/webview")
elseif (WNK_WEBOS)
    message(WARNING "CSWeb TV: build/webview/lwv-host missing (tools/build-webview-host.sh); plugins that need a WebView will not work")
endif ()

wnk_add_webos_package(
        TARGET csweb-tv
        APPID ${CSWEB_APP_ID}
        TITLE "${CSWEB_TITLE}"
        VERSION ${CSWEB_VERSION}
        VENDOR "cloudstream-webos"
        ICON "${CMAKE_CURRENT_SOURCE_DIR}/packaging/icons/icon.png"
        LARGE_ICON "${CMAKE_CURRENT_SOURCE_DIR}/packaging/icons/largeIcon.png"
        ICON_COLOR "#0B0D12"
        EXPECTED_NEEDED "${CMAKE_CURRENT_SOURCE_DIR}/packaging/expected-needed.txt"
        EXTRA_DIRS ${_csweb_extra_dirs}
        REQUIRED_PERMISSIONS database.operation
        BUNDLED_LIBS ${_csweb_bundled_libs}
        PRIVATE_RUNTIMES ${_csweb_runtimes}
        GLIBC_RUNTIMES ${_csweb_glibc_runtimes}
        SOURCE_URL "https://github.com/sostk/cloudstream-webos-native")

if (WNK_BUILD_TESTS)
    # Host tool: a stream URL through the player's source (tools/media_probe.cpp).
    add_executable(csweb-media-probe tools/media_probe.cpp)
    target_link_libraries(csweb-media-probe PRIVATE csweb_player)
    add_executable(csweb_test_glass tests/test_glass.cpp src/ui/widgets/glass.cpp src/ui/theme/theme.cpp)
    target_include_directories(csweb_test_glass PRIVATE "${PROJECT_SOURCE_DIR}/tests/unit" "${CMAKE_CURRENT_SOURCE_DIR}/src")
    target_link_libraries(csweb_test_glass PRIVATE wnk_app)
    add_test(NAME csweb.glass COMMAND csweb_test_glass)

    add_executable(csweb_test_pill_button tests/test_pill_button.cpp src/ui/widgets/pill_button.cpp src/ui/widgets/glass.cpp
                   src/ui/widgets/icons.cpp src/ui/theme/theme.cpp)
    target_include_directories(csweb_test_pill_button PRIVATE "${PROJECT_SOURCE_DIR}/tests/unit" "${CMAKE_CURRENT_SOURCE_DIR}/src")
    target_link_libraries(csweb_test_pill_button PRIVATE wnk_app)
    target_compile_definitions(csweb_test_pill_button PRIVATE CSWEB_ASSETS_DIR="${CMAKE_CURRENT_SOURCE_DIR}/assets")
    add_test(NAME csweb.pill_button COMMAND csweb_test_pill_button)
    add_executable(csweb_test_glass_dialog tests/test_glass_dialog.cpp src/ui/widgets/glass_dialog.cpp
                   src/ui/widgets/pill_button.cpp src/ui/widgets/glass.cpp src/ui/widgets/icons.cpp src/ui/theme/theme.cpp)
    target_include_directories(csweb_test_glass_dialog PRIVATE "${PROJECT_SOURCE_DIR}/tests/unit" "${CMAKE_CURRENT_SOURCE_DIR}/src")
    target_link_libraries(csweb_test_glass_dialog PRIVATE wnk_app)
    add_test(NAME csweb.glass_dialog COMMAND csweb_test_glass_dialog)
    add_executable(csweb_test_plugin_dialog tests/test_plugin_dialog.cpp src/ui/dialogs/plugin_dialog_host.cpp
                   src/ui/widgets/sheet_row.cpp src/ui/widgets/glass_dialog.cpp src/ui/widgets/pill_button.cpp
                   src/ui/widgets/glass.cpp src/ui/widgets/icons.cpp src/ui/theme/theme.cpp)
    target_include_directories(csweb_test_plugin_dialog PRIVATE "${PROJECT_SOURCE_DIR}/tests/unit" "${CMAKE_CURRENT_SOURCE_DIR}/src")
    target_link_libraries(csweb_test_plugin_dialog PRIVATE csweb_core wnk_app)
    add_test(NAME csweb.plugin_dialog COMMAND csweb_test_plugin_dialog)
    add_executable(csweb_test_fallback_fonts tests/test_fallback_fonts.cpp)
    target_include_directories(csweb_test_fallback_fonts PRIVATE "${PROJECT_SOURCE_DIR}/tests/unit")
    target_compile_definitions(csweb_test_fallback_fonts PRIVATE
            CSWEB_MATH_FONT="${_csweb_math}/NotoSansMath-Regular.ttf"
            CSWEB_EMOJI_FONT="${_csweb_emoji}/NotoEmoji.ttf"
            CSWEB_APP_FONT="${_csweb_fonts}/AtkinsonHyperlegible-Regular.ttf")
    target_link_libraries(csweb_test_fallback_fonts PRIVATE wnk_render)
    add_test(NAME csweb.fallback_fonts COMMAND csweb_test_fallback_fonts)
    foreach (t link_priority merged_source sniffing_source subtitle_file)
        add_executable(csweb_test_${t} tests/test_${t}.cpp)
        target_include_directories(csweb_test_${t} PRIVATE "${PROJECT_SOURCE_DIR}/tests/unit")
        target_link_libraries(csweb_test_${t} PRIVATE csweb_player)
        add_test(NAME csweb.${t} COMMAND csweb_test_${t})
    endforeach ()
endif ()
