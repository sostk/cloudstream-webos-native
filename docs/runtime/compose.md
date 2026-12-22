# Jetpack Compose and AndroidX views in the runtime

StreamPlay's settings (issue #62) are a Jetpack Compose screen shown in a `DialogFragment`. CloudStream's
APK (cloudstream.jar) carries Compose, AppCompat, the fragment and lifecycle libraries; the runtime supplies
the Android framework under them, headless: views are measured, laid out and attached as on Android, but
nothing is drawn. The screen reaches the TV app through the dialog protocol (dialog-protocol.md), described
from Compose's semantics tree.

## How a Compose settings screen runs

1. `openSettings` shows nothing with the application context, so the loader calls it again with a live
   `AppCompatActivity` (`HeadlessActivities.createLive`): constructed, `mBase` set, CloudStream's application
   theme (its manifest's `android:theme`) applied, saved state restored, the fragment host attached, then
   created, started and resumed, with the activity's and application's lifecycle callbacks.
2. `DialogFragment.show(activity.getSupportFragmentManager())` commits a transaction; the loader lets the main
   looper run (`Looper.awaitMainIdle`, up to 2 s) before it looks for a dialog.
3. The `AppCompatDialog` gets AppCompat's sub-decor from CloudStream's own layouts (`abc_dialog_title_material`,
   inflated with AppCompat's factory and its themes) and the `ComposeView` in it. `Dialog.show` attaches the
   window's decor to a `ViewRootImpl`, whose traversals (measure, layout, attach, global layout) run on a 60 Hz
   `Choreographer` on the main looper.
4. Compose's `AndroidComposeView` composes, measures text (`android.text` layouts with approximate metrics: the
   runtime has no fonts) and builds its semantics tree, which `ComposeSemantics` describes.

## The framework classes

- Written by hand, with Android's behaviour: View/ViewGroup measure, layout, attach, focus, keys and drawable
  state; ViewRootImpl, Choreographer, Window; Resources themes and TypedArray; LayoutInflater factories,
  reflection, `<include>`; WindowInsets; spans, StaticLayout, BoringLayout; Paint, Matrix, Insets.
- Generated once, then kept by hand: about 150 type stubs under `android/view/**`, `android/window`,
  `android/graphics` and a few other packages, headed "Generated from the calls AndroidX and Compose make".
  They were made from a static inventory of the framework classes and members that CloudStream's AndroidX and
  Compose code refers to and the runtime lacked (each referenced member of a missing class, with Android's
  signature); methods do nothing and return empty values. Where Compose or AndroidX needed behaviour (insets,
  autofill ids, text classification) the stub was replaced by a written class.
- Services: `getSystemService` gives the window, accessibility (off), autofill (off), input method, clipboard,
  activity and UI mode managers.

Unsupported, reported by name when reached: drawing (Canvas, RenderNode content), text classification,
parcels, opening links from text. Off screen items of a lazy list are not composed, so not described.
