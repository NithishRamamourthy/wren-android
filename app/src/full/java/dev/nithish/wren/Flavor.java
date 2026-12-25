// Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

/** The GitHub build: updates itself from GitHub releases. */
final class Flavor {
    static final boolean FDROID = false;
    /** Where this build comes from, for a bug report (CheckActivity). */
    static final String STORE = "GitHub";

    private Flavor() {
    }
}
