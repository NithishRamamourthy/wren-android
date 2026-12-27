package dev.nithish.wren;

/** Run by tools/ssh-command-test.sh: prints the command, or the key read from a .pub file's text. */
public final class SshCommandTest {
    public static void main(String[] a) {
        if (a[0].equals("key")) System.out.print(SshCommand.hostKey(a[1]));
        else System.out.print(SshCommand.of(a[0], 8785, "wren", 8787, a[1]));
    }
}
