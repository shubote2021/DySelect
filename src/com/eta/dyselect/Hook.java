package com.eta.dyselect;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class Hook implements IXposedHookLoadPackage {

    private static final String TARGET = "com.ss.android.ugc.aweme";
    private static final int MIN_LEN = 200;
    private static final int DELAY_MS = 400;

    private static final Set<Object> COPIED =
            Collections.newSetFromMap(new WeakHashMap<Object, Boolean>());

    private static void handle(final TextView tv) {
        tv.post(new Runnable() {
            @Override
            public void run() {
                try {
                    CharSequence cs = tv.getText();
                    if (cs == null || cs.length() < MIN_LEN) return;

                    tv.setTextIsSelectable(true);
                    tv.setFocusable(true);
                    tv.setFocusableInTouchMode(true);
                    tv.setLongClickable(true);

                    if (COPIED.contains(tv)) return;
                    COPIED.add(tv);

                    Context ctx = tv.getContext();
                    ClipboardManager cm = (ClipboardManager)
                            ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm == null) return;
                    cm.setPrimaryClip(ClipData.newPlainText("douyin_transcript", cs.toString()));
                    Toast.makeText(ctx, "文稿已复制 " + cs.length() + " 字",
                            Toast.LENGTH_SHORT).show();
                    XposedBridge.log("[DySelect] copied len=" + cs.length()
                            + " cls=" + tv.getClass().getName());
                } catch (Throwable t) {
                    XposedBridge.log("[DySelect] handle err: " + t);
                }
            }
        });
    }

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!TARGET.equals(lpparam.packageName)) return;
        XposedBridge.log("[DySelect] hooked " + lpparam.packageName);

        XC_MethodHook onText = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (!(param.thisObject instanceof TextView)) return;
                    handle((TextView) param.thisObject);
                } catch (Throwable t) {
                    XposedBridge.log("[DySelect] onText err: " + t);
                }
            }
        };

        try {
            XposedHelpers.findAndHookMethod(TextView.class, "setText",
                    CharSequence.class, onText);
        } catch (Throwable t) {
            XposedBridge.log("[DySelect] hook setText1 fail: " + t);
        }
        try {
            XposedHelpers.findAndHookMethod(TextView.class, "setText",
                    CharSequence.class, TextView.BufferType.class, onText);
        } catch (Throwable t) {
            XposedBridge.log("[DySelect] hook setText2 fail: " + t);
        }
        try {
            XposedHelpers.findAndHookMethod(TextView.class, "setTextIsSelectable",
                    boolean.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                TextView tv = (TextView) param.thisObject;
                                CharSequence cs = tv.getText();
                                if (cs != null && cs.length() >= MIN_LEN) {
                                    param.args[0] = Boolean.TRUE;
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log("[DySelect] hook setTextIsSelectable fail: " + t);
        }
        try {
            XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (!(param.thisObject instanceof TextView)) return;
                                final TextView tv = (TextView) param.thisObject;
                                tv.postDelayed(new Runnable() {
                                    @Override
                                    public void run() {
                                        try {
                                            CharSequence cs = tv.getText();
                                            if (cs != null && cs.length() >= MIN_LEN) {
                                                handle(tv);
                                            }
                                        } catch (Throwable ignored) {
                                        }
                                    }
                                }, DELAY_MS);
                            } catch (Throwable ignored) {
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log("[DySelect] hook onAttachedToWindow fail: " + t);
        }
    }
}
