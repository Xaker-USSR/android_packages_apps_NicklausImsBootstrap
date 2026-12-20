package org.nicklaus.imsboot2;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import dalvik.system.DexClassLoader;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Loads the deodexed A7 MediaTek IMS stack as a real priv-app (uid radio). */
public class BootstrapService extends Service {
    private static final String TAG = "NicklausImsBoot";
    private static final String DEX = "/system/framework/nicklaus_ims.dex";
    private Object mIms;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Thread.setDefaultUncaughtExceptionHandler((t, e) ->
                Log.e(TAG, "uncaught in " + t.getName(), e));
        try {
            DexClassLoader cl = new DexClassLoader(DEX, getCacheDir().getAbsolutePath(),
                    null, getClassLoader());
            Class<?> c = cl.loadClass("com.mediatek.ims.ImsService");
            Constructor<?> ctor = c.getConstructor(Context.class);
            mIms = ctor.newInstance(this);
            Log.i(TAG, "instantiated " + mIms + " uid=" + android.os.Process.myUid());

            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    Method upd = c.getMethod("onUpdateRadioState", int.class, int.class);
                    upd.invoke(mIms, 0, 2);
                    Field f = c.getDeclaredField("mImsAdapter");
                    f.setAccessible(true);
                    Object adapter = f.get(mIms);
                    adapter.getClass().getMethod("enableImsAdapter").invoke(adapter);
                    Log.i(TAG, "re-asserted RADIO_ON / enabled ImsAdapter");
                } catch (Throwable t) {
                    Log.e(TAG, "re-enable failed", t);
                }
            }, 8000);
        } catch (Throwable t) {
            Log.e(TAG, "FATAL", t);
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
