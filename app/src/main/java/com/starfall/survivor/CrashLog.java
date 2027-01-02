package com.starfall.survivor;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import java.util.List;

/** 记录上次异常退出的原因，只存本机；下次启动时展示，方便玩家复制反馈。 */
final class CrashLog {
    private static boolean installed;

    private CrashLog() {}

    static void install(Context context) {
        if (installed) return;
        installed = true;
        SharedPreferences prefs = prefs(context);
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                // 进程即将结束，必须同步写入
                prefs.edit().putString("trace", header() + Log.getStackTraceString(error))
                        .putLong("seen", System.currentTimeMillis()).commit();
            } catch (Throwable ignored) {
                // 记录失败不能妨碍系统处理原始异常
            }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    /** 返回尚未展示过的报告并清除；没有则返回 null。 */
    static String take(Context context) {
        SharedPreferences prefs = prefs(context);
        String trace = prefs.getString("trace", null);
        long seen = prefs.getLong("seen", 0);
        if (trace == null && Build.VERSION.SDK_INT >= 30) trace = systemReason(context, seen);
        prefs.edit().remove("trace").putLong("seen", System.currentTimeMillis()).apply();
        return trace;
    }

    /** Java 处理器抓不到的退出（原生崩溃、无响应、内存不足被杀）由系统记录。 */
    private static String systemReason(Context context, long after) {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        List<ApplicationExitInfo> list = manager.getHistoricalProcessExitReasons(null, 0, 1);
        if (list.isEmpty() || list.get(0).getTimestamp() <= after) return null;
        ApplicationExitInfo info = list.get(0);
        int reason = info.getReason();
        if (reason != ApplicationExitInfo.REASON_ANR && reason != ApplicationExitInfo.REASON_CRASH
                && reason != ApplicationExitInfo.REASON_CRASH_NATIVE && reason != ApplicationExitInfo.REASON_LOW_MEMORY
                && reason != ApplicationExitInfo.REASON_SIGNALED
                && reason != ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE) {
            return null;
        }
        return header() + "系统记录 reason=" + reason + " status=" + info.getStatus()
                + " pss=" + info.getPss() + "KB\n" + info.getDescription();
    }

    private static String header() {
        return "星屑幸存者 2.0.1 · " + Build.MANUFACTURER + " " + Build.MODEL + " · Android API "
                + Build.VERSION.SDK_INT + "\n";
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("crash", Context.MODE_PRIVATE);
    }
}
