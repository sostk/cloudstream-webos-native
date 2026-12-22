// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view.inspector;

public interface PropertyMapper {
    int mapBoolean(java.lang.String p0, int p1);
    int mapFloat(java.lang.String p0, int p1);
    int mapGravity(java.lang.String p0, int p1);
    int mapInt(java.lang.String p0, int p1);
    int mapIntEnum(java.lang.String p0, int p1, java.util.function.IntFunction<java.lang.String> p2);
    int mapIntFlag(java.lang.String p0, int p1, java.util.function.IntFunction<java.util.Set<java.lang.String>> p2);
    int mapObject(java.lang.String p0, int p1);
    int mapResourceId(java.lang.String p0, int p1);
}
