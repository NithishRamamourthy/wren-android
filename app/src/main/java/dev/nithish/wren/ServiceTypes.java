// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

import android.content.pm.ServiceInfo;

/**
 * Which foreground service types CoreService runs as. Android 14 and newer looks at each type's own permission when the
 * service asks for it, and Google Play wants the one that fits: a watch's connection is a connected device, the agents' work
 * is a special use. Only Wren Code tells the two apart; the full Wren never holds the service for a watch.
 */
final class ServiceTypes {
    private static final int SPECIAL = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, MIC = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            DEVICE = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;

    private ServiceTypes() {
    }

    /**
     * watch: one was added, and Wren may use Nearby devices. other: something else needs the service. hears: a live call.
     * Never 0, which Android 14 refuses. Before it, types ask for no permission and the service stays what it was.
     */
    static int of(boolean watch, boolean other, boolean hears, int sdk) {
        boolean device = watch && sdk >= 34;
        return (device ? DEVICE : 0) | (other || hears || !device ? SPECIAL : 0) | (hears ? MIC : 0);
    }

    /** What to try after Android refused these: without the microphone, then only what needs no permission; 0: nothing is left. */
    static int less(int refused) {
        return hears(refused) ? deaf(refused) : refused == SPECIAL ? 0 : SPECIAL;
    }

    static boolean hears(int types) {
        return (types & MIC) != 0;
    }

    static int deaf(int types) {
        return types & ~MIC;
    }
}
