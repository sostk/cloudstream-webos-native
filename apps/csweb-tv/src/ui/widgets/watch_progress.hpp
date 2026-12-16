// SPDX-License-Identifier: GPL-3.0-or-later
//
// How far a title has been watched, under its name (Home's featured title, the title page): a bar and
// the time left beside it. Hidden until show().
#pragma once

#include "library/library.hpp"

#include "wnk/ui/widgets.hpp"

namespace csweb::ui {

class WatchProgress : public wnk::ui::Row {
 public:
    WatchProgress();
    void show(const library::Position &at);

 protected:
    void draw_over(wnk::ui::Ui &ui) override;

 private:
    wnk::ui::View *bar_;
    wnk::ui::Label *left_;
    float part_ = 0;
};

}  // namespace csweb::ui
