package com.curolia.app;

import android.provider.Settings;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Tells the web app whether it runs in Firebase Test Lab, which also runs Google Play's pre-launch tests. */
@CapacitorPlugin(name = "TestDevice")
public class TestDevicePlugin extends Plugin {

    @PluginMethod
    public void isTestDevice(PluginCall call) {
        String testLab = Settings.System.getString(getContext().getContentResolver(), "firebase.test.lab");
        JSObject result = new JSObject();
        result.put("value", "true".equals(testLab));
        call.resolve(result);
    }
}
