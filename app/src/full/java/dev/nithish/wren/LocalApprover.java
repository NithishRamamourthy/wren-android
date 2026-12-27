// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

/** The screen layer runs inside Wren itself: its questions are decided right here. */
final class LocalApprover implements Approver {
    private final WrenCore core;

    LocalApprover(WrenCore core) {
        this.core = core;
    }

    @Override
    public String approve(Risk r, ScreenCall c) throws InterruptedException {
        return Approvals.decide(core, r, c);
    }
}
