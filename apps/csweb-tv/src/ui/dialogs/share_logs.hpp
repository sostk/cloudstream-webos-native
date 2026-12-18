// SPDX-License-Identifier: GPL-3.0-or-later
//
// Settings → About → Share logs: a QR code a phone scans to download this TV's logs for a bug report
// (core::ShareServer, only while the dialog is open). Without a network, or if the TV refuses the
// port, the dialog shows the latest warnings and errors instead, for a photo.
#pragma once

#include "wnk/ui/ui.hpp"

#include <string>

namespace csweb::ui {

// `runtime_dir`: where the app's logs are (/tmp/org.csweb.tv on the TV). `version`: shown in the file.
void open_share_logs(wnk::ui::Ui &ui, const std::string &runtime_dir, const std::string &version);

}  // namespace csweb::ui
