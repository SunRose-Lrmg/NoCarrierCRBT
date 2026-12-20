package com.local.nocarriercrbt;

import android.os.PersistableBundle;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "NoCarrierCRBT";
    private static final AtomicBoolean HOOKED = new AtomicBoolean(false);

    private static final Set<String> TARGET_PKGS = new HashSet<>(Arrays.asList(
            "com.android.phone",
            "com.android.server.telecom",
            "com.google.android.dialer",
            "com.android.incallui"
    ));

    private static final Set<String> VT_SETTING_KEYS = new HashSet<>(Arrays.asList(
            "vt_ims_enabled",
            "vt_ims_enabled_0",
            "vt_ims_enabled_1"
    ));

    private static final String KEY_CARRIER_VT_AVAILABLE_BOOL = "carrier_vt_available_bool";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null || !TARGET_PKGS.contains(lpparam.packageName)) {
            return;
        }
        if (!HOOKED.compareAndSet(false, true)) {
            return;
        }

        hookCarrierConfigManager(lpparam.classLoader);
        hookImsManager(lpparam.classLoader);
        hookSettingsGlobal(lpparam.classLoader);

        XposedBridge.log(TAG + ": active in " + lpparam.packageName + " (" + lpparam.processName + ")");
    }

    private void hookCarrierConfigManager(ClassLoader classLoader) {
        Class<?> ccmClass = XposedHelpers.findClassIfExists(
                "android.telephony.CarrierConfigManager", classLoader
        );
        if (ccmClass == null) {
            return;
        }

        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object res = param.getResult();
                if (!(res instanceof PersistableBundle)) {
                    return;
                }
                PersistableBundle orig = (PersistableBundle) res;
                PersistableBundle copy = new PersistableBundle(orig);
                copy.putBoolean(KEY_CARRIER_VT_AVAILABLE_BOOL, false);

                Set<String> keys = copy.keySet();
                if (keys != null) {
                    for (String key : keys) {
                        if (key == null) {
                            continue;
                        }
                        String lower = key.toLowerCase(Locale.ROOT);
                        if (lower.contains("crbt")
                                || lower.contains("video_ring")
                                || lower.contains("videoring")) {
                            Object val = copy.get(key);
                            if (val instanceof Boolean) {
                                copy.putBoolean(key, false);
                            }
                        }
                    }
                }
                param.setResult(copy);
            }
        };

        try {
            XposedBridge.hookAllMethods(ccmClass, "getConfigForSubId", hook);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook getConfigForSubId failed: " + t);
        }
        try {
            XposedBridge.hookAllMethods(ccmClass, "getConfig", hook);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook getConfig failed: " + t);
        }
    }

    private void hookImsManager(ClassLoader classLoader) {
        Class<?> imsClass = XposedHelpers.findClassIfExists(
                "com.android.ims.ImsManager", classLoader
        );
        if (imsClass == null) {
            return;
        }

        XC_MethodHook returnFalse = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                param.setResult(Boolean.FALSE);
            }
        };

        String[] methods = new String[]{
                "isVtEnabledByPlatform",
                "isVtEnabledByUser",
                "isVtProvisionedOnDevice"
        };
        for (String m : methods) {
            try {
                XposedBridge.hookAllMethods(imsClass, m, returnFalse);
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": hook ImsManager." + m + " failed: " + t);
            }
        }
    }

    private void hookSettingsGlobal(ClassLoader classLoader) {
        Class<?> globalClass = XposedHelpers.findClassIfExists(
                "android.provider.Settings$Global", classLoader
        );
        if (globalClass == null) {
            return;
        }

        try {
            XposedBridge.hookAllMethods(globalClass, "getInt", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args != null && param.args.length >= 2 && param.args[1] instanceof String) {
                        if (VT_SETTING_KEYS.contains((String) param.args[1])) {
                            param.setResult(0);
                        }
                    }
                }
            });
        } catch (Throwable ignored) {
        }

        try {
            XposedBridge.hookAllMethods(globalClass, "getString", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args != null && param.args.length >= 2 && param.args[1] instanceof String) {
                        if (VT_SETTING_KEYS.contains((String) param.args[1])) {
                            param.setResult("0");
                        }
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }
}
