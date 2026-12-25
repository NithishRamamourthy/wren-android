// Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

/** Single source of the app version; read by app/build.gradle.kts and the release workflow. */
final class BuildInfo {
    static final String VERSION = "0.3.0";
    static final int VERSION_CODE = 300;

    private BuildInfo() {
    }
}
