// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

/** Who the screen layer asks before a risky action: this app itself, or the one whose agent works through it. */
interface Approver {
    /** null: it may go ahead; else what the agent is told. Waits for the user when a card asks them. */
    String approve(Risk r, ScreenCall c) throws InterruptedException;
}
