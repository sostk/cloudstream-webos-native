// SPDX-License-Identifier: GPL-3.0-or-later
//
// A title in a row or grid (docs/design/redesign): a rounded picture with its name and a second line
// under it, and a progress bar when it has been started. Focused, the picture grows a little
// and a thin white ring appears around it, as on the profiles.
// It is the cell of a CollectionView (cell()), which handles OK.
#pragma once

#include "ui/theme/theme.hpp"

#include "wnk/ui/anim.hpp"
#include "wnk/ui/collection.hpp"
#include "wnk/ui/widgets.hpp"

#include <string>

namespace csweb::ui {

class PosterCard : public wnk::ui::View {
 public:
    static constexpr float kPad = 14;      // the focus ring reaches this far around the picture
    static constexpr float kSpacing = 8;   // between the cells of a row
    static constexpr float kEdge = 10;     // a row's own edge, so a focused card is not clipped

    // `aspect`: height / width of the picture.
    PosterCard(std::string title, std::string image_url, std::string subtitle = {}, float aspect = 1.5f);
    PosterCard &set_progress(float p);  // 0..1, a bar under the picture; below 0: none
    PosterCard &set_seen(float p);      // the same on the picture itself, where only some cards have one
    PosterCard &set_person();           // a round photo, the text centred under it; without one a grey letter
    std::string accessible_text() const override;

    // The cell a picture of this size needs; `bar`: the row's cards may show progress.
    static constexpr wnk::Size cell(float image_w, float image_h, bool bar = false) {
        return {image_w + kPad * 2, image_h + kPad + (bar ? 20.0f : 0.0f) + 110};
    }
    static constexpr float row_height(wnk::Size cell) { return cell.h + kEdge * 2; }

 protected:
    wnk::Size measure_content(wnk::ui::Ui &ui, wnk::Size available) override;
    void layout_content(wnk::ui::Ui &ui, const wnk::Rect &content) override;
    void update(wnk::ui::Ui &ui, float dt) override;
    void draw_over(wnk::ui::Ui &ui) override;

 private:
    void place_picture(wnk::ui::Ui &ui);
    float lit() const { return grow_.value / kPad; }  // 0 at rest, 1 focused
    float aspect_;
    wnk::Rect picture_;  // at rest
    bool person_ = false;
    float progress_ = -1, seen_ = -1;
    wnk::ui::ImageView *image_;
    wnk::ui::Label *title_, *subtitle_;
    wnk::ui::Smoothed grow_;
};

// A row of cards, set up so its first picture lines up with the text above it when the row itself is
// laid out kRowLead further left.
inline constexpr float kRowLead = PosterCard::kPad + PosterCard::kEdge;
wnk::ui::CollectionView &add_card_row(wnk::ui::View &to, wnk::Size cell);

}  // namespace csweb::ui
