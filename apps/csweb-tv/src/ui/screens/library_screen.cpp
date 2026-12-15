// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/screens/library_screen.hpp"

#include "settings/settings_store.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/poster_card.hpp"
#include "ui/widgets/sheet_row.hpp"
#include "ui/widgets/side_menu.hpp"

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr int kColumns = 5;
constexpr wnk::Size kCell = PosterCard::cell(282, 400);
std::vector<std::string> tab_titles(const library::Library &lib) {
    std::vector<std::string> out;
    for (library::WatchType t : library::watch_types()) {
        const size_t n = lib.bookmarks(t).size();
        out.push_back(std::string(library::watch_type_label(t)) + (n ? "  " + std::to_string(n) : std::string()));
    }
    return out;
}
}  // namespace

LibraryScreen::LibraryScreen(app::Services &s) : MenuScreen("Library"), s_(s) {
    name = "library";
    auto &col = add<Column>(16);
    col.set_padding({theme::kContentX - kRowLead, 56, 0, 0});
    col.set_width(Dim::fill()).set_height(Dim::fill());
    auto &head = col.add<wnk::ui::Row>(24);
    head.set_width(Dim::fill()).set_padding({kRowLead, 0, 56, 0});
    auto &title = head.add<Label>("Library", TextRole::Title);
    title.set_font_size(theme::kDisplay).set_bold(true).set_width(Dim::fill());
    sort_ = &head.add<PillButton>("", "more", PillButton::Style::Glass, [this](Ui &ui) { choose_sorting(ui); }, 76);
    sort_->name = "library.sort";
    sort_->set_align(Align::End, Align::Center);
    auto &strip = col.add<ScrollView>(Axis::Horizontal);
    strip.set_width(Dim::fill());
    strip.set_padding({kRowLead - 8, 8, 0, 8});
    strip.margin = 120;
    tabs_ = &strip.add<wnk::ui::Row>(14);
    tabs_->set_focus_scope();
    tabs_->set_padding({8, 0, 8, 0});
    const auto titles = tab_titles(s_.library->get());
    for (size_t i = 0; i < titles.size(); i++) {
        auto &b = tabs_->add<PillButton>(titles[i], "", PillButton::Style::Glass, [this, i](Ui &) {
            tab_ = static_cast<int>(i);
            rebuild();
        }, 72);
        b.name = "library.tab." + std::to_string(i);
    }
    empty_ = &col.add<Label>("");
    empty_->set_max_lines(2).set_padding({kRowLead, 20, 0, 0});
    grid_ = &col.add<CollectionView>(Axis::Vertical, kColumns, kCell, PosterCard::kSpacing);
    grid_->set_content_padding({PosterCard::kEdge, PosterCard::kEdge, PosterCard::kEdge, 50});
    grid_->set_width(Dim::fill()).set_height(Dim::fill());
    grid_->name = "library.grid";
    grid_->on_activate = [this](Ui &ui, size_t i) {
        if (i >= shown_.size()) return;
        const auto &sh = shown_[i].show;
        runtime::SearchResult item;
        item.name = sh.name;
        item.url = sh.url;
        item.api_name = sh.provider;
        item.type = sh.type;
        item.poster_url = sh.poster_url;
        item.year = sh.year;
        s_.router->open_details(ui, sh.provider, item);
    };
    add_menu(*s_.router, SideMenu::Item::Library);
    sub_ = s_.library->changed.subscribe([this] { rebuild(); });
    rebuild();
}

void LibraryScreen::on_show(Ui &ui) {
    MenuScreen::on_show(ui);
    if (!shown_once_) ui.focus_within(tabs_);
    shown_once_ = true;
}

void LibraryScreen::rebuild() {
    const auto &lib = s_.library->get();
    const auto titles = tab_titles(lib);
    for (size_t i = 0; i < titles.size() && i < tabs_->children().size(); i++) {
        auto *b = static_cast<PillButton *>(tabs_->children()[i].get());
        b->set_text(titles[i]);
        b->set_selected(static_cast<int>(i) == tab_);
    }
    const library::WatchType type = library::watch_types()[static_cast<size_t>(tab_)];
    shown_ = lib.bookmarks(type);
    library::sort_bookmarks(shown_, sorting());
    sort_->set_text(library::sorting_label(sorting()));
    // Shows whose plugin is not loaded still open: Details reports what the provider answers.
    empty_->set_text(shown_.empty() ? std::string("Nothing in ") + library::watch_type_label(type) +
                                          " yet. Use the bookmark button on a show's page."
                                    : "");
    empty_->set_visible(shown_.empty());
    grid_->set_items(shown_.size(), [this](Ui &, size_t i) {
        const auto &sh = shown_[i].show;
        return std::make_unique<PosterCard>(sh.name, sh.poster_url, sh.provider, 400.0f / 282.0f);
    });
}

library::ListSorting LibraryScreen::sorting() const {
    const long long v = s_.settings->get_int(settings::kLibrarySorting, static_cast<long long>(library::ListSorting::AlphabeticalA));
    for (library::ListSorting m : library::local_sortings()) {
        if (static_cast<long long>(m) == v) return m;
    }
    return library::ListSorting::AlphabeticalA;  // what the local list does with an unsupported one
}

void LibraryScreen::choose_sorting(Ui &ui) {
    auto d = std::make_unique<GlassDialog>("Sort");
    Dialog *dlg = d.get();
    View *current = nullptr;
    for (library::ListSorting m : library::local_sortings()) {
        auto &b = d->body().add<SheetRow>(library::sorting_label(m), "",
                                            [this, dlg, m](Ui &u) {
                                                s_.settings->set(settings::kLibrarySorting, static_cast<int>(m));
                                                dlg->dismiss(u);
                                                rebuild();
                                            });
        b.set_checked(m == sorting());
        b.name = "library.sort." + std::to_string(static_cast<int>(m));
        if (m == sorting()) current = &b;
    }
    d->add_button("Close");
    ui.show_dialog(std::move(d));
    if (current) ui.focus(current);
}

}  // namespace csweb::ui
