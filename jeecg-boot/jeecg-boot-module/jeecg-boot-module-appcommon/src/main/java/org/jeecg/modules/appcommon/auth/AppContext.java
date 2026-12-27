package org.jeecg.modules.appcommon.auth;

public class AppContext {

    private static final ThreadLocal<AppContextHolder> HOLDER = new ThreadLocal<>();

    public static void set(String appCode, String userId) {
        AppContextHolder holder = new AppContextHolder();
        holder.appCode = appCode;
        holder.userId = userId;
        HOLDER.set(holder);
    }

    public static String getAppCode() {
        AppContextHolder holder = HOLDER.get();
        return holder == null ? null : holder.appCode;
    }

    public static String getUserId() {
        AppContextHolder holder = HOLDER.get();
        return holder == null ? null : holder.userId;
    }

    public static void clear() {
        HOLDER.remove();
    }

    private static class AppContextHolder {
        private String appCode;
        private String userId;
    }
}
