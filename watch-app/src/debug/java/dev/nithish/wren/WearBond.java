package dev.nithish.wren;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.os.Bundle;
import android.util.Log;

/** Only in a build for testing: pairs this watch with the phone at the address in "phone", so that an emulator has one. */
public class WearBond extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        try {
            BluetoothDevice d = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(getIntent().getStringExtra("phone"));
            Log.i("WearBond", d.getAddress() + ": state " + d.getBondState() + ", started " + d.createBond());
        } catch (RuntimeException e) {
            Log.e("WearBond", "no pairing", e);
        }
    }
}
