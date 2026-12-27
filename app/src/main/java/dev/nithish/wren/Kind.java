// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

/**
 * What a chat message is: the user's, an agent's answer, a step, an error or a note. It is chat data, so it lives on
 * its own and not in the bubble, which Wren Code doesn't have. Saved chats hold the name (Sessions writes
 * kind.name() and reads it back with valueOf), so the names must never change; the order is saved nowhere.
 */
enum Kind { USER, WREN, STEP, ERROR, NOTE }
