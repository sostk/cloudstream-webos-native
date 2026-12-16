// SPDX-License-Identifier: GPL-3.0-or-later
#include "player/media_factory.hpp"

#include <cctype>

#include "player/link_priority.hpp"
#include "player/merged_source.hpp"
#include "player/sniffing_source.hpp"

#include "wnk/log.hpp"
#include "wnk/media/adaptive_source.hpp"
#include "wnk/media/auto_backend.hpp"
#include "wnk/media/clearkey.hpp"
#include "wnk/media/ffmpeg_source.hpp"
#include "wnk/media/ndl_backend.hpp"
#include "wnk/media/pacing_backend.hpp"
#include "wnk/media/starfish_backend.hpp"
#include "wnk/platform/process.hpp"

namespace csweb::player {

using namespace wnk::media;

std::unique_ptr<MediaBackend> make_backend(const DeviceMediaCaps &device) {
    if (!wnk::platform::kIsWebOS) return std::make_unique<PacingBackend>();
    std::string why_sf, why_ndl;
    const bool starfish = StarfishBackend::available(&why_sf);
    const bool ndl = NdlBackend::available(&why_ndl);
    StarfishOptions so;
    // The ACB video plane (webOS 3/4) names the id SAM knows: this package's, also when $APPID is unset.
    so.app_id = CSWEB_APP_ID;
    so.dolby_vision = device.dolby_vision == true;
    so.atmos = device.dolby_atmos == true;
    if (starfish && ndl) return std::make_unique<AutoBackend>(std::make_unique<StarfishBackend>(so), std::make_unique<NdlBackend>());
    if (starfish) return std::make_unique<StarfishBackend>(so);
    if (ndl) return std::make_unique<NdlBackend>();
    WNK_LOGW("csweb", "no media backend (Starfish: %s; NDL: %s)", why_sf.c_str(), why_ndl.c_str());
    return std::make_unique<PacingBackend>();
}

bool decoder_still_held(const std::string &error) {
    return error.find("release_timeout:") != std::string::npos;
}

bool is_adaptive(const runtime::Link &link) {
    return link.link_type == "M3U8" || link.link_type == "DASH" || AdaptiveSource::handles(link.url);
}

namespace {
// The form of a key field for the log, never its value: "len=22 hex=0 b64url=1 sep=','x1".
std::string key_shape(const std::string &v) {
    int hex = 0, alnum = 0, other = 0;
    std::string seps;
    for (unsigned char c : v) {
        if (std::isxdigit(c)) hex++;
        if (std::isalnum(c)) alnum++;
        else if (c != '-' && c != '_') {
            other++;
            if (seps.find(static_cast<char>(c)) == std::string::npos && seps.size() < 8) seps += static_cast<char>(c);
        }
    }
    return "len=" + std::to_string(v.size()) + " hexdigits=" + std::to_string(hex) + " alnum=" + std::to_string(alnum) +
           " other=" + std::to_string(other) + (seps.empty() ? "" : " [" + seps + "]");
}
}  // namespace

ContentKeys clearkey_keys(const runtime::Link &link) {
    // CS3IPlayer: {"keys":[{"kty":..,"k":key,"kid":kid}]} for ExoPlayer's ClearKey session; the kit
    // takes the same JWK values (or hex).
    ContentKeys keys;
    if (!link.drm || !link.drm->clearkey() || link.drm->kid.empty() || link.drm->key.empty()) return keys;
    const std::string kid = normalize_key_id(link.drm->kid), key = normalize_key_id(link.drm->key);
    if (!kid.empty() && !key.empty()) {
        keys[kid] = key;
        return keys;
    }
    // CS3IPlayer pastes kty, key and kid into its ClearKey JSON as text, and plugins rely on it: a
    // `key` of `k0","kid":"kid0"},{"kty":"oct","k":"k1` carries several keys (JioTV+'s
    // packClearKeyPairs). The same JSON, read as a key set, gives them all.
    const std::string kty = link.drm->kty.empty() ? std::string("oct") : link.drm->kty;
    const std::string jwk = "{\"keys\":[{\"kty\":\"" + kty + "\",\"k\":\"" + link.drm->key + "\",\"kid\":\"" +
                            link.drm->kid + "\"}],\"type\":\"temporary\"}";
    std::string error;
    ContentKeys packed;
    if (parse_content_keys(jwk, &packed, &error) && !packed.empty()) {
        WNK_LOGI("csweb", "ClearKey: %zu keys from the link", packed.size());
        return packed;
    }
    WNK_LOGW("csweb", "ClearKey link with a malformed key id or key (kid %s; key %s; licence url %s): %s",
             key_shape(link.drm->kid).c_str(), key_shape(link.drm->key).c_str(),
             link.drm->license_url.empty() ? "none" : "set", error.c_str());
    return keys;
}

std::unique_ptr<MediaSource> make_source(const runtime::Link &link, std::shared_ptr<wnk::net::HttpTransport> http,
                                         const DeviceMediaCaps &device, int max_height, PinnedQuality quality,
                                         bool use_dolby_vision) {
    wnk::net::Headers headers;
    for (auto &h : link_headers(link)) headers.push_back(std::move(h));
    const ContentKeys keys = clearkey_keys(link);
    auto make_adaptive = [link, http, device, max_height, quality, headers, keys, use_dolby_vision]() -> std::unique_ptr<MediaSource> {
        AdaptiveSourceOptions o;
        o.keys = keys;
        if (link.drm && link.drm->clearkey()) {
            o.license_url = link.drm->license_url;  // asked only for key IDs the link gave no key for
            o.license_headers = headers;
        }
        o.http = http;
        o.headers = headers;
        // ExoPlayer plays whatever the device decodes; the TV's decoders take VP9 and AV1 too (WebM
        // DASH, YouTube manifests). HEVC and H.264 stay preferred at equal picture size.
        o.video_codecs = {CodecId::Hevc, CodecId::H264, CodecId::Vp9, CodecId::Av1};
        if (device.hevc == false) o.video_codecs.erase(o.video_codecs.begin());
        if (device.uhd_panel != true) o.max_height = 1080;
        if (max_height > 0 && max_height < o.max_height) o.max_height = max_height;
        if (quality.pinned()) {
            // CloudStream's Tracks dialog sets a track override: that rendition and no other.
            o.max_height = quality.height;
            o.max_bandwidth = quality.bandwidth;
            o.adaptive_bitrate = false;
        }
        o.dolby_vision = device.dolby_vision == true && use_dolby_vision;
        return std::make_unique<AdaptiveSource>(o);
    };
    if (is_adaptive(link)) return make_adaptive();
    FfmpegSourceOptions o;
    o.http = http;
    o.http_stream.headers = headers;
    o.dolby_vision_as_hdr10 = !use_dolby_vision;
    o.decryption_keys = keys;  // Common Encryption in a single MP4 file
    std::unique_ptr<MediaSource> video = std::make_unique<FfmpegSource>(std::move(o));
    if (link.link_type == "VIDEO" || link.link_type.empty()) {
        // A playlist typed VIDEO (no .m3u8/.mpd in its URL): tried as a file first (sniffing_source.hpp).
        video = std::make_unique<SniffingSource>(std::move(video), http, headers, make_adaptive);
    }
    if (link.audio_tracks.empty()) return video;
    // CS3IPlayer.getAudioSources: each AudioFile with its own headers (CloudStream's user agent unless
    // they name one), merged with the video.
    std::vector<std::string> uris;
    std::vector<std::unique_ptr<MediaSource>> audio;
    for (const runtime::AudioTrack &a : link.audio_tracks) {
        runtime::Link only;
        only.headers = a.headers;
        FfmpegSourceOptions ao;
        ao.http = http;
        ao.decryption_keys = keys;
        for (auto &h : link_headers(only)) ao.http_stream.headers.push_back(std::move(h));
        uris.push_back(a.url);
        audio.push_back(std::make_unique<FfmpegSource>(std::move(ao)));
    }
    return std::make_unique<MergedSource>(std::move(video), std::move(uris), std::move(audio));
}

}  // namespace csweb::player
