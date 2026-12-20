package org.nicklaus.imsboot2;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import dalvik.system.DexClassLoader;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Loads the deodexed A7 MediaTek IMS stack as a real priv-app (uid radio). */
public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "NicklausImsBoot";
    private static final String DEX = "/system/framework/nicklaus_ims.dex";

    @Override
    public void onReceive(Context context, Intent intent) {
        Context app = context.getApplicationContext();
        Log.i(TAG, "boot: " + intent.getAction() + " uid=" + android.os.Process.myUid());
        Thread.setDefaultUncaughtExceptionHandler((t, e) ->
                Log.e(TAG, "uncaught in " + t.getName(), e));
        try {
            DexClassLoader cl = new DexClassLoader(DEX, app.getCacheDir().getAbsolutePath(),
                    null, app.getClassLoader());
            Class<?> c = cl.loadClass("com.mediatek.ims.ImsService");
            Constructor<?> ctor = c.getConstructor(Context.class);
            final Object ims = ctor.newInstance(app);
            Log.i(TAG, "instantiated " + ims);

            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    Method upd = c.getMethod("onUpdateRadioState", int.class, int.class);
                    upd.invoke(ims, 0, 2);
                    Field f = c.getDeclaredField("mImsAdapter");
                    f.setAccessible(true);
                    Object adapter = f.get(ims);
                    adapter.getClass().getMethod("enableImsAdapter").invoke(adapter);
                    Log.i(TAG, "re-asserted RADIO_ON / enabled ImsAdapter");
                } catch (Throwable t) {
                    Log.e(TAG, "re-enable failed", t);
                }
            }, 8000);
        } catch (Throwable t) {
            Log.e(TAG, "FATAL", t);
        }
    }
}
