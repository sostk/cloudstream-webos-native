// SPDX-License-Identifier: GPL-3.0-or-later
//
// Grey shapes where content is going to be, pulsing slowly while it loads, so the page has its final
// layout from the start. Shapes are in the view's own coordinates.
#pragma once

#include "wnk/ui/ui.hpp"

#include <vector>

namespace csweb::ui {

class Skeleton : public wnk::ui::View {
 public:
    struct Shape {
        wnk::Rect at;
        float radius;
    };
    explicit Skeleton(std::vector<Shape> shapes = {});
    void set_shapes(std::vector<Shape> shapes) { shapes_ = std::move(shapes); }
    void set_ground(bool on) { ground_ = on; }  // a lighter ground under the shapes (the hero)
    // Off: fades out over what has arrived, then hides itself.
    void set_loading(bool on);
    bool loading() const { return loading_; }

 protected:
    void update(wnk::ui::Ui &ui, float dt) override;
    void draw(wnk::ui::Ui &ui) override;

 private:
    std::vector<Shape> shapes_;
    bool ground_ = false, loading_ = true;
    float shown_ = 1;
};

}  // namespace csweb::ui
